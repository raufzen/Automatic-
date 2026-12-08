package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.engine.BrowserMcpController
import com.example.model.BrowserSessionState
import com.example.model.SocialPlatform
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.AuroraCyan
import com.example.ui.theme.CyanSecondary
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.InstagramPink
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.VioletTertiary
import com.example.ui.theme.WhatsAppGreen

@Composable
fun BrowserMcpScreen(
    browserController: BrowserMcpController,
    browserState: BrowserSessionState,
    onOpenPlatform: (SocialPlatform) -> Unit,
    onNavigate: (String) -> Unit,
    onToggleDesktopUa: () -> Unit,
    onInspectSession: () -> Unit,
    onInspectDom: () -> Unit,
    onAutomateCurrentPage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var urlInput by remember { mutableStateOf(browserState.currentUrl) }
    var showInspector by remember { mutableStateOf(false) }

    LaunchedEffect(browserState.currentUrl) {
        urlInput = browserState.currentUrl
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Floating Liquid Glass Browser Deck
        LiquidGlassSurface(
            cornerRadius = 24.dp,
            accentTint = AuroraCyan,
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlatformSwitchChip(
                        platform = SocialPlatform.WHATSAPP,
                        accent = WhatsAppGreen,
                        isCurrent = browserState.currentUrl.contains("whatsapp", true),
                        hasCookies = browserState.whatsappCookiesPresent,
                        testTag = "browser_tab_whatsapp",
                        onClick = { onOpenPlatform(SocialPlatform.WHATSAPP) }
                    )
                    PlatformSwitchChip(
                        platform = SocialPlatform.TELEGRAM,
                        accent = TelegramBlue,
                        isCurrent = browserState.currentUrl.contains("telegram", true),
                        hasCookies = browserState.telegramCookiesPresent,
                        testTag = "browser_tab_telegram",
                        onClick = { onOpenPlatform(SocialPlatform.TELEGRAM) }
                    )
                    PlatformSwitchChip(
                        platform = SocialPlatform.INSTAGRAM,
                        accent = InstagramPink,
                        isCurrent = browserState.currentUrl.contains("instagram", true),
                        hasCookies = browserState.instagramCookiesPresent,
                        testTag = "browser_tab_instagram",
                        onClick = { onOpenPlatform(SocialPlatform.INSTAGRAM) }
                    )

                    LiquidGlassPill(
                        accent = CyanSecondary,
                        selected = browserState.desktopMode,
                        onClick = onToggleDesktopUa,
                        modifier = Modifier.testTag("browser_ua_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (browserState.desktopMode) Icons.Default.Computer else Icons.Default.PhoneAndroid,
                                contentDescription = "Toggle Desktop or Mobile User-Agent",
                                tint = if (browserState.desktopMode) CyanSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (browserState.desktopMode) {
                                    stringResource(R.string.browser_desktop_mode)
                                } else {
                                    stringResource(R.string.browser_mobile_mode)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (browserState.desktopMode) CyanSecondary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = { browserController.goBack() },
                        enabled = browserState.canGoBack,
                        modifier = Modifier.testTag("browser_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.browser_back_cd),
                            tint = if (browserState.canGoBack) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = { browserController.goForward() },
                        enabled = browserState.canGoForward,
                        modifier = Modifier.testTag("browser_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.browser_forward_cd),
                            tint = if (browserState.canGoForward) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                        )
                    }
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        placeholder = { Text(stringResource(R.string.browser_url_hint)) },
                        shape = RoundedCornerShape(18.dp),
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = EmeraldPrimary.copy(alpha = 0.7f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.16f),
                            focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.32f)
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(
                            onGo = { onNavigate(urlInput) }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("browser_url_input")
                    )
                    IconButton(
                        onClick = { browserController.reload() },
                        modifier = Modifier.testTag("browser_reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.browser_reload_cd),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (browserState.isLoading) {
            LinearProgressIndicator(
                progress = { (browserState.loadProgress / 100f).coerceIn(0.05f, 1f) },
                color = EmeraldPrimary,
                trackColor = Color.White.copy(alpha = 0.10f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
        }

        // Error state: main-frame load failures stay visible until retry/navigation.
        if (!browserState.loadError.isNullOrBlank()) {
            LiquidGlassSurface(
                cornerRadius = 18.dp,
                accentTint = ErrorCoral,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = browserState.loadError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassPill(
                        accent = ErrorCoral,
                        selected = true,
                        onClick = { browserController.reload() },
                        modifier = Modifier.testTag("browser_reload_error_button")
                    ) {
                        Text(
                            text = stringResource(R.string.browser_reload_cd),
                            style = MaterialTheme.typography.labelSmall,
                            color = ErrorCoral,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Persistent Official Chromium WebView framed in rounded Liquid Glass bezel
        LiquidGlassSurface(
            cornerRadius = 22.dp,
            accentTint = EmeraldPrimary,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AndroidView(
                factory = { ctx -> browserController.getOrCreateWebView(ctx) },
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(22.dp))
                    .testTag("browser_webview")
            )
        }

        // Liquid Glass MCP Inspector Bar
        LiquidGlassSurface(
            cornerRadius = 22.dp,
            accentTint = VioletTertiary,
            elevated = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    McpMiniAction(
                        label = stringResource(R.string.browser_mcp_status),
                        icon = Icons.Default.VerifiedUser,
                        accent = EmeraldPrimary,
                        testTag = "browser_mcp_session_btn",
                        onClick = {
                            onInspectSession()
                            showInspector = true
                        }
                    )
                    McpMiniAction(
                        label = stringResource(R.string.browser_mcp_inspect),
                        icon = Icons.Default.Code,
                        accent = CyanSecondary,
                        testTag = "browser_mcp_dom_btn",
                        onClick = {
                            onInspectDom()
                            showInspector = true
                        }
                    )
                    McpMiniAction(
                        label = "Auto-Pilot",
                        icon = Icons.Default.AutoAwesome,
                        accent = VioletTertiary,
                        testTag = "browser_mcp_automate_btn",
                        onClick = {
                            onAutomateCurrentPage(
                                "Inspect the currently open page (${browserState.currentUrl}) using browser MCP, check login session, list interactive elements, and summarize available automation actions."
                            )
                        }
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { showInspector = !showInspector },
                        modifier = Modifier.testTag("browser_inspector_toggle")
                    ) {
                        Icon(
                            imageVector = if (showInspector) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                            contentDescription = "Toggle Browser MCP output",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                AnimatedVisibility(visible = showInspector) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xB8040712))
                    ) {
                        Text(
                            text = browserState.lastMcpInspection.ifBlank {
                                "Tap 'Session' or 'MCP DOM' to inspect active cookies and interactive elements on ${browserState.currentUrl}."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = EmeraldPrimary,
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformSwitchChip(
    platform: SocialPlatform,
    accent: Color,
    isCurrent: Boolean,
    hasCookies: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    LiquidGlassPill(
        accent = accent,
        selected = isCurrent,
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
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (hasCookies) accent else Color.White.copy(alpha = 0.35f))
            )
            Text(
                text = platform.title,
                style = MaterialTheme.typography.labelLarge,
                color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun McpMiniAction(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    LiquidGlassPill(
        accent = accent,
        selected = true,
        onClick = onClick,
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
        }
    }
}
