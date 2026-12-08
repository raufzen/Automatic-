package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AiProviderId
import com.example.model.LinuxDistroCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore by preferencesDataStore(name = "termmcp_prefs")

data class AppPreferences(
    val activeProvider: AiProviderId = AiProviderId.GEMINI_FIREBASE,
    val selectedModels: Map<AiProviderId, String> = AiProviderId.entries.associateWith { it.defaultModel },
    val browserMcpEnabled: Boolean = true,
    val terminalMcpEnabled: Boolean = true,
    val desktopUaDefault: Boolean = true,
    val linuxInstalled: Boolean = false,
    val installedLinuxDistroId: String = LinuxDistroCatalog.profiles.first().id
)

class PreferencesStore(private val context: Context) {

    private object Keys {
        val ACTIVE_PROVIDER = stringPreferencesKey("active_provider")
        val MODEL_GEMINI = stringPreferencesKey("model_gemini")
        val MODEL_GROK = stringPreferencesKey("model_grok")
        val MODEL_OPENAI = stringPreferencesKey("model_openai")
        val MODEL_ANTHROPIC = stringPreferencesKey("model_anthropic")
        val BROWSER_MCP_ENABLED = booleanPreferencesKey("browser_mcp_enabled")
        val TERMINAL_MCP_ENABLED = booleanPreferencesKey("terminal_mcp_enabled")
        val DESKTOP_UA_DEFAULT = booleanPreferencesKey("desktop_ua_default")
        val LINUX_INSTALLED = booleanPreferencesKey("linux_installed")
        val INSTALLED_LINUX_DISTRO = stringPreferencesKey("installed_linux_distro")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data
        .catch { error ->
            // A corrupted DataStore must not crash app startup; fall back to defaults.
            if (error is IOException) {
                emit(emptyPreferences())
            } else {
                throw error
            }
        }
        .map { prefs ->
        val provider = prefs[Keys.ACTIVE_PROVIDER]?.let { name ->
            AiProviderId.entries.firstOrNull { it.name == name }
        } ?: AiProviderId.GEMINI_FIREBASE

        val models = mapOf(
            AiProviderId.GEMINI_FIREBASE to (prefs[Keys.MODEL_GEMINI] ?: AiProviderId.GEMINI_FIREBASE.defaultModel),
            AiProviderId.XAI_GROK to (prefs[Keys.MODEL_GROK] ?: AiProviderId.XAI_GROK.defaultModel),
            AiProviderId.OPENAI_CODEX to (prefs[Keys.MODEL_OPENAI] ?: AiProviderId.OPENAI_CODEX.defaultModel),
            AiProviderId.ANTHROPIC_CLAUDE to (prefs[Keys.MODEL_ANTHROPIC] ?: AiProviderId.ANTHROPIC_CLAUDE.defaultModel)
        )

        AppPreferences(
            activeProvider = provider,
            selectedModels = models,
            browserMcpEnabled = prefs[Keys.BROWSER_MCP_ENABLED] ?: true,
            terminalMcpEnabled = prefs[Keys.TERMINAL_MCP_ENABLED] ?: true,
            desktopUaDefault = prefs[Keys.DESKTOP_UA_DEFAULT] ?: true,
            linuxInstalled = prefs[Keys.LINUX_INSTALLED] ?: false,
            installedLinuxDistroId = prefs[Keys.INSTALLED_LINUX_DISTRO] ?: LinuxDistroCatalog.profiles.first().id
        )
    }

    suspend fun setActiveProvider(provider: AiProviderId) {
        context.dataStore.edit { it[Keys.ACTIVE_PROVIDER] = provider.name }
    }

    suspend fun setModelForProvider(provider: AiProviderId, model: String) {
        context.dataStore.edit { prefs ->
            when (provider) {
                AiProviderId.GEMINI_FIREBASE -> prefs[Keys.MODEL_GEMINI] = model
                AiProviderId.XAI_GROK -> prefs[Keys.MODEL_GROK] = model
                AiProviderId.OPENAI_CODEX -> prefs[Keys.MODEL_OPENAI] = model
                AiProviderId.ANTHROPIC_CLAUDE -> prefs[Keys.MODEL_ANTHROPIC] = model
            }
        }
    }

    suspend fun setBrowserMcpEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BROWSER_MCP_ENABLED] = enabled }
    }

    suspend fun setTerminalMcpEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TERMINAL_MCP_ENABLED] = enabled }
    }

    suspend fun setLinuxInstalled(installed: Boolean, distroId: String) {
        context.dataStore.edit {
            it[Keys.LINUX_INSTALLED] = installed
            it[Keys.INSTALLED_LINUX_DISTRO] = distroId
        }
    }
}
