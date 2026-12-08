package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.screens.AgentAutomationScreen
import com.example.ui.screens.BrowserMcpScreen
import com.example.ui.screens.LinuxTerminalScreen
import com.example.ui.screens.McpAiHubScreen
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.WorkbenchViewModel

enum class WorkbenchTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    AGENT("agent", R.string.nav_agent, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_tab_agent"),
    BROWSER("browser", R.string.nav_browser, Icons.Filled.Language, Icons.Outlined.Language, "nav_tab_browser"),
    TERMINAL("terminal", R.string.nav_terminal, Icons.Filled.Terminal, Icons.Outlined.Terminal, "nav_tab_terminal"),
    HUB("hub", R.string.nav_hub, Icons.Filled.Hub, Icons.Outlined.Hub, "nav_tab_hub")
}

@Composable
fun TermMcpApp(viewModel: WorkbenchViewModel) {
    var activeTab by rememberSaveable { mutableStateOf(WorkbenchTab.AGENT) }
    val snackbarHostState = remember { SnackbarHostState() }

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val customMcps by viewModel.customMcps.collectAsStateWithLifecycle()
    val workflows by viewModel.workflows.collectAsStateWithLifecycle()
    val recentLogs by viewModel.recentLogs.collectAsStateWithLifecycle()
    val browserState by viewModel.browserState.collectAsStateWithLifecycle()
    val linuxState by viewModel.linuxDownloadState.collectAsStateWithLifecycle()
    val showLinuxInstaller by viewModel.showLinuxInstaller.collectAsStateWithLifecycle()
    val terminalLines by viewModel.terminalLines.collectAsStateWithLifecycle()
    val terminalPrompt by viewModel.terminalPrompt.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val isAgentBusy by viewModel.isAgentBusy.collectAsStateWithLifecycle()
    val autonomousStepLabel by viewModel.autonomousStepLabel.collectAsStateWithLifecycle()
    val testingMcpId by viewModel.testingMcpId.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val userKeyProviders by viewModel.userKeyProviders.collectAsStateWithLifecycle()

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    BackHandler(enabled = activeTab != WorkbenchTab.AGENT) {
        if (activeTab == WorkbenchTab.BROWSER && browserState.canGoBack) {
            viewModel.browserController.goBack()
        } else {
            activeTab = WorkbenchTab.AGENT
        }
    }

    LiquidGlassBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 720.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        LiquidGlassFloatingDock(
                            activeTab = activeTab,
                            onSelectTab = { activeTab = it }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            modifier = Modifier.statusBarsPadding()
                        ) {
                            WorkbenchTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(180)) +
                                    slideInHorizontally(animationSpec = tween(180)) { it / 8 }) togetherWith
                                    (fadeOut(animationSpec = tween(140)) +
                                        slideOutHorizontally(animationSpec = tween(140)) { -it / 8 })
                            },
                            label = "workbench_tab_content"
                        ) { tab ->
                        when (tab) {
                            WorkbenchTab.AGENT -> AgentAutomationScreen(
                                preferences = preferences,
                                browserState = browserState,
                                linuxState = linuxState,
                                workflows = workflows,
                                chatMessages = chatMessages,
                                isBusy = isAgentBusy,
                                autonomousStepLabel = autonomousStepLabel,
                                onStopAutonomous = { viewModel.stopAutonomousRun() },
                                onSendCommand = { viewModel.sendAgentCommand(it) },
                                onRunWorkflow = { viewModel.runWorkflow(it) },
                                onCreateWorkflow = { title, platform, prompt ->
                                    viewModel.createWorkflow(title, platform, prompt)
                                },
                                onDeleteWorkflow = { viewModel.deleteWorkflow(it) },
                                onClearChat = { viewModel.clearChat() },
                                onOpenPlatformInBrowser = { platform ->
                                    viewModel.openSocialPlatform(platform)
                                    activeTab = WorkbenchTab.BROWSER
                                },
                                onOpenHub = { activeTab = WorkbenchTab.HUB },
                                onOpenTerminal = { activeTab = WorkbenchTab.TERMINAL }
                            )

                            WorkbenchTab.BROWSER -> BrowserMcpScreen(
                                browserController = viewModel.browserController,
                                browserState = browserState,
                                onOpenPlatform = { viewModel.openSocialPlatform(it) },
                                onNavigate = { viewModel.navigateBrowser(it) },
                                onToggleDesktopUa = { viewModel.toggleDesktopUserAgent() },
                                onInspectSession = { viewModel.inspectBrowserSession() },
                                onInspectDom = { viewModel.inspectBrowserDom() },
                                onAutomateCurrentPage = { prompt ->
                                    activeTab = WorkbenchTab.AGENT
                                    viewModel.sendAgentCommand(prompt)
                                }
                            )

                            WorkbenchTab.TERMINAL -> {
                                // StatFs is disk IO; keep it off the composition/main path.
                                val storageMb by produceState(initialValue = 0L, linuxState.status) {
                                    value = withContext(Dispatchers.IO) {
                                        viewModel.linuxEnvManager.getAvailableStorageMb()
                                    }
                                }
                                LinuxTerminalScreen(
                                showInstaller = showLinuxInstaller,
                                downloadState = linuxState,
                                availableStorageMb = storageMb,
                                terminalLines = terminalLines,
                                promptPrefix = terminalPrompt,
                                onSelectDistro = { viewModel.selectLinuxDistro(it) },
                                onStartDownload = { viewModel.startLinuxDownload() },
                                onCancelDownload = { viewModel.cancelLinuxDownload() },
                                onContinueToTerminal = { viewModel.continueToLinuxTerminal() },
                                onOpenInstallerManager = { viewModel.openLinuxEnvironmentManager() },
                                onResetEnvironment = { viewModel.resetLinuxEnvironment() },
                                onExecuteCommand = { viewModel.executeTerminalCommand(it) },
                                onClearTerminal = { viewModel.clearTerminal() }
                                )
                            }

                            WorkbenchTab.HUB -> McpAiHubScreen(
                                preferences = preferences,
                                customMcps = customMcps,
                                recentLogs = recentLogs,
                                testingMcpId = testingMcpId,
                                userKeyProviders = userKeyProviders,
                                getMaskedKeyPreview = { viewModel.getMaskedKeyPreview(it) },
                                onSaveProviderApiKey = { p, key -> viewModel.saveProviderApiKey(p, key) },
                                onClearProviderApiKey = { p -> viewModel.clearProviderApiKey(p) },
                                onSelectProvider = { viewModel.selectAiProvider(it) },
                                onSelectModel = { p, m -> viewModel.selectModelForProvider(p, m) },
                                onToggleBrowserMcp = { viewModel.setBrowserMcpEnabled(it) },
                                onToggleTerminalMcp = { viewModel.setTerminalMcpEnabled(it) },
                                onAddCustomMcp = { name, url, transport, desc ->
                                    viewModel.addCustomMcp(name, url, transport, desc)
                                },
                                onToggleCustomMcp = { mcp, enabled -> viewModel.toggleCustomMcp(mcp, enabled) },
                                onTestCustomMcp = { viewModel.testCustomMcp(it) },
                                onDeleteCustomMcp = { viewModel.deleteCustomMcp(it) },
                                onClearLogs = { viewModel.clearLogs() }
                            )
                        }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassFloatingDock(
    activeTab: WorkbenchTab,
    onSelectTab: (WorkbenchTab) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            cornerRadius = 32.dp,
            accentTint = AuroraCyan,
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                WorkbenchTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val tint by animateColorAsState(
                        targetValue = if (selected) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "tab_tint"
                    )

                    if (selected) {
                        LiquidGlassPill(
                            accent = EmeraldPrimary,
                            selected = true,
                            onClick = { onSelectTab(tab) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag(tab.testTag)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = tab.selectedIcon,
                                    contentDescription = stringResource(tab.labelRes),
                                    tint = tint,
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tint
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag(tab.testTag)
                                .clickable { onSelectTab(tab) }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = tab.unselectedIcon,
                                contentDescription = stringResource(tab.labelRes),
                                tint = tint,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(tab.labelRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = tint
                            )
                        }
                    }
                }
            }
        }
    }
}
