package com.example.model

enum class AiProviderId(
    val displayName: String,
    val badge: String,
    val defaultModel: String,
    val availableModels: List<String>,
    val endpointLabel: String,
    val requiresThirdPartySecret: Boolean
) {
    GEMINI_FIREBASE(
        displayName = "Gemini (Firebase AI)",
        badge = "Built-in · No Key",
        defaultModel = "gemini-4-hydrogen",
        availableModels = listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-3.8-flash"),
        endpointLabel = "Firebase AI Logic (App Check)",
        requiresThirdPartySecret = false
    ),
    XAI_GROK(
        displayName = "xAI Grok / xGrok",
        badge = "xAI API",
        defaultModel = "grok-3-mini",
        availableModels = listOf("grok-3-mini", "grok-3", "grok-2-latest"),
        endpointLabel = "https://api.x.ai/v1/chat/completions",
        requiresThirdPartySecret = true
    ),
    OPENAI_CODEX(
        displayName = "OpenAI / Codex",
        badge = "OpenAI API",
        defaultModel = "gpt-4o-mini",
        availableModels = listOf("gpt-4o-mini", "o4-mini", "codex-mini-latest", "gpt-4.1-mini"),
        endpointLabel = "https://api.openai.com/v1/chat/completions",
        requiresThirdPartySecret = true
    ),
    ANTHROPIC_CLAUDE(
        displayName = "Anthropic Claude",
        badge = "Anthropic API",
        defaultModel = "claude-sonnet-4-20250514",
        availableModels = listOf("claude-sonnet-4-20250514", "claude-3-5-haiku-latest"),
        endpointLabel = "https://api.anthropic.com/v1/messages",
        requiresThirdPartySecret = true
    )
}

enum class SocialPlatform(
    val title: String,
    val url: String,
    val hostPattern: String,
    val preferDesktopUa: Boolean,
    val loginTip: String
) {
    WHATSAPP(
        title = "WhatsApp",
        url = "https://web.whatsapp.com/",
        hostPattern = "web.whatsapp.com",
        preferDesktopUa = true,
        loginTip = "Use Desktop UA & link via QR code or phone number on web.whatsapp.com."
    ),
    TELEGRAM(
        title = "Telegram",
        url = "https://web.telegram.org/a/",
        hostPattern = "web.telegram.org",
        preferDesktopUa = true,
        loginTip = "Sign in officially via QR code or phone OTP on web.telegram.org."
    ),
    INSTAGRAM(
        title = "Instagram",
        url = "https://www.instagram.com/",
        hostPattern = "instagram.com",
        preferDesktopUa = false,
        loginTip = "Sign in officially on instagram.com; cookies persist across sessions."
    )
}

data class LinuxDistroProfile(
    val id: String,
    val name: String,
    val version: String,
    val nominalSizeMb: Int,
    val description: String,
    val archiveUrl: String,
    val packages: List<String>
)

object LinuxDistroCatalog {
    val profiles: List<LinuxDistroProfile> = listOf(
        LinuxDistroProfile(
            id = "ubuntu_24_04_full",
            name = "Ubuntu 24.04 LTS Workspace",
            version = "24.04.2 Noble (ARM64 RootFS + Dev Workspace)",
            nominalSizeMb = 386,
            description = "Full on-device Linux rootfs layout (386 MB profile) with Ubuntu base archive, MCP CLI bridge, automation templates, and POSIX shell workspace.",
            archiveUrl = "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.2-base-arm64.tar.gz",
            packages = listOf("coreutils", "bash-env", "mcp-cli", "curl-http", "jq-lite", "automation-sdk")
        ),
        LinuxDistroProfile(
            id = "debian_12_bookworm",
            name = "Debian 12 Bookworm Studio",
            version = "12.9 Bookworm (ARM64 RootFS + MCP Pack)",
            nominalSizeMb = 394,
            description = "Stable Debian Linux workspace (394 MB profile) optimized for long-running MCP automation scripts and structured log pipelines.",
            archiveUrl = "https://deb.debian.org/debian/dists/bookworm/main/installer-arm64/current/images/netboot/debian-installer-arm64-netboot.tar.gz",
            packages = listOf("coreutils", "posix-sh", "mcp-cli", "curl-http", "log-tools", "net-diag")
        ),
        LinuxDistroProfile(
            id = "alpine_3_21_core",
            name = "Alpine Linux 3.21 Fast Core",
            version = "3.21.3 Minimal ARM64",
            nominalSizeMb = 14,
            description = "Ultra-fast lightweight Linux rootfs download (~14 MB) for instant terminal setup on limited mobile data.",
            archiveUrl = "https://dl-cdn.alpinelinux.org/alpine/v3.21/releases/aarch64/alpine-minirootfs-3.21.3-aarch64.tar.gz",
            packages = listOf("busybox-env", "mcp-cli", "curl-http")
        )
    )

    fun byId(id: String): LinuxDistroProfile =
        profiles.firstOrNull { it.id == id } ?: profiles.first()
}

enum class LinuxEnvStatus {
    NOT_INSTALLED,
    DOWNLOADING,
    EXTRACTING,
    READY,
    ERROR
}

data class LinuxDownloadState(
    val status: LinuxEnvStatus = LinuxEnvStatus.NOT_INSTALLED,
    val selectedDistroId: String = LinuxDistroCatalog.profiles.first().id,
    val progressFraction: Float = 0f,
    val downloadedMb: Float = 0f,
    val totalMb: Float = 386f,
    val speedMbps: Float = 0f,
    val stageMessage: String = "Ready to download Linux environment",
    val errorMessage: String? = null,
    val rootfsPath: String = ""
)

data class McpToolDescriptor(
    val serverName: String,
    val toolName: String,
    val description: String,
    val inputHint: String
)

data class TerminalLine(
    val id: Long,
    val text: String,
    val isCommand: Boolean = false,
    val isError: Boolean = false,
    val isAccent: Boolean = false
)

data class AgentChatMessage(
    val id: Long,
    val role: String, // "user", "assistant", "tool"
    val content: String,
    val providerLabel: String = "",
    val toolName: String? = null,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class BrowserSessionState(
    val currentUrl: String = SocialPlatform.WHATSAPP.url,
    val pageTitle: String = "WhatsApp Web",
    val isLoading: Boolean = false,
    val loadProgress: Int = 0,
    val desktopMode: Boolean = true,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val whatsappCookiesPresent: Boolean = false,
    val telegramCookiesPresent: Boolean = false,
    val instagramCookiesPresent: Boolean = false,
    val lastMcpInspection: String = "",
    val loadError: String? = null
)
