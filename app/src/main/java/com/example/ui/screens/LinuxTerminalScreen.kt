package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.LinuxDistroCatalog
import com.example.model.LinuxDistroProfile
import com.example.model.LinuxDownloadState
import com.example.model.LinuxEnvStatus
import com.example.model.TerminalLine
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.AuroraEmerald
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
fun LinuxTerminalScreen(
    showInstaller: Boolean,
    downloadState: LinuxDownloadState,
    availableStorageMb: Long,
    terminalLines: List<TerminalLine>,
    promptPrefix: String,
    onSelectDistro: (String) -> Unit,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onContinueToTerminal: () -> Unit,
    onOpenInstallerManager: () -> Unit,
    onResetEnvironment: () -> Unit,
    onExecuteCommand: (String) -> Unit,
    onClearTerminal: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (showInstaller) {
        LinuxEnvironmentInstallerView(
            downloadState = downloadState,
            availableStorageMb = availableStorageMb,
            onSelectDistro = onSelectDistro,
            onStartDownload = onStartDownload,
            onCancelDownload = onCancelDownload,
            onContinueToTerminal = onContinueToTerminal,
            onResetEnvironment = onResetEnvironment,
            modifier = modifier
        )
    } else {
        InteractiveTerminalView(
            distroId = downloadState.selectedDistroId,
            terminalLines = terminalLines,
            promptPrefix = promptPrefix,
            onExecuteCommand = onExecuteCommand,
            onClearTerminal = onClearTerminal,
            onOpenInstallerManager = onOpenInstallerManager,
            modifier = modifier
        )
    }
}

@Composable
private fun LinuxEnvironmentInstallerView(
    downloadState: LinuxDownloadState,
    availableStorageMb: Long,
    onSelectDistro: (String) -> Unit,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onContinueToTerminal: () -> Unit,
    onResetEnvironment: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDownloading = downloadState.status == LinuxEnvStatus.DOWNLOADING ||
        downloadState.status == LinuxEnvStatus.EXTRACTING
    val isReady = downloadState.status == LinuxEnvStatus.READY

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "linux_header") {
            LiquidGlassSurface(
                cornerRadius = 28.dp,
                accentTint = if (isReady) AuroraEmerald else AuroraCyan,
                elevated = true
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidGlassPill(
                            accent = EmeraldPrimary,
                            selected = true,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Terminal,
                                    contentDescription = null,
                                    tint = EmeraldPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.linux_setup_title),
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Text(
                                text = stringResource(R.string.linux_setup_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricBadge(
                            icon = Icons.Default.Storage,
                            label = "Free Storage",
                            value = "$availableStorageMb MB",
                            tint = CyanSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricBadge(
                            icon = Icons.Default.Memory,
                            label = "Status",
                            value = when (downloadState.status) {
                                LinuxEnvStatus.READY -> "Installed"
                                LinuxEnvStatus.DOWNLOADING -> "Downloading"
                                LinuxEnvStatus.EXTRACTING -> "Mounting"
                                LinuxEnvStatus.ERROR -> "Retry Needed"
                                LinuxEnvStatus.NOT_INSTALLED -> "Not Installed"
                            },
                            tint = if (isReady) EmeraldPrimary else AmberAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item(key = "distro_section_title") {
            Text(
                text = "Select On-Device Linux RootFS Profile",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(LinuxDistroCatalog.profiles, key = { it.id }) { profile ->
            DistroProfileCard(
                profile = profile,
                selected = downloadState.selectedDistroId == profile.id,
                enabled = !isDownloading,
                onClick = { onSelectDistro(profile.id) }
            )
        }

        item(key = "download_control_card") {
            LiquidGlassSurface(
                cornerRadius = 24.dp,
                accentTint = EmeraldPrimary,
                elevated = true
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = downloadState.stageMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (downloadState.status == LinuxEnvStatus.ERROR) ErrorCoral else MaterialTheme.colorScheme.onSurface
                    )

                    if (!downloadState.errorMessage.isNullOrBlank()) {
                        Text(
                            text = downloadState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = ErrorCoral
                        )
                    }

                    if (isDownloading || isReady) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            LinearProgressIndicator(
                                progress = { downloadState.progressFraction.coerceIn(0f, 1f) },
                                color = EmeraldPrimary,
                                trackColor = Color.White.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${(downloadState.progressFraction * 100).toInt()}% · ${
                                        String.format(Locale.US, "%.1f / %.0f MB", downloadState.downloadedMb, downloadState.totalMb)
                                    }",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CyanSecondary
                                )
                                if (downloadState.speedMbps > 0f) {
                                    Text(
                                        text = "${String.format(Locale.US, "%.2f", downloadState.speedMbps)} MB/s",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldPrimary
                                    )
                                }
                            }
                        }
                    }

                    if (isDownloading) {
                        OutlinedButton(
                            onClick = onCancelDownload,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("linux_cancel_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.linux_cancel_cta))
                        }
                    } else if (isReady) {
                        Button(
                            onClick = onContinueToTerminal,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("linux_continue_button")
                        ) {
                            Text(
                                text = stringResource(R.string.linux_continue_cta),
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(Modifier.width(8.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onStartDownload,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("linux_redownload_button")
                            ) {
                                Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Re-download")
                            }
                            OutlinedButton(
                                onClick = onResetEnvironment,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("linux_reset_button")
                            ) {
                                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Reset")
                            }
                        }
                    } else {
                        Button(
                            onClick = onStartDownload,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("linux_download_button")
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.linux_download_cta),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    LiquidGlassSurface(
        cornerRadius = 16.dp,
        accentTint = tint,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.labelLarge, color = tint)
            }
        }
    }
}

@Composable
private fun DistroProfileCard(
    profile: LinuxDistroProfile,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    LiquidGlassSurface(
        cornerRadius = 22.dp,
        accentTint = if (selected) EmeraldPrimary else AuroraCyan,
        elevated = selected,
        onClick = if (enabled) onClick else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("distro_card_${profile.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Selected profile",
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                LiquidGlassPill(accent = EmeraldPrimary, selected = true) {
                    Text(
                        text = "${profile.nominalSizeMb} MB",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldPrimary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = profile.version,
                style = MaterialTheme.typography.labelSmall,
                color = CyanSecondary
            )
            Text(
                text = profile.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun InteractiveTerminalView(
    distroId: String,
    terminalLines: List<TerminalLine>,
    promptPrefix: String,
    onExecuteCommand: (String) -> Unit,
    onClearTerminal: () -> Unit,
    onOpenInstallerManager: () -> Unit,
    modifier: Modifier = Modifier
) {
    var cmdInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(terminalLines.size) {
        if (terminalLines.isNotEmpty()) {
            listState.animateScrollToItem(terminalLines.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Liquid Glass Terminal Header
        LiquidGlassSurface(
            cornerRadius = 24.dp,
            accentTint = EmeraldPrimary,
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(EmeraldPrimary)
                        )
                        Column {
                            Text(
                                text = "TermMCP Linux Shell",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = LinuxDistroCatalog.byId(distroId).name,
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary
                            )
                        }
                    }
                    Row {
                        IconButton(
                            onClick = onOpenInstallerManager,
                            modifier = Modifier.testTag("terminal_env_manager_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.linux_reinstall_cta),
                                tint = CyanSecondary
                            )
                        }
                        IconButton(
                            onClick = onClearTerminal,
                            modifier = Modifier.testTag("terminal_clear_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = stringResource(R.string.terminal_clear_cd),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                val quickCmds = listOf(
                    "neofetch",
                    "ls -la",
                    "mcp list",
                    "mcp tools",
                    "mcp call browser_get_session_status",
                    "df -h",
                    "cat /etc/os-release"
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickCmds.forEachIndexed { idx, cmd ->
                        LiquidGlassPill(
                            accent = CyanSecondary,
                            selected = false,
                            onClick = { onExecuteCommand(cmd) },
                            modifier = Modifier.testTag("terminal_quick_cmd_$idx")
                        ) {
                            Text(
                                text = cmd,
                                style = MaterialTheme.typography.labelMedium,
                                color = CyanSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Frosted Deep Glass Terminal Console
        LiquidGlassSurface(
            cornerRadius = 22.dp,
            accentTint = AuroraCyan,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xC803060E))
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(terminalLines, key = { it.id }) { line ->
                        val color = when {
                            line.isError -> ErrorCoral
                            line.isCommand -> EmeraldPrimary
                            line.isAccent -> CyanSecondary
                            else -> Color(0xFFE2E8F0)
                        }
                        Text(
                            text = line.text,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            fontWeight = if (line.isCommand) FontWeight.SemiBold else FontWeight.Normal,
                            color = color
                        )
                    }
                }
            }
        }

        // Liquid Glass Command Input
        LiquidGlassSurface(
            cornerRadius = 24.dp,
            accentTint = EmeraldPrimary,
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = promptPrefix,
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldPrimary
                )
                OutlinedTextField(
                    value = cmdInput,
                    onValueChange = { cmdInput = it },
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.terminal_input_hint),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily)
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = EmeraldPrimary.copy(alpha = 0.7f),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                        focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.32f)
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (cmdInput.isNotBlank()) {
                                onExecuteCommand(cmdInput)
                                cmdInput = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("terminal_command_input")
                )
                Surface(
                    shape = CircleShape,
                    color = if (cmdInput.isNotBlank()) EmeraldPrimary else Color.White.copy(alpha = 0.14f),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("terminal_run_button")
                        .clickable(enabled = cmdInput.isNotBlank()) {
                            onExecuteCommand(cmdInput)
                            cmdInput = ""
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.terminal_run_cd),
                            tint = if (cmdInput.isNotBlank()) Color(0xFF022117) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}
