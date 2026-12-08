package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.AppPreferences
import com.example.data.AutomationLogEntity
import com.example.data.AutomationWorkflowEntity
import com.example.data.CustomMcpEntity
import com.example.data.PreferencesStore
import com.example.data.SecureKeyStore
import com.example.data.WorkbenchRepository
import com.example.engine.AiAutomationEngine
import com.example.engine.BrowserMcpController
import com.example.engine.CustomMcpClient
import com.example.engine.LinuxEnvironmentManager
import com.example.engine.LinuxTerminalEngine
import com.example.model.AgentChatMessage
import com.example.model.AiProviderId
import com.example.model.BrowserSessionState
import com.example.model.LinuxDownloadState
import com.example.model.LinuxEnvStatus
import com.example.model.McpToolDescriptor
import com.example.model.SocialPlatform
import com.example.model.TerminalLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "WorkbenchViewModel"

class WorkbenchViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val prefsStore = PreferencesStore(application)
    private val repository = WorkbenchRepository(db.workbenchDao(), prefsStore)
    val secureKeyStore = SecureKeyStore(application)

    val browserController = BrowserMcpController(application)
    val linuxEnvManager = LinuxEnvironmentManager(application)
    private val customMcpClient = CustomMcpClient()
    val aiEngine = AiAutomationEngine(secureKeyStore)

    private val lineIdGen = AtomicLong(1L)
    private val msgIdGen = AtomicLong(1L)

    val preferences: StateFlow<AppPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val customMcps: StateFlow<List<CustomMcpEntity>> = repository.customMcps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val workflows: StateFlow<List<AutomationWorkflowEntity>> = repository.workflows
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentLogs: StateFlow<List<AutomationLogEntity>> = repository.recentLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val browserState: StateFlow<BrowserSessionState> = browserController.sessionState
    val linuxDownloadState: StateFlow<LinuxDownloadState> = linuxEnvManager.downloadState

    private val _showLinuxInstaller = MutableStateFlow(true)
    val showLinuxInstaller: StateFlow<Boolean> = _showLinuxInstaller.asStateFlow()

    private val _terminalLines = MutableStateFlow(
        listOf(
            TerminalLine(lineIdGen.getAndIncrement(), "TermMCP Linux Workspace Shell v1.0", isAccent = true),
            TerminalLine(lineIdGen.getAndIncrement(), "Type 'help', 'neofetch', 'mcp list', or 'ai \"<command>\"'.")
        )
    )
    val terminalLines: StateFlow<List<TerminalLine>> = _terminalLines.asStateFlow()

    private val _terminalPrompt = MutableStateFlow("root@termmcp:~#")
    val terminalPrompt: StateFlow<String> = _terminalPrompt.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<AgentChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<AgentChatMessage>> = _chatMessages.asStateFlow()

    private val _isAgentBusy = MutableStateFlow(false)
    val isAgentBusy: StateFlow<Boolean> = _isAgentBusy.asStateFlow()

    private val _testingMcpId = MutableStateFlow<Long?>(null)
    val testingMcpId: StateFlow<Long?> = _testingMcpId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _userKeyProviders = MutableStateFlow(secureKeyStore.configuredProviders())
    val userKeyProviders: StateFlow<Set<AiProviderId>> = _userKeyProviders.asStateFlow()

    private val _autonomousStepLabel = MutableStateFlow<String?>(null)
    val autonomousStepLabel: StateFlow<String?> = _autonomousStepLabel.asStateFlow()

    private var downloadJob: Job? = null
    private var agentJob: Job? = null

    val terminalEngine: LinuxTerminalEngine = LinuxTerminalEngine(
        envManager = linuxEnvManager,
        onMcpCommand = { args -> handleTerminalMcpCli(args) },
        onAiCommand = { prompt -> runAiCommandInline(prompt) }
    )

    init {
        viewModelScope.launch {
            repository.seedStarterWorkflowsIfEmpty()
            val initialPrefs = repository.preferences.first()
            linuxEnvManager.syncInitialState(
                isInstalled = initialPrefs.linuxInstalled,
                distroId = initialPrefs.installedLinuxDistroId
            )
            _showLinuxInstaller.value = linuxEnvManager.downloadState.value.status != LinuxEnvStatus.READY
            _terminalPrompt.value = terminalEngine.currentPrompt()
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    // --- Browser MCP Actions ---

    fun openSocialPlatform(platform: SocialPlatform) {
        viewModelScope.launch {
            val res = browserController.openPlatform(platform)
            repository.logEvent("browser-mcp", "open_${platform.name.lowercase()}", res, true)
        }
    }

    fun navigateBrowser(url: String) {
        viewModelScope.launch {
            val res = browserController.navigate(url)
            repository.logEvent("browser-mcp", "navigate", res, !res.startsWith("Blocked"))
        }
    }

    fun toggleDesktopUserAgent() {
        viewModelScope.launch {
            val next = !browserState.value.desktopMode
            val res = browserController.setDesktopMode(next)
            repository.logEvent("browser-mcp", "set_ua", res, true)
        }
    }

    fun inspectBrowserSession() {
        viewModelScope.launch {
            val res = browserController.getSessionStatus()
            repository.logEvent("browser-mcp", "get_session_status", res, true)
            _statusBanner.value = "Session inspected. Open Agent or MCP Logs to view details."
        }
    }

    fun inspectBrowserDom() {
        viewModelScope.launch {
            val res = browserController.readPageDom(1800)
            repository.logEvent("browser-mcp", "read_page_dom", res, true)
            _statusBanner.value = "Captured live DOM snapshot (${res.length} chars)."
        }
    }

    // --- Linux Environment & Terminal Actions ---

    fun selectLinuxDistro(distroId: String) {
        linuxEnvManager.selectDistro(distroId)
    }

    fun startLinuxDownload() {
        if (downloadJob?.isActive == true) return
        val distroId = linuxDownloadState.value.selectedDistroId
        downloadJob = viewModelScope.launch {
            val result = linuxEnvManager.downloadAndInitialize(distroId) { profile ->
                repository.setLinuxInstalled(true, profile.id)
                repository.logEvent(
                    "linux-env",
                    "download_complete",
                    "Installed ${profile.name} (${profile.nominalSizeMb} MB profile)",
                    true
                )
            }
            if (result.isFailure) {
                repository.logEvent(
                    "linux-env",
                    "download_failed",
                    result.exceptionOrNull()?.localizedMessage ?: "Download failed",
                    false
                )
            }
        }
    }

    fun cancelLinuxDownload() {
        downloadJob?.cancel()
        downloadJob = null
        linuxEnvManager.cancelDownload()
    }

    fun continueToLinuxTerminal() {
        if (linuxDownloadState.value.status == LinuxEnvStatus.READY) {
            _showLinuxInstaller.value = false
            appendTerminalOutput(
                "Linux workspace mounted at ${linuxEnvManager.rootDir.absolutePath}. Ready.",
                isAccent = true
            )
        }
    }

    fun openLinuxEnvironmentManager() {
        _showLinuxInstaller.value = true
    }

    fun resetLinuxEnvironment() {
        downloadJob?.cancel()
        downloadJob = null
        viewModelScope.launch {
            linuxEnvManager.resetEnvironment()
            repository.setLinuxInstalled(false, linuxDownloadState.value.selectedDistroId)
            _showLinuxInstaller.value = true
            repository.logEvent("linux-env", "reset", "Cleared Linux rootfs workspace", true)
        }
    }

    fun executeTerminalCommand(raw: String) {
        val cmd = raw.trim()
        if (cmd.isEmpty()) return
        if (cmd == "clear") {
            _terminalLines.value = emptyList()
            return
        }
        val prompt = terminalEngine.currentPrompt()
        appendTerminalOutput("$prompt $cmd", isCommand = true)

        viewModelScope.launch {
            val output = try {
                terminalEngine.execute(cmd)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                "Terminal error: ${e.localizedMessage ?: "command failed"}"
            }
            _terminalPrompt.value = terminalEngine.currentPrompt()
            if (output.isNotBlank()) {
                val isErr = output.startsWith("bash:") || output.startsWith("Blocked") ||
                    output.startsWith("curl error") || output.startsWith("Terminal error:")
                appendTerminalOutput(output, isError = isErr)
            }
            repository.logEvent("linux-terminal", cmd.take(60), output.take(300), !output.startsWith("bash:"))
        }
    }

    fun clearTerminal() {
        _terminalLines.value = listOf(
            TerminalLine(lineIdGen.getAndIncrement(), "Terminal cleared. Type 'help' for commands.", isAccent = true)
        )
    }

    private fun appendTerminalOutput(
        text: String,
        isCommand: Boolean = false,
        isError: Boolean = false,
        isAccent: Boolean = false
    ) {
        _terminalLines.update { current ->
            val updated = current + TerminalLine(
                id = lineIdGen.getAndIncrement(),
                text = text,
                isCommand = isCommand,
                isError = isError,
                isAccent = isAccent
            )
            if (updated.size > 200) updated.takeLast(200) else updated
        }
    }

    // --- Custom MCP Server Management ---

    fun addCustomMcp(
        name: String,
        endpointUrl: String,
        transportType: String,
        description: String
    ) {
        val cleanName = name.trim()
        val cleanUrl = endpointUrl.trim()
        val validationError = customMcpClient.validateEndpointUrl(cleanUrl)
        if (cleanName.isEmpty()) {
            _statusBanner.value = "Please enter an MCP provider name."
            return
        }
        if (validationError != null) {
            _statusBanner.value = validationError
            return
        }
        viewModelScope.launch {
            val id = repository.addCustomMcp(
                CustomMcpEntity(
                    name = cleanName,
                    endpointUrl = cleanUrl,
                    transportType = transportType,
                    description = description.trim()
                )
            )
            repository.logEvent("custom-mcp", "add_server", "Added $cleanName ($cleanUrl)", true)
            _statusBanner.value = "Added MCP server '$cleanName'. Testing connection…"
            testCustomMcp(
                CustomMcpEntity(
                    id = id,
                    name = cleanName,
                    endpointUrl = cleanUrl,
                    transportType = transportType,
                    description = description.trim()
                )
            )
        }
    }

    fun toggleCustomMcp(mcp: CustomMcpEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.updateCustomMcp(mcp.copy(isEnabled = enabled))
        }
    }

    fun deleteCustomMcp(id: Long) {
        viewModelScope.launch {
            repository.deleteCustomMcp(id)
            repository.logEvent("custom-mcp", "delete_server", "Deleted MCP id=$id", true)
        }
    }

    fun testCustomMcp(mcp: CustomMcpEntity) {
        viewModelScope.launch {
            _testingMcpId.value = mcp.id
            val result = customMcpClient.discoverTools(mcp.name, mcp.endpointUrl)
            result.onSuccess { discovery ->
                repository.updateCustomMcp(
                    mcp.copy(
                        lastToolCount = discovery.tools.size,
                        lastStatus = "Connected (${discovery.protocolVersion}) · ${discovery.tools.size} tools",
                        discoveredToolsJson = discovery.rawToolsJson
                    )
                )
                repository.logEvent(
                    mcp.name,
                    "tools/list",
                    "Discovered ${discovery.tools.size} tools via MCP ${discovery.protocolVersion}",
                    true
                )
                _statusBanner.value = "${mcp.name}: connected with ${discovery.tools.size} tools."
            }.onFailure { err ->
                val reason = err.localizedMessage ?: "Connection failed"
                repository.updateCustomMcp(mcp.copy(lastStatus = "Error: ${reason.take(90)}"))
                repository.logEvent(mcp.name, "tools/list", reason, false)
                _statusBanner.value = "${mcp.name}: $reason"
            }
            _testingMcpId.value = null
        }
    }

    // --- AI Provider & Workflow Management ---

    fun selectAiProvider(provider: AiProviderId) {
        viewModelScope.launch {
            repository.setActiveProvider(provider)
            repository.logEvent("ai-engine", "select_provider", "Switched AI provider to ${provider.displayName}", true)
        }
    }

    fun selectModelForProvider(provider: AiProviderId, model: String) {
        viewModelScope.launch {
            repository.setModelForProvider(provider, model)
        }
    }

    fun saveProviderApiKey(provider: AiProviderId, apiKey: String) {
        secureKeyStore.saveApiKey(provider, apiKey)
        _userKeyProviders.value = secureKeyStore.configuredProviders()
        val hasKey = secureKeyStore.hasApiKey(provider)
        _statusBanner.value = if (hasKey) {
            "${provider.displayName} API key saved & encrypted on-device."
        } else {
            "${provider.displayName} API key removed."
        }
        viewModelScope.launch {
            repository.logEvent(
                "key-settings",
                if (hasKey) "save_key" else "clear_key",
                "Updated on-device encrypted key for ${provider.displayName}",
                true
            )
        }
    }

    fun clearProviderApiKey(provider: AiProviderId) {
        secureKeyStore.clearApiKey(provider)
        _userKeyProviders.value = secureKeyStore.configuredProviders()
        _statusBanner.value = "${provider.displayName} API key removed from device."
        viewModelScope.launch {
            repository.logEvent("key-settings", "clear_key", "Removed key for ${provider.displayName}", true)
        }
    }

    fun getMaskedKeyPreview(provider: AiProviderId): String =
        secureKeyStore.getMaskedPreview(provider)

    fun setBrowserMcpEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setBrowserMcpEnabled(enabled) }
    }

    fun setTerminalMcpEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setTerminalMcpEnabled(enabled) }
    }

    fun createWorkflow(title: String, platform: String, promptCommand: String) {
        val cleanTitle = title.trim()
        val cleanPrompt = promptCommand.trim()
        if (cleanTitle.isEmpty() || cleanPrompt.isEmpty()) {
            _statusBanner.value = "Workflow title and command are required."
            return
        }
        viewModelScope.launch {
            repository.addWorkflow(
                AutomationWorkflowEntity(
                    title = cleanTitle,
                    platform = platform,
                    promptCommand = cleanPrompt,
                    providerId = preferences.value.activeProvider.name
                )
            )
            repository.logEvent("workflow", "create", "Created workflow '$cleanTitle'", true)
        }
    }

    fun deleteWorkflow(id: Long) {
        viewModelScope.launch { repository.deleteWorkflow(id) }
    }

    fun clearLogs() {
        viewModelScope.launch { repository.clearLogs() }
    }

    fun clearChat() {
        _chatMessages.value = emptyList()
    }

    fun runWorkflow(workflow: AutomationWorkflowEntity) {
        sendAgentCommand(workflow.promptCommand, linkedWorkflow = workflow)
    }

    fun stopAutonomousRun() {
        agentJob?.cancel()
        agentJob = null
        _isAgentBusy.value = false
        _autonomousStepLabel.value = null
        _statusBanner.value = "Autonomous run stopped."
    }

    // --- Autonomous Multi-Step AI + MCP Agent Orchestrator ---

    fun sendAgentCommand(
        userPrompt: String,
        linkedWorkflow: AutomationWorkflowEntity? = null
    ) {
        val trimmed = userPrompt.trim()
        if (trimmed.isEmpty() || _isAgentBusy.value) return

        val prefs = preferences.value
        val provider = prefs.activeProvider
        val modelName = prefs.selectedModels[provider] ?: provider.defaultModel

        val userMsg = AgentChatMessage(
            id = msgIdGen.getAndIncrement(),
            role = "user",
            content = trimmed
        )
        _chatMessages.update { it + userMsg }
        _isAgentBusy.value = true
        _autonomousStepLabel.value = "Auto-Pilot · Planning task…"

        agentJob = viewModelScope.launch {
            try {
                val activeTools = collectActiveMcpTools(prefs)
                val browserSnap = buildBrowserContextSummary()
                val linuxReady = linuxDownloadState.value.status == LinuxEnvStatus.READY
                val systemPrompt = aiEngine.buildSystemPrompt(activeTools, browserSnap, linuxReady)

                val transcript = mutableListOf<Pair<String, String>>()
                _chatMessages.value.takeLast(8).forEach { m ->
                    val r = if (m.role == "assistant") "assistant" else "user"
                    transcript.add(r to m.content)
                }
                // Providers such as Gemini reject histories that start with an
                // assistant turn; drop leading assistant entries.
                while (transcript.firstOrNull()?.first == "assistant") {
                    transcript.removeAt(0)
                }

                var finalReply = ""
                var step = 0
                val maxToolSteps = 8

                while (step <= maxToolSteps) {
                    _autonomousStepLabel.value = "Auto-Pilot · Step ${minOf(step + 1, maxToolSteps)}/$maxToolSteps · Thinking…"
                    val assistantMsgId = msgIdGen.getAndIncrement()
                    _chatMessages.update {
                        it + AgentChatMessage(
                            id = assistantMsgId,
                            role = "assistant",
                            content = "",
                            providerLabel = "${provider.displayName} · $modelName",
                            isStreaming = true
                        )
                    }

                    val responseText = aiEngine.generateTurn(
                        provider = provider,
                        modelName = modelName,
                        systemPrompt = systemPrompt,
                        conversationTranscript = transcript,
                        onStreamChunk = { partial ->
                            val display = if (partial.trimStart().startsWith("[[TOOL_CALL")) {
                                "Auto-Pilot preparing MCP action…"
                            } else {
                                partial
                            }
                            updateMessage(assistantMsgId) { it.copy(content = display, isStreaming = true) }
                        }
                    )

                    val toolCall = aiEngine.parseToolCall(responseText)
                    if (toolCall != null && step < maxToolSteps) {
                        _autonomousStepLabel.value = "Auto-Pilot · Step ${step + 1}/$maxToolSteps · ${toolCall.toolName}"
                        updateMessage(assistantMsgId) {
                            it.copy(
                                role = "tool",
                                toolName = toolCall.toolName,
                                content = "Running ${toolCall.toolName}(${toolCall.args})…",
                                isStreaming = true
                            )
                        }
                        val toolResult = executeMcpTool(toolCall.toolName, toolCall.args, prefs)
                        updateMessage(assistantMsgId) {
                            it.copy(
                                role = "tool",
                                toolName = toolCall.toolName,
                                content = toolResult.take(900),
                                isStreaming = false
                            )
                        }
                        transcript.add("assistant" to responseText)
                        transcript.add("user" to "TOOL_RESULT (${toolCall.toolName}):\n$toolResult")
                        step++
                    } else {
                        finalReply = responseText
                        updateMessage(assistantMsgId) {
                            it.copy(content = finalReply, isStreaming = false)
                        }
                        break
                    }
                }

                if (linkedWorkflow != null) {
                    repository.updateWorkflow(
                        linkedWorkflow.copy(
                            lastRunStatus = "Completed",
                            lastRunSummary = finalReply.take(180),
                            lastRunAt = System.currentTimeMillis()
                        )
                    )
                }
                repository.logEvent(
                    provider.displayName,
                    "agent_automation",
                    "Prompt: ${trimmed.take(80)} -> ${finalReply.take(160)}",
                    true
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI automation timed out", e)
                appendErrorMessage("AI request timed out after fallback attempt. Please try again.")
                markWorkflowFailed(linkedWorkflow, "Timed out")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI automation failed", e)
                val msg = e.localizedMessage ?: "AI automation request failed."
                appendErrorMessage(msg)
                markWorkflowFailed(linkedWorkflow, msg)
                repository.logEvent(provider.displayName, "agent_error", msg, false)
            } finally {
                _isAgentBusy.value = false
                _autonomousStepLabel.value = null
            }
        }
    }

    private suspend fun markWorkflowFailed(workflow: AutomationWorkflowEntity?, err: String) {
        if (workflow != null) {
            repository.updateWorkflow(
                workflow.copy(
                    lastRunStatus = "Failed",
                    lastRunSummary = err.take(160),
                    lastRunAt = System.currentTimeMillis()
                )
            )
        }
    }

    private fun updateMessage(id: Long, transform: (AgentChatMessage) -> AgentChatMessage) {
        _chatMessages.update { list ->
            list.map { if (it.id == id) transform(it) else it }
        }
    }

    private fun appendErrorMessage(message: String) {
        _chatMessages.update { list ->
            val cleaned = list.filterNot { it.isStreaming && it.content.isBlank() }
                .map { if (it.isStreaming) it.copy(isStreaming = false) else it }
            cleaned + AgentChatMessage(
                id = msgIdGen.getAndIncrement(),
                role = "assistant",
                content = message,
                providerLabel = "Error",
                isError = true
            )
        }
    }

    suspend fun collectActiveMcpTools(prefs: AppPreferences): List<McpToolDescriptor> {
        val tools = mutableListOf<McpToolDescriptor>()
        if (prefs.browserMcpEnabled) {
            tools.addAll(BrowserMcpController.builtInTools)
        }
        if (prefs.terminalMcpEnabled) {
            tools.addAll(LinuxTerminalEngine.builtInTools)
        }
        val enabledCustom = repository.getEnabledCustomMcps()
        enabledCustom.forEach { mcp ->
            tools.addAll(customMcpClient.parseCachedTools(mcp.name, mcp.discoveredToolsJson))
        }
        return tools
    }

    private fun buildBrowserContextSummary(): String {
        val b = browserState.value
        return "URL=${b.currentUrl}, title='${b.pageTitle}', desktopUA=${b.desktopMode}, " +
            "cookies[WA=${b.whatsappCookiesPresent}, TG=${b.telegramCookiesPresent}, IG=${b.instagramCookiesPresent}]"
    }

    private suspend fun executeMcpTool(
        toolName: String,
        args: JSONObject,
        prefs: AppPreferences
    ): String {
        val result = when (toolName) {
            "browser_navigate" -> {
                if (!prefs.browserMcpEnabled) "Browser MCP is disabled in MCP Hub."
                else browserController.navigate(args.optString("url", SocialPlatform.WHATSAPP.url))
            }
            "browser_get_session_status" -> {
                if (!prefs.browserMcpEnabled) "Browser MCP is disabled in MCP Hub."
                else browserController.getSessionStatus()
            }
            "browser_read_page_dom" -> {
                if (!prefs.browserMcpEnabled) "Browser MCP is disabled in MCP Hub."
                else browserController.readPageDom(args.optInt("maxChars", 2200))
            }
            "browser_click_element" -> {
                if (!prefs.browserMcpEnabled) "Browser MCP is disabled in MCP Hub."
                else browserController.clickElement(args.optString("query"))
            }
            "browser_type_text" -> {
                if (!prefs.browserMcpEnabled) "Browser MCP is disabled in MCP Hub."
                else browserController.typeText(
                    selector = args.optString("selector"),
                    text = args.optString("text"),
                    pressEnter = args.optBoolean("pressEnter", false)
                )
            }
            "browser_scroll" -> {
                if (!prefs.browserMcpEnabled) "Browser MCP is disabled in MCP Hub."
                else browserController.scrollPage(args.optString("direction", "down"))
            }
            "browser_set_user_agent" -> {
                if (!prefs.browserMcpEnabled) "Browser MCP is disabled in MCP Hub."
                else browserController.setDesktopMode(args.optBoolean("desktop", true))
            }
            "browser_list_clickable" -> {
                if (!prefs.browserMcpEnabled) "Browser MCP is disabled in MCP Hub."
                else browserController.listClickableElements()
            }
            "browser_wait" -> {
                browserController.waitSeconds(args.optInt("seconds", 2))
            }
            "terminal_exec" -> {
                if (!prefs.terminalMcpEnabled) "Terminal MCP is disabled in MCP Hub."
                else terminalEngine.execute(args.optString("command", "uname -a"))
            }
            "terminal_read_file" -> {
                if (!prefs.terminalMcpEnabled) "Terminal MCP is disabled in MCP Hub."
                else terminalEngine.readWorkspaceFile(args.optString("path", "/etc/os-release"))
            }
            "terminal_write_file" -> {
                if (!prefs.terminalMcpEnabled) "Terminal MCP is disabled in MCP Hub."
                else terminalEngine.writeWorkspaceFile(
                    args.optString("path", "/root/workspace/output.txt"),
                    args.optString("content", "")
                )
            }
            "terminal_system_info" -> {
                val linuxStatus = linuxDownloadState.value
                "LinuxEnv=${linuxStatus.status}, Distro=${linuxStatus.selectedDistroId}, FreeStorage=${linuxEnvManager.getAvailableStorageMb()}MB\n" +
                    terminalEngine.execute("uname -a")
            }
            else -> invokeCustomMcpTool(toolName, args)
        }
        repository.logEvent("mcp-tool", toolName, result, !result.startsWith("Error"))
        return result
    }

    private suspend fun invokeCustomMcpTool(toolName: String, args: JSONObject): String {
        val enabledCustom = repository.getEnabledCustomMcps()
        for (mcp in enabledCustom) {
            val tools = customMcpClient.parseCachedTools(mcp.name, mcp.discoveredToolsJson)
            if (tools.any { it.toolName == toolName }) {
                val callResult = customMcpClient.callTool(mcp.endpointUrl, toolName, args)
                return callResult.getOrElse { "Error calling ${mcp.name}/$toolName: ${it.localizedMessage}" }
            }
        }
        return "Unknown MCP tool: $toolName"
    }

    private suspend fun handleTerminalMcpCli(args: List<String>): String {
        val sub = args.firstOrNull()?.lowercase() ?: "list"
        val prefs = preferences.value
        return when (sub) {
            "list" -> buildString {
                appendLine("ACTIVE MCP SERVERS:")
                appendLine("  [builtin] browser-mcp          (${if (prefs.browserMcpEnabled) "ENABLED" else "DISABLED"}) · 7 tools")
                appendLine("  [builtin] linux-terminal-mcp   (${if (prefs.terminalMcpEnabled) "ENABLED" else "DISABLED"}) · 4 tools")
                val customs = repository.getEnabledCustomMcps()
                if (customs.isEmpty()) {
                    appendLine("  (No custom MCP servers enabled — add them in the MCP & AI tab)")
                } else {
                    customs.forEach { c ->
                        appendLine("  [custom]  ${c.name} -> ${c.endpointUrl} (${c.lastToolCount} tools)")
                    }
                }
            }.trimEnd()
            "tools" -> {
                val tools = collectActiveMcpTools(prefs)
                tools.joinToString("\n") { "  ${it.toolName.padEnd(28)} [${it.serverName}]" }
            }
            "call" -> {
                val toolName = args.getOrNull(1)
                    ?: return "Usage: mcp call <tool_name> [key=value ...]"
                val jsonArgs = JSONObject()
                args.drop(2).forEach { pair ->
                    val idx = pair.indexOf('=')
                    if (idx > 0) {
                        val k = pair.substring(0, idx)
                        val v = pair.substring(idx + 1)
                        when {
                            v.equals("true", true) -> jsonArgs.put(k, true)
                            v.equals("false", true) -> jsonArgs.put(k, false)
                            v.toIntOrNull() != null -> jsonArgs.put(k, v.toInt())
                            else -> jsonArgs.put(k, v)
                        }
                    }
                }
                executeMcpTool(toolName, jsonArgs, prefs)
            }
            else -> "Usage: mcp list | mcp tools | mcp call <tool_name> [key=value ...]"
        }
    }

    private suspend fun runAiCommandInline(prompt: String): String {
        val prefs = preferences.value
        val provider = prefs.activeProvider
        val model = prefs.selectedModels[provider] ?: provider.defaultModel
        val tools = collectActiveMcpTools(prefs)
        val systemPrompt = aiEngine.buildSystemPrompt(
            availableTools = tools,
            browserSummary = buildBrowserContextSummary(),
            linuxReady = linuxDownloadState.value.status == LinuxEnvStatus.READY
        )
        return try {
            val reply = aiEngine.generateTurn(
                provider = provider,
                modelName = model,
                systemPrompt = systemPrompt,
                conversationTranscript = listOf("user" to prompt),
                onStreamChunk = {}
            )
            val toolCall = aiEngine.parseToolCall(reply)
            if (toolCall != null) {
                val toolOut = executeMcpTool(toolCall.toolName, toolCall.args, prefs)
                "[MCP:${toolCall.toolName}]\n$toolOut"
            } else {
                reply
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "AI error: ${e.localizedMessage ?: "request failed"}"
        }
    }

    override fun onCleared() {
        super.onCleared()
        downloadJob?.cancel()
        agentJob?.cancel()
        browserController.destroy()
    }
}
