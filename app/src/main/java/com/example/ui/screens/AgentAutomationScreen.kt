package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppPreferences
import com.example.data.AutomationWorkflowEntity
import com.example.model.AgentChatMessage
import com.example.model.BrowserSessionState
import com.example.model.LinuxDownloadState
import com.example.model.LinuxEnvStatus
import com.example.model.SocialPlatform
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.AuroraViolet
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.InstagramPink
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.VioletTertiary
import com.example.ui.theme.WhatsAppGreen

@Composable
fun AgentAutomationScreen(
    preferences: AppPreferences,
    browserState: BrowserSessionState,
    linuxState: LinuxDownloadState,
    workflows: List<AutomationWorkflowEntity>,
    chatMessages: List<AgentChatMessage>,
    isBusy: Boolean,
    autonomousStepLabel: String?,
    onStopAutonomous: () -> Unit,
    onSendCommand: (String) -> Unit,
    onRunWorkflow: (AutomationWorkflowEntity) -> Unit,
    onCreateWorkflow: (title: String, platform: String, prompt: String) -> Unit,
    onDeleteWorkflow: (Long) -> Unit,
    onClearChat: () -> Unit,
    onOpenPlatformInBrowser: (SocialPlatform) -> Unit,
    onOpenHub: () -> Unit,
    onOpenTerminal: () -> Unit,
    modifier: Modifier = Modifier
) {
    var commandInput by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(chatMessages.size) {
        if (chatMessages.isNotEmpty()) {
            // LazyColumn items: hero (0), workflows (1), then one item per chat
            // message, so the last message index is size + 1.
            listState.animateScrollToItem(chatMessages.size + 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "hero_header") {
                AgentHeroCard(
                    preferences = preferences,
                    browserState = browserState,
                    linuxReady = linuxState.status == LinuxEnvStatus.READY,
                    onOpenPlatform = onOpenPlatformInBrowser,
                    onOpenHub = onOpenHub,
                    onOpenTerminal = onOpenTerminal
                )
            }

            item(key = "workflows_section") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.agent_saved_workflows),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (chatMessages.isNotEmpty()) {
                                IconButton(
                                    onClick = onClearChat,
                                    modifier = Modifier.testTag("clear_chat_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteSweep,
                                        contentDescription = "Clear conversation",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            LiquidGlassPill(
                                accent = EmeraldPrimary,
                                selected = true,
                                onClick = { showCreateDialog = true },
                                modifier = Modifier.testTag("new_workflow_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.agent_create_workflow),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = EmeraldPrimary
                                    )
                                }
                            }
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(workflows, key = { it.id }) { workflow ->
                            WorkflowCard(
                                workflow = workflow,
                                isBusy = isBusy,
                                onRun = { onRunWorkflow(workflow) },
                                onDelete = { onDeleteWorkflow(workflow.id) }
                            )
                        }
                    }
                }
            }

            if (chatMessages.isEmpty()) {
                item(key = "empty_agent_guide") {
                    LiquidGlassSurface(
                        cornerRadius = 24.dp,
                        accentTint = AuroraCyan
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Autonomous Auto-Pilot Ready",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = stringResource(R.string.agent_empty_chat),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val quickPrompts = listOf(
                                "WhatsApp Web kholo, login check karo aur unread summary do",
                                "Telegram Web kholkar chats aur buttons inspect karo",
                                "Linux terminal me neofetch & df -h chalao aur report do"
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                quickPrompts.forEachIndexed { idx, prompt ->
                                    LiquidGlassPill(
                                        accent = CyanSecondary,
                                        selected = false,
                                        onClick = { if (!isBusy) onSendCommand(prompt) },
                                        modifier = Modifier.testTag("quick_prompt_$idx")
                                    ) {
                                        Text(
                                            text = prompt,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CyanSecondary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                items(chatMessages, key = { it.id }) { msg ->
                    AgentMessageBubble(message = msg)
                }
            }
        }

        // Autonomous Step Live Pill + Stop button
        AnimatedVisibility(visible = !autonomousStepLabel.isNullOrBlank()) {
            LiquidGlassSurface(
                cornerRadius = 20.dp,
                accentTint = AuroraViolet,
                elevated = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = CyanSecondary
                    )
                    Text(
                        text = autonomousStepLabel.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = CyanSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassPill(
                        accent = ErrorCoral,
                        selected = true,
                        onClick = onStopAutonomous,
                        modifier = Modifier.testTag("stop_autonomous_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Stop,
                                contentDescription = "Stop autonomous run",
                                tint = ErrorCoral,
                                modifier = Modifier.size(14.dp)
                            )
                            Text("Stop", style = MaterialTheme.typography.labelSmall, color = ErrorCoral)
                        }
                    }
                }
            }
        }

        // Floating Liquid Glass Command Composer
        LiquidGlassSurface(
            cornerRadius = 26.dp,
            accentTint = AuroraEmerald,
            elevated = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.agent_input_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary.copy(alpha = 0.7f),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                        focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.32f)
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (commandInput.isNotBlank() && !isBusy) {
                                onSendCommand(commandInput)
                                commandInput = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("agent_command_input")
                )

                Surface(
                    shape = CircleShape,
                    color = if (commandInput.isNotBlank() && !isBusy) EmeraldPrimary else Color.White.copy(alpha = 0.14f),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("agent_send_button")
                        .clickable(enabled = commandInput.isNotBlank() && !isBusy) {
                            onSendCommand(commandInput)
                            commandInput = ""
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = EmeraldPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = stringResource(R.string.agent_send_cd),
                                tint = if (commandInput.isNotBlank()) Color(0xFF022117) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateWorkflowDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { title, platform, prompt ->
                onCreateWorkflow(title, platform, prompt)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun AgentHeroCard(
    preferences: AppPreferences,
    browserState: BrowserSessionState,
    linuxReady: Boolean,
    onOpenPlatform: (SocialPlatform) -> Unit,
    onOpenHub: () -> Unit,
    onOpenTerminal: () -> Unit
) {
    val activeProvider = preferences.activeProvider
    val activeModel = preferences.selectedModels[activeProvider] ?: activeProvider.defaultModel

    LiquidGlassSurface(
        cornerRadius = 28.dp,
        accentTint = AuroraCyan,
        elevated = true,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_automation_hero_1796729447838),
                contentDescription = "TermMCP Liquid Glass automation banner",
                contentScale = ContentScale.Crop,
                alpha = 0.36f,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0x33040712),
                                Color(0x99060C1D)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.agent_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            LiquidGlassPill(accent = EmeraldPrimary, selected = true) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text("AUTO", style = MaterialTheme.typography.labelSmall, color = EmeraldPrimary)
                                }
                            }
                        }
                        Text(
                            text = stringResource(R.string.agent_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LiquidGlassPill(
                        accent = CyanSecondary,
                        selected = false,
                        onClick = onOpenHub,
                        modifier = Modifier.testTag("hero_provider_badge")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(
                                text = activeProvider.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldPrimary
                            )
                            Text(
                                text = activeModel,
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanSecondary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SocialStatusPill(
                        label = "WhatsApp",
                        accent = WhatsAppGreen,
                        active = browserState.whatsappCookiesPresent,
                        testTag = "hero_whatsapp_pill",
                        onClick = { onOpenPlatform(SocialPlatform.WHATSAPP) }
                    )
                    SocialStatusPill(
                        label = "Telegram",
                        accent = TelegramBlue,
                        active = browserState.telegramCookiesPresent,
                        testTag = "hero_telegram_pill",
                        onClick = { onOpenPlatform(SocialPlatform.TELEGRAM) }
                    )
                    SocialStatusPill(
                        label = "Instagram",
                        accent = InstagramPink,
                        active = browserState.instagramCookiesPresent,
                        testTag = "hero_instagram_pill",
                        onClick = { onOpenPlatform(SocialPlatform.INSTAGRAM) }
                    )
                    LiquidGlassPill(
                        accent = if (linuxReady) EmeraldPrimary else AmberAccent,
                        selected = linuxReady,
                        onClick = onOpenTerminal,
                        modifier = Modifier.testTag("hero_linux_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Terminal,
                                contentDescription = null,
                                tint = if (linuxReady) EmeraldPrimary else AmberAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (linuxReady) "Linux Ready" else "Download Linux",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (linuxReady) EmeraldPrimary else AmberAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SocialStatusPill(
    label: String,
    accent: Color,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    LiquidGlassPill(
        accent = accent,
        selected = active,
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (active) accent else Color.White.copy(alpha = 0.35f))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun WorkflowCard(
    workflow: AutomationWorkflowEntity,
    isBusy: Boolean,
    onRun: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = when (workflow.platform) {
        "WhatsApp" -> WhatsAppGreen
        "Telegram" -> TelegramBlue
        "Instagram" -> InstagramPink
        "Terminal" -> AmberAccent
        else -> CyanSecondary
    }
    LiquidGlassSurface(
        cornerRadius = 22.dp,
        accentTint = accent,
        modifier = Modifier.width(248.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassPill(accent = accent, selected = true) {
                    Text(
                        text = workflow.platform,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("delete_workflow_${workflow.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete workflow",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = workflow.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = workflow.promptCommand,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = workflow.lastRunStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (workflow.lastRunStatus == "Failed") ErrorCoral else EmeraldPrimary
                )
                Button(
                    onClick = onRun,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("run_workflow_${workflow.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Run Auto", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun AgentMessageBubble(message: AgentChatMessage) {
    when (message.role) {
        "user" -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                LiquidGlassSurface(
                    cornerRadius = 22.dp,
                    accentTint = EmeraldPrimary,
                    elevated = true,
                    modifier = Modifier.widthIn(max = 310.dp)
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
        "tool" -> {
            LiquidGlassSurface(
                cornerRadius = 18.dp,
                accentTint = VioletTertiary,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Build,
                            contentDescription = null,
                            tint = VioletTertiary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "MCP AUTO · ${message.toolName ?: "tool"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = VioletTertiary
                        )
                        if (message.isStreaming) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.8.dp,
                                color = VioletTertiary
                            )
                        }
                    }
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 10,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        else -> {
            LiquidGlassSurface(
                cornerRadius = 22.dp,
                accentTint = if (message.isError) ErrorCoral else CyanSecondary,
                elevated = !message.isError,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = message.providerLabel.ifBlank { "TermMCP Agent" },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (message.isError) ErrorCoral else CyanSecondary
                        )
                        if (message.isStreaming) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.8.dp,
                                color = EmeraldPrimary
                            )
                        }
                    }
                    Text(
                        text = message.content.ifBlank { "Thinking…" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun CreateWorkflowDialog(
    onDismiss: () -> Unit,
    onSave: (title: String, platform: String, prompt: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var platform by remember { mutableStateOf("WhatsApp") }
    var prompt by remember { mutableStateOf("") }
    val platforms = listOf("WhatsApp", "Telegram", "Instagram", "Terminal", "Multi-MCP")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text("Create Autonomous Workflow", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Workflow Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workflow_title_input")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    platforms.forEach { p ->
                        FilterChip(
                            selected = platform == p,
                            onClick = { platform = p },
                            label = { Text(p) }
                        )
                    }
                }
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text("Autonomous Command / Goal") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workflow_prompt_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, platform, prompt) },
                enabled = title.isNotBlank() && prompt.isNotBlank(),
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("save_workflow_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
