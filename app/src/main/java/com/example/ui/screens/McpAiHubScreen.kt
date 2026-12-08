package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppPreferences
import com.example.data.AutomationLogEntity
import com.example.data.CustomMcpEntity
import com.example.engine.BrowserMcpController
import com.example.engine.LinuxTerminalEngine
import com.example.model.AiProviderId
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VioletTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun McpAiHubScreen(
    preferences: AppPreferences,
    customMcps: List<CustomMcpEntity>,
    recentLogs: List<AutomationLogEntity>,
    testingMcpId: Long?,
    userKeyProviders: Set<AiProviderId>,
    getMaskedKeyPreview: (AiProviderId) -> String,
    onSaveProviderApiKey: (AiProviderId, String) -> Unit,
    onClearProviderApiKey: (AiProviderId) -> Unit,
    onSelectProvider: (AiProviderId) -> Unit,
    onSelectModel: (AiProviderId, String) -> Unit,
    onToggleBrowserMcp: (Boolean) -> Unit,
    onToggleTerminalMcp: (Boolean) -> Unit,
    onAddCustomMcp: (name: String, url: String, transport: String, desc: String) -> Unit,
    onToggleCustomMcp: (CustomMcpEntity, Boolean) -> Unit,
    onTestCustomMcp: (CustomMcpEntity) -> Unit,
    onDeleteCustomMcp: (Long) -> Unit,
    onClearLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddMcpDialog by remember { mutableStateOf(false) }
    var editingKeyProvider by remember { mutableStateOf<AiProviderId?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "ai_providers_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.hub_ai_providers_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                LiquidGlassSurface(
                    cornerRadius = 18.dp,
                    accentTint = CyanSecondary
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = CyanSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.hub_secrets_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        items(AiProviderId.entries, key = { it.name }) { provider ->
            val hasUserKey = provider in userKeyProviders
            AiProviderCard(
                provider = provider,
                isActive = preferences.activeProvider == provider,
                selectedModel = preferences.selectedModels[provider] ?: provider.defaultModel,
                hasUserKey = hasUserKey,
                maskedKeyPreview = if (hasUserKey) getMaskedKeyPreview(provider) else "",
                onSelectProvider = { onSelectProvider(provider) },
                onSelectModel = { model -> onSelectModel(provider, model) },
                onConfigureKey = { editingKeyProvider = provider }
            )
        }

        item(key = "builtin_mcp_header") {
            Text(
                text = stringResource(R.string.hub_builtin_mcp_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        item(key = "builtin_mcp_cards") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                BuiltInMcpCard(
                    title = "browser-mcp",
                    subtitle = "Official WebView bridge for WhatsApp Web, Telegram Web, Instagram DOM & autonomous clicks",
                    toolCount = BrowserMcpController.builtInTools.size,
                    icon = Icons.Default.Language,
                    accent = EmeraldPrimary,
                    enabled = preferences.browserMcpEnabled,
                    testTag = "toggle_browser_mcp",
                    onToggle = onToggleBrowserMcp
                )
                BuiltInMcpCard(
                    title = "linux-terminal-mcp",
                    subtitle = "Sandboxed Linux rootfs workspace, POSIX shell commands & MCP CLI bridge",
                    toolCount = LinuxTerminalEngine.builtInTools.size,
                    icon = Icons.Default.Terminal,
                    accent = CyanSecondary,
                    enabled = preferences.terminalMcpEnabled,
                    testTag = "toggle_terminal_mcp",
                    onToggle = onToggleTerminalMcp
                )
            }
        }

        item(key = "custom_mcp_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.hub_custom_mcp_title),
                    style = MaterialTheme.typography.titleLarge
                )
                LiquidGlassPill(
                    accent = VioletTertiary,
                    selected = true,
                    onClick = { showAddMcpDialog = true },
                    modifier = Modifier.testTag("add_custom_mcp_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = VioletTertiary, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.hub_add_mcp), style = MaterialTheme.typography.labelLarge, color = VioletTertiary)
                    }
                }
            }
        }

        if (customMcps.isEmpty()) {
            item(key = "empty_custom_mcp") {
                LiquidGlassSurface(
                    cornerRadius = 22.dp,
                    accentTint = AuroraViolet
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Hub,
                            contentDescription = null,
                            tint = VioletTertiary,
                            modifier = Modifier.size(26.dp)
                        )
                        Column {
                            Text(
                                text = "No Custom MCP Providers Yet",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Add any HTTPS JSON-RPC 2.0 MCP server (Streamable HTTP or SSE) to discover tools and connect them to your autonomous AI agent.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(customMcps, key = { it.id }) { mcp ->
                CustomMcpCard(
                    mcp = mcp,
                    isTesting = testingMcpId == mcp.id,
                    onToggle = { onToggleCustomMcp(mcp, it) },
                    onTest = { onTestCustomMcp(mcp) },
                    onDelete = { onDeleteCustomMcp(mcp.id) }
                )
            }
        }

        item(key = "logs_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.hub_recent_logs),
                    style = MaterialTheme.typography.titleLarge
                )
                if (recentLogs.isNotEmpty()) {
                    IconButton(
                        onClick = onClearLogs,
                        modifier = Modifier.testTag("clear_logs_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Clear execution logs",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (recentLogs.isEmpty()) {
            item(key = "empty_logs") {
                Text(
                    text = "No MCP or AI events logged yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(recentLogs.take(20), key = { it.id }) { log ->
                LogEntryRow(log = log)
            }
        }
    }

    if (showAddMcpDialog) {
        AddCustomMcpDialog(
            onDismiss = { showAddMcpDialog = false },
            onAdd = { name, url, transport, desc ->
                onAddCustomMcp(name, url, transport, desc)
                showAddMcpDialog = false
            }
        )
    }

    editingKeyProvider?.let { provider ->
        val hasSaved = provider in userKeyProviders
        ApiKeySettingsDialog(
            provider = provider,
            hasSavedKey = hasSaved,
            maskedPreview = if (hasSaved) getMaskedKeyPreview(provider) else "",
            onDismiss = { editingKeyProvider = null },
            onSaveKey = { newKey ->
                onSaveProviderApiKey(provider, newKey)
                editingKeyProvider = null
            },
            onClearKey = {
                onClearProviderApiKey(provider)
                editingKeyProvider = null
            }
        )
    }
}

@Composable
private fun AiProviderCard(
    provider: AiProviderId,
    isActive: Boolean,
    selectedModel: String,
    hasUserKey: Boolean,
    maskedKeyPreview: String,
    onSelectProvider: () -> Unit,
    onSelectModel: (String) -> Unit,
    onConfigureKey: () -> Unit
) {
    val isReady = hasUserKey || provider == AiProviderId.GEMINI_FIREBASE
    LiquidGlassSurface(
        cornerRadius = 22.dp,
        accentTint = if (isActive) EmeraldPrimary else AuroraCyan,
        elevated = isActive,
        onClick = onSelectProvider,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("provider_card_${provider.name}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isActive) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Active provider",
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = provider.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (maskedKeyPreview.isNotBlank()) {
                                "Key: $maskedKeyPreview (Encrypted)"
                            } else {
                                provider.endpointLabel
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                LiquidGlassPill(
                    accent = if (isReady) EmeraldPrimary else AmberAccent,
                    selected = true
                ) {
                    Text(
                        text = when {
                            hasUserKey -> "User Key Saved"
                            provider == AiProviderId.GEMINI_FIREBASE -> "No Key Needed"
                            else -> "BYOK · Add Key"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isReady) EmeraldPrimary else AmberAccent,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    provider.availableModels.forEach { model ->
                        val chosen = model == selectedModel
                        LiquidGlassPill(
                            accent = CyanSecondary,
                            selected = chosen,
                            onClick = {
                                onSelectProvider()
                                onSelectModel(model)
                            },
                            modifier = Modifier.testTag("model_chip_${provider.name}_$model")
                        ) {
                            Text(
                                text = model,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (chosen) CyanSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                LiquidGlassPill(
                    accent = EmeraldPrimary,
                    selected = true,
                    onClick = onConfigureKey,
                    modifier = Modifier.testTag("configure_key_${provider.name}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "Configure API key for ${provider.displayName}",
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (hasUserKey) stringResource(R.string.hub_update_key) else stringResource(R.string.hub_configure_key),
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ApiKeySettingsDialog(
    provider: AiProviderId,
    hasSavedKey: Boolean,
    maskedPreview: String,
    onDismiss: () -> Unit,
    onSaveKey: (String) -> Unit,
    onClearKey: () -> Unit
) {
    var keyInput by remember(provider) { mutableStateOf("") }
    var showPlain by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Key, contentDescription = null, tint = EmeraldPrimary)
                Text(
                    text = "${provider.displayName} Key",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (provider == AiProviderId.GEMINI_FIREBASE) {
                        "No developer API key is bundled. Enter your own Gemini API key here (encrypted on-device), or leave blank to use built-in keyless Firebase AI."
                    } else {
                        "Enter your personal ${provider.displayName} API key. It is encrypted locally using Android Keystore and never bundled in the app."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (hasSavedKey && maskedPreview.isNotBlank()) {
                    LiquidGlassPill(accent = EmeraldPrimary, selected = true) {
                        Text(
                            text = "Saved Key: $maskedPreview",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text("Paste API Key") },
                    placeholder = { Text("sk-... / xai-... / AIza...") },
                    singleLine = true,
                    visualTransformation = if (showPlain) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { showPlain = !showPlain },
                            modifier = Modifier.testTag("toggle_key_visibility")
                        ) {
                            Icon(
                                imageVector = if (showPlain) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showPlain) "Hide API key" else "Show API key"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("provider_api_key_input")
                )

                if (hasSavedKey) {
                    OutlinedButton(
                        onClick = onClearKey,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clear_provider_key_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = ErrorCoral,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Remove Saved Key", color = ErrorCoral)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveKey(keyInput) },
                enabled = keyInput.isNotBlank(),
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                modifier = Modifier.testTag("save_provider_key_button")
            ) {
                Text("Save Encrypted")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun BuiltInMcpCard(
    title: String,
    subtitle: String,
    toolCount: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    enabled: Boolean,
    testTag: String,
    onToggle: (Boolean) -> Unit
) {
    LiquidGlassSurface(
        cornerRadius = 22.dp,
        accentTint = if (enabled) accent else AuroraCyan,
        elevated = enabled
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassPill(
                accent = accent,
                selected = true,
                modifier = Modifier.size(44.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontFamily = JetBrainsMonoFontFamily)
                    Text("$toolCount tools", style = MaterialTheme.typography.labelSmall, color = accent)
                }
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun CustomMcpCard(
    mcp: CustomMcpEntity,
    isTesting: Boolean,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onDelete: () -> Unit
) {
    LiquidGlassSurface(
        cornerRadius = 22.dp,
        accentTint = if (mcp.isEnabled) VioletTertiary else AuroraCyan,
        elevated = mcp.isEnabled
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(mcp.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = mcp.endpointUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = CyanSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = mcp.isEnabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("toggle_custom_mcp_${mcp.id}")
                )
            }
            if (mcp.description.isNotBlank()) {
                Text(
                    text = mcp.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${mcp.transportType} · ${mcp.lastStatus}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (mcp.lastStatus.startsWith("Error")) ErrorCoral else EmeraldPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row {
                    IconButton(
                        onClick = onTest,
                        enabled = !isTesting,
                        modifier = Modifier.testTag("test_custom_mcp_${mcp.id}")
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Test MCP tools/list", tint = CyanSecondary)
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_custom_mcp_${mcp.id}")
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete custom MCP", tint = ErrorCoral)
                    }
                }
            }
        }
    }
}

@Composable
private fun LogEntryRow(log: AutomationLogEntity) {
    val timeStr = remember(log.timestamp) {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(log.timestamp))
    }
    LiquidGlassSurface(
        cornerRadius = 16.dp,
        accentTint = if (log.success) EmeraldPrimary else ErrorCoral,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(11.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 5.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (log.success) EmeraldPrimary else ErrorCoral)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${log.source} · ${log.action}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanSecondary
                    )
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = log.detail,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AddCustomMcpDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, url: String, transport: String, desc: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("https://") }
    var transport by remember { mutableStateOf("Streamable HTTP") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text("Add Custom MCP Provider", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Provider Name") },
                    placeholder = { Text("e.g., Notion MCP or Custom API") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mcp_name_input")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("HTTPS MCP Endpoint URL") },
                    placeholder = { Text("https://mcp.example.com/mcp") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mcp_url_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Streamable HTTP", "SSE").forEach { mode ->
                        FilterChip(
                            selected = transport == mode,
                            onClick = { transport = mode },
                            label = { Text(mode) }
                        )
                    }
                }
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, url, transport, desc) },
                enabled = name.isNotBlank() && url.startsWith("https://"),
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("save_custom_mcp_button")
            ) {
                Text("Connect & Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
