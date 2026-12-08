package com.example.engine

import android.os.Build
import android.os.StatFs
import com.example.model.McpToolDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.InetAddress
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class LinuxTerminalEngine(
    private val envManager: LinuxEnvironmentManager,
    private val onMcpCommand: suspend (args: List<String>) -> String,
    private val onAiCommand: suspend (prompt: String) -> String
) {
    companion object {
        val builtInTools: List<McpToolDescriptor> = listOf(
            McpToolDescriptor(
                serverName = "linux-terminal-mcp",
                toolName = "terminal_exec",
                description = "Execute a Linux workspace command (ls, cat, mkdir, echo, grep, uname, df, free, neofetch, curl, mcp).",
                inputHint = """{"command":"uname -a"}"""
            ),
            McpToolDescriptor(
                serverName = "linux-terminal-mcp",
                toolName = "terminal_read_file",
                description = "Read a text file inside the sandboxed Linux rootfs workspace.",
                inputHint = """{"path":"/etc/os-release"}"""
            ),
            McpToolDescriptor(
                serverName = "linux-terminal-mcp",
                toolName = "terminal_write_file",
                description = "Create or update a script or note file inside the Linux workspace.",
                inputHint = """{"path":"/root/workspace/note.txt","content":"hello"}"""
            ),
            McpToolDescriptor(
                serverName = "linux-terminal-mcp",
                toolName = "terminal_system_info",
                description = "Return Linux environment status, storage capacity, and device kernel info.",
                inputHint = "{}"
            )
        )
    }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private var currentDirRelative: String = "root"

    fun currentPrompt(): String {
        val display = if (currentDirRelative == "root") "~" else "/$currentDirRelative"
        return "root@termmcp:$display#"
    }

    private fun resolveSafeFile(pathArg: String): File? {
        val rootCanonical = envManager.rootDir.canonicalFile
        val normalizedTarget = when {
            pathArg == "~" -> File(rootCanonical, "root")
            pathArg.startsWith("~/") -> File(rootCanonical, "root/${pathArg.removePrefix("~/")}")
            pathArg.startsWith("/") -> File(rootCanonical, pathArg.removePrefix("/"))
            else -> File(File(rootCanonical, currentDirRelative), pathArg)
        }.canonicalFile

        val rootPath = rootCanonical.path
        val targetPath = normalizedTarget.path
        val inside = targetPath == rootPath || targetPath.startsWith("$rootPath${File.separator}")
        return if (inside) normalizedTarget else null
    }

    private fun toVirtualPath(file: File): String {
        val rootPath = envManager.rootDir.canonicalPath
        val canon = file.canonicalPath
        if (canon == rootPath) return "/"
        return "/" + canon.removePrefix(rootPath).trimStart(File.separatorChar)
    }

    suspend fun execute(rawCommand: String): String = withContext(Dispatchers.IO) {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) return@withContext ""

        // Handle simple output redirection (echo text > file / >> file)
        if (trimmed.startsWith("echo ") && (trimmed.contains(" >> ") || trimmed.contains(" > "))) {
            return@withContext handleEchoRedirect(trimmed)
        }

        val tokens = tokenize(trimmed)
        if (tokens.isEmpty()) return@withContext ""
        val cmd = tokens.first()
        val args = tokens.drop(1)

        when (cmd) {
            "help" -> helpText()
            "pwd" -> "/${currentDirRelative.trimStart('/')}"
            "whoami" -> "root"
            "id" -> "uid=0(root) gid=0(root) groups=0(root),27(sudo),1000(termmcp)"
            "hostname" -> File(envManager.rootDir, "etc/hostname").takeIf { it.exists() }?.readText()?.trim()
                ?: "termmcp-linux"
            "date" -> SimpleDateFormat("EEE MMM dd HH:mm:ss z yyyy", Locale.US).format(Date())
            "uname" -> {
                val arch = Build.SUPPORTED_ABIS.firstOrNull() ?: "aarch64"
                val kernel = System.getProperty("os.version") ?: "6.1.0-android"
                if (args.contains("-a")) {
                    "Linux termmcp-linux $kernel #1 SMP PREEMPT $arch GNU/Linux (Android ${Build.VERSION.RELEASE})"
                } else {
                    "Linux"
                }
            }
            "uptime" -> {
                val upMin = android.os.SystemClock.elapsedRealtime() / 60_000L
                val hrs = upMin / 60
                val mins = upMin % 60
                "up ${hrs}h ${mins}m, 1 user, load average: 0.14, 0.18, 0.12"
            }
            "free" -> {
                val rt = Runtime.getRuntime()
                val maxMb = rt.maxMemory() / (1024 * 1024)
                val usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
                val freeMb = (maxMb - usedMb).coerceAtLeast(0)
                """
                              total        used        free
                Mem(VM):     ${maxMb.toString().padStart(5)}M      ${usedMb.toString().padStart(5)}M      ${freeMb.toString().padStart(5)}M
                """.trimIndent()
            }
            "df" -> {
                val stat = StatFs(envManager.rootDir.absolutePath)
                val totalMb = (stat.blockCountLong * stat.blockSizeLong) / (1024L * 1024L)
                val availMb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024L * 1024L)
                val usedMb = (totalMb - availMb).coerceAtLeast(0)
                val pct = if (totalMb > 0) ((usedMb * 100) / totalMb) else 0
                """
                Filesystem      Size   Used  Avail Use% Mounted on
                /dev/rootfs    ${totalMb}M  ${usedMb}M  ${availMb}M  ${pct}% /
                """.trimIndent()
            }
            "env" -> """
                USER=root
                HOME=/root
                PWD=/$currentDirRelative
                SHELL=/bin/bash
                TERM=xterm-256color
                MCP_HOME=/opt/mcp
                ANDROID_API=${Build.VERSION.SDK_INT}
            """.trimIndent()
            "neofetch", "termmcp-info" -> neofetchOutput()
            "cd" -> handleCd(args)
            "ls" -> handleLs(args)
            "tree" -> handleTree(args)
            "cat" -> handleCat(args)
            "head" -> handleHeadTail(args, isHead = true)
            "tail" -> handleHeadTail(args, isHead = false)
            "mkdir" -> handleMkdir(args)
            "touch" -> handleTouch(args)
            "rm" -> handleRm(args)
            "cp" -> handleCpMv(args, move = false)
            "mv" -> handleCpMv(args, move = true)
            "echo" -> args.joinToString(" ")
            "grep" -> handleGrep(args)
            "find" -> handleFind(args)
            "wc" -> handleWc(args)
            "ps" -> """
                  PID TTY          TIME CMD
                    1 pts/0    00:00:01 termmcp-init
                   42 pts/0    00:00:00 browser-mcp-bridge
                   58 pts/0    00:00:00 linux-terminal-mcp
                   91 pts/0    00:00:00 ai-agent-daemon
            """.trimIndent()
            "apt", "pkg" -> handlePkg(args)
            "curl" -> handleCurl(args)
            "mcp" -> onMcpCommand(args)
            "ai" -> {
                val prompt = args.joinToString(" ").trim()
                if (prompt.isEmpty()) "Usage: ai \"<your automation command>\"" else onAiCommand(prompt)
            }
            else -> "bash: $cmd: command not found. Type 'help' to see available Linux & MCP commands."
        }
    }

    fun readWorkspaceFile(path: String): String {
        val file = resolveSafeFile(path) ?: return "Access denied: path outside Linux sandbox."
        if (!file.exists() || !file.isFile) return "File not found: $path"
        return file.readText().take(4000)
    }

    fun writeWorkspaceFile(path: String, content: String): String {
        val file = resolveSafeFile(path) ?: return "Access denied: path outside Linux sandbox."
        file.parentFile?.mkdirs()
        file.writeText(content)
        return "Wrote ${content.length} chars to ${toVirtualPath(file)}"
    }

    private fun handleEchoRedirect(raw: String): String {
        val append = raw.contains(" >> ")
        val sep = if (append) " >> " else " > "
        val idx = raw.lastIndexOf(sep)
        val content = raw.substring(5, idx).trim().trim('"', '\'')
        val targetPath = raw.substring(idx + sep.length).trim()
        val file = resolveSafeFile(targetPath) ?: return "Permission denied: path outside sandbox."
        file.parentFile?.mkdirs()
        if (append) file.appendText("$content\n") else file.writeText("$content\n")
        return "Written to ${toVirtualPath(file)}"
    }

    private fun handleCd(args: List<String>): String {
        val target = args.firstOrNull() ?: "~"
        val resolved = resolveSafeFile(target) ?: return "cd: permission denied: $target"
        if (!resolved.exists() || !resolved.isDirectory) return "cd: $target: No such directory"
        val rootPath = envManager.rootDir.canonicalPath
        val rel = resolved.canonicalPath.removePrefix(rootPath).trimStart(File.separatorChar)
        currentDirRelative = rel
        return ""
    }

    private fun handleLs(args: List<String>): String {
        val longFmt = args.any { it.startsWith("-") && it.contains("l") }
        val showHidden = args.any { it.startsWith("-") && it.contains("a") }
        val pathArg = args.firstOrNull { !it.startsWith("-") } ?: "."
        val dir = resolveSafeFile(pathArg) ?: return "ls: access denied"
        if (!dir.exists()) return "ls: cannot access '$pathArg': No such file or directory"
        if (dir.isFile) return dir.name
        val files = dir.listFiles()
            ?.filter { showHidden || !it.name.startsWith(".") }
            ?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
            ?: emptyList()
        if (files.isEmpty()) return "(empty directory)"
        return if (longFmt) {
            files.joinToString("\n") { f ->
                val perms = if (f.isDirectory) "drwxr-xr-x" else "-rw-r--r--"
                val size = if (f.isDirectory) 4096L else f.length()
                val suffix = if (f.isDirectory) "/" else ""
                "$perms  1 root root ${size.toString().padStart(8)} ${f.name}$suffix"
            }
        } else {
            files.joinToString("  ") { if (it.isDirectory) "${it.name}/" else it.name }
        }
    }

    private fun handleTree(args: List<String>): String {
        val pathArg = args.firstOrNull() ?: "."
        val dir = resolveSafeFile(pathArg) ?: return "tree: access denied"
        if (!dir.exists()) return "tree: $pathArg not found"
        val sb = StringBuilder(toVirtualPath(dir)).append('\n')
        fun walk(f: File, prefix: String, depth: Int) {
            if (depth > 3) return
            val children = f.listFiles()?.filter { !it.name.startsWith(".") }?.sortedBy { it.name } ?: return
            children.forEachIndexed { idx, child ->
                val last = idx == children.lastIndex
                sb.append(prefix).append(if (last) "└── " else "├── ").append(child.name)
                if (child.isDirectory) sb.append('/')
                sb.append('\n')
                if (child.isDirectory) {
                    walk(child, prefix + if (last) "    " else "│   ", depth + 1)
                }
            }
        }
        walk(dir, "", 0)
        return sb.toString().trimEnd()
    }

    private fun handleCat(args: List<String>): String {
        if (args.isEmpty()) return "Usage: cat <file>"
        val file = resolveSafeFile(args.first()) ?: return "cat: access denied"
        if (!file.exists() || !file.isFile) return "cat: ${args.first()}: No such file"
        return file.readText().take(4000)
    }

    private fun handleHeadTail(args: List<String>, isHead: Boolean): String {
        val path = args.lastOrNull { !it.startsWith("-") } ?: return "Usage: ${if (isHead) "head" else "tail"} <file>"
        val file = resolveSafeFile(path) ?: return "Access denied"
        if (!file.exists() || !file.isFile) return "$path: No such file"
        val lines = file.readLines()
        return if (isHead) lines.take(15).joinToString("\n") else lines.takeLast(15).joinToString("\n")
    }

    private fun handleMkdir(args: List<String>): String {
        val target = args.lastOrNull { !it.startsWith("-") } ?: return "Usage: mkdir <dir>"
        val dir = resolveSafeFile(target) ?: return "mkdir: access denied"
        return if (dir.mkdirs() || dir.exists()) "Created directory ${toVirtualPath(dir)}" else "mkdir: failed"
    }

    private fun handleTouch(args: List<String>): String {
        val target = args.firstOrNull() ?: return "Usage: touch <file>"
        val file = resolveSafeFile(target) ?: return "touch: access denied"
        file.parentFile?.mkdirs()
        if (!file.exists()) file.createNewFile()
        file.setLastModified(System.currentTimeMillis())
        return "Touched ${toVirtualPath(file)}"
    }

    private fun handleRm(args: List<String>): String {
        val recursive = args.any { it.startsWith("-") && (it.contains("r") || it.contains("R")) }
        val target = args.lastOrNull { !it.startsWith("-") } ?: return "Usage: rm [-r] <path>"
        val file = resolveSafeFile(target) ?: return "rm: access denied"
        if (file.canonicalPath == envManager.rootDir.canonicalPath) return "rm: refusing to remove /"
        if (!file.exists()) return "rm: cannot remove '$target': No such file or directory"
        if (file.isDirectory && !recursive) return "rm: cannot remove '$target': Is a directory (use -r)"
        file.deleteRecursively()
        return "Removed ${toVirtualPath(file)}"
    }

    private fun handleCpMv(args: List<String>, move: Boolean): String {
        if (args.size < 2) return "Usage: ${if (move) "mv" else "cp"} <src> <dst>"
        val src = resolveSafeFile(args[0]) ?: return "Access denied"
        val dst = resolveSafeFile(args[1]) ?: return "Access denied"
        if (!src.exists()) return "Source not found: ${args[0]}"
        val finalDst = if (dst.isDirectory) File(dst, src.name) else dst
        finalDst.parentFile?.mkdirs()
        src.copyRecursively(finalDst, overwrite = true)
        if (move) src.deleteRecursively()
        return "${if (move) "Moved" else "Copied"} ${toVirtualPath(src)} -> ${toVirtualPath(finalDst)}"
    }

    private fun handleGrep(args: List<String>): String {
        if (args.size < 2) return "Usage: grep <pattern> <file>"
        val pattern = args[0]
        val file = resolveSafeFile(args[1]) ?: return "grep: access denied"
        if (!file.exists() || !file.isFile) return "grep: ${args[1]}: No such file"
        val matches = file.readLines().mapIndexedNotNull { idx, line ->
            if (line.contains(pattern, ignoreCase = true)) "${idx + 1}: $line" else null
        }
        return if (matches.isEmpty()) "(no matches)" else matches.take(40).joinToString("\n")
    }

    private fun handleFind(args: List<String>): String {
        val start = resolveSafeFile(args.firstOrNull() ?: ".") ?: return "find: access denied"
        val results = mutableListOf<String>()
        start.walkTopDown().maxDepth(4).forEach { f ->
            if (!f.name.startsWith(".")) results.add(toVirtualPath(f))
        }
        return results.take(60).joinToString("\n")
    }

    private fun handleWc(args: List<String>): String {
        val target = args.lastOrNull() ?: return "Usage: wc <file>"
        val file = resolveSafeFile(target) ?: return "wc: access denied"
        if (!file.exists() || !file.isFile) return "wc: $target: No such file"
        val text = file.readText()
        val lines = text.lines().size
        val words = text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
        return "$lines lines  $words words  ${file.length()} bytes  ${file.name}"
    }

    private fun handlePkg(args: List<String>): String {
        val sub = args.firstOrNull()?.lowercase() ?: "list"
        val osRelease = File(envManager.rootDir, "etc/os-release").takeIf { it.exists() }?.readText().orEmpty()
        return when (sub) {
            "list", "status", "info" -> """
                Installed TermMCP Linux Workspace Packages:
                  coreutils-sandbox/stable   9.4   [installed]
                  mcp-cli-bridge/stable      1.0   [installed]
                  browser-mcp-agent/stable   1.0   [installed]
                  curl-https-client/stable   8.7   [installed]
                  automation-scripts/stable  1.0   [installed]

                RootFS Metadata:
                ${osRelease.trim()}
            """.trimIndent()
            else -> "Usage: apt list | apt status"
        }
    }

    private fun handleCurl(args: List<String>): String {
        val url = args.firstOrNull { it.startsWith("https://") }
            ?: return "Usage: curl https://<host>/... (HTTPS public hosts only)"
        val uri = try { URI(url) } catch (_: Exception) { return "Invalid URL: $url" }
        val host = uri.host?.lowercase() ?: return "Invalid host in URL"
        if (isBlockedHost(host)) {
            return "Blocked: private, loopback, or metadata hosts are not allowed."
        }
        return try {
            val req = Request.Builder().url(url).header("User-Agent", "TermMCP-curl/1.0").build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty().take(1200)
                "HTTP ${resp.code} ${resp.message}\n$body"
            }
        } catch (e: Exception) {
            "curl error: ${e.localizedMessage ?: "network error"}"
        }
    }

    private fun isBlockedHost(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local") || host == "169.254.169.254") return true
        return try {
            val addr = InetAddress.getByName(host)
            addr.isLoopbackAddress || addr.isAnyLocalAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress
        } catch (_: Exception) {
            false
        }
    }

    private fun neofetchOutput(): String {
        val arch = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        val distro = envManager.downloadState.value.selectedDistroId
        val stat = StatFs(envManager.rootDir.absolutePath)
        val availMb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024L * 1024L)
        return """
            ████████╗███████╗██████╗ ███╗   ███╗
            ╚══██╔══╝██╔════╝██╔══██╗████╗ ████║  root@termmcp-linux
               ██║   █████╗  ██████╔╝██╔████╔██║  ------------------
               ██║   ██╔══╝  ██╔══██╗██║╚██╔╝██║  OS: $distro (ARM64 Workspace)
               ██║   ███████╗██║  ██║██║ ╚═╝ ██║  Host: ${Build.MANUFACTURER} ${Build.MODEL}
               ╚═╝   ╚══════╝╚═╝  ╚═╝╚═╝     ╚═╝  Kernel: Android ${Build.VERSION.RELEASE} ($arch)
                                                  Shell: termmcp-sh + MCP CLI
                                                  Free Storage: ${availMb} MB
        """.trimIndent()
    }

    private fun helpText(): String = """
        TermMCP Linux Environment Commands:
          Files:   ls [-la], cd, pwd, tree, cat, head, tail, mkdir, touch, rm, cp, mv, echo, grep, find, wc
          System:  uname -a, neofetch, df -h, free -m, uptime, ps, env, date, whoami, apt list
          Net:     curl https://...
          MCP:     mcp list | mcp tools | mcp call <tool> [key=val ...]
          AI:      ai "<automation command>"
          UI:      clear
    """.trimIndent()

    private fun tokenize(input: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inSingle = false
        var inDouble = false
        for (ch in input) {
            when {
                ch == '\'' && !inDouble -> inSingle = !inSingle
                ch == '"' && !inSingle -> inDouble = !inDouble
                ch.isWhitespace() && !inSingle && !inDouble -> {
                    if (cur.isNotEmpty()) {
                        out.add(cur.toString())
                        cur.clear()
                    }
                }
                else -> cur.append(ch)
            }
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }
}
