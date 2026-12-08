package com.example.data

import com.example.model.AiProviderId
import kotlinx.coroutines.flow.Flow

class WorkbenchRepository(
    private val dao: WorkbenchDao,
    private val prefs: PreferencesStore
) {
    val customMcps: Flow<List<CustomMcpEntity>> = dao.observeCustomMcps()
    val workflows: Flow<List<AutomationWorkflowEntity>> = dao.observeWorkflows()
    val recentLogs: Flow<List<AutomationLogEntity>> = dao.observeRecentLogs()
    val preferences: Flow<AppPreferences> = prefs.preferencesFlow

    suspend fun seedStarterWorkflowsIfEmpty() {
        if (dao.countWorkflows() > 0) return
        val starters = listOf(
            AutomationWorkflowEntity(
                title = "WhatsApp Web Session & Unread Scan",
                platform = "WhatsApp",
                promptCommand = "Open WhatsApp Web via browser MCP, verify if my official login session is active, and summarize any visible unread chats or QR status.",
                providerId = AiProviderId.GEMINI_FIREBASE.name
            ),
            AutomationWorkflowEntity(
                title = "Telegram Web Inbox Check",
                platform = "Telegram",
                promptCommand = "Navigate browser MCP to Telegram Web, inspect visible page content, and list the top conversations or login prompt.",
                providerId = AiProviderId.GEMINI_FIREBASE.name
            ),
            AutomationWorkflowEntity(
                title = "Instagram Web Feed & Notifications",
                platform = "Instagram",
                promptCommand = "Open Instagram in browser MCP, inspect the active web session, and report whether notifications or DMs are visible.",
                providerId = AiProviderId.GEMINI_FIREBASE.name
            ),
            AutomationWorkflowEntity(
                title = "Linux Workspace & MCP Diagnostics",
                platform = "Terminal",
                promptCommand = "Run uname -a and df -h in the Linux terminal MCP, then summarize workspace readiness and active MCP tools.",
                providerId = AiProviderId.GEMINI_FIREBASE.name
            )
        )
        starters.forEach { dao.insertWorkflow(it) }
    }

    suspend fun getEnabledCustomMcps(): List<CustomMcpEntity> = dao.getEnabledCustomMcps()

    suspend fun addCustomMcp(mcp: CustomMcpEntity): Long = dao.insertCustomMcp(mcp)

    suspend fun updateCustomMcp(mcp: CustomMcpEntity) = dao.updateCustomMcp(mcp)

    suspend fun deleteCustomMcp(id: Long) = dao.deleteCustomMcp(id)

    suspend fun addWorkflow(workflow: AutomationWorkflowEntity): Long = dao.insertWorkflow(workflow)

    suspend fun updateWorkflow(workflow: AutomationWorkflowEntity) = dao.updateWorkflow(workflow)

    suspend fun deleteWorkflow(id: Long) = dao.deleteWorkflow(id)

    suspend fun logEvent(source: String, action: String, detail: String, success: Boolean = true) {
        dao.insertLog(
            AutomationLogEntity(
                source = source,
                action = action,
                detail = detail.take(600),
                success = success
            )
        )
    }

    suspend fun clearLogs() = dao.clearLogs()

    suspend fun setActiveProvider(provider: AiProviderId) = prefs.setActiveProvider(provider)

    suspend fun setModelForProvider(provider: AiProviderId, model: String) =
        prefs.setModelForProvider(provider, model)

    suspend fun setBrowserMcpEnabled(enabled: Boolean) = prefs.setBrowserMcpEnabled(enabled)

    suspend fun setTerminalMcpEnabled(enabled: Boolean) = prefs.setTerminalMcpEnabled(enabled)

    suspend fun setLinuxInstalled(installed: Boolean, distroId: String) =
        prefs.setLinuxInstalled(installed, distroId)
}
