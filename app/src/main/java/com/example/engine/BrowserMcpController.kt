package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.model.BrowserSessionState
import com.example.model.McpToolDescriptor
import com.example.model.SocialPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import kotlin.coroutines.resume

class BrowserMcpController(private val appContext: Context) {

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"
        private const val MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"

        val builtInTools: List<McpToolDescriptor> = listOf(
            McpToolDescriptor(
                serverName = "browser-mcp",
                toolName = "browser_navigate",
                description = "Navigate the official in-app browser to WhatsApp Web, Telegram Web, Instagram, or any https URL.",
                inputHint = """{"url":"https://web.whatsapp.com/"}"""
            ),
            McpToolDescriptor(
                serverName = "browser-mcp",
                toolName = "browser_get_session_status",
                description = "Inspect active URL, title, and persistent login cookies for WhatsApp, Telegram, and Instagram.",
                inputHint = "{}"
            ),
            McpToolDescriptor(
                serverName = "browser-mcp",
                toolName = "browser_read_page_dom",
                description = "Extract visible page text and interactive buttons/inputs from the current logged-in browser tab.",
                inputHint = """{"maxChars":2400}"""
            ),
            McpToolDescriptor(
                serverName = "browser-mcp",
                toolName = "browser_click_element",
                description = "Click a button, chat row, or link by CSS selector, aria-label, or visible text.",
                inputHint = """{"query":"New chat"}"""
            ),
            McpToolDescriptor(
                serverName = "browser-mcp",
                toolName = "browser_type_text",
                description = "Focus an input or contenteditable message box, enter text, and optionally press Enter.",
                inputHint = """{"selector":"[contenteditable='true']","text":"Hello","pressEnter":false}"""
            ),
            McpToolDescriptor(
                serverName = "browser-mcp",
                toolName = "browser_scroll",
                description = "Scroll the active page up, down, top, or bottom.",
                inputHint = """{"direction":"down"}"""
            ),
            McpToolDescriptor(
                serverName = "browser-mcp",
                toolName = "browser_set_user_agent",
                description = "Switch between Desktop UA (for WhatsApp Web / Telegram Web) and Mobile UA (for Instagram).",
                inputHint = """{"desktop":true}"""
            ),
            McpToolDescriptor(
                serverName = "browser-mcp",
                toolName = "browser_list_clickable",
                description = "List clickable chats, buttons, links, and inputs with exact labels/selectors on the active page.",
                inputHint = "{}"
            ),
            McpToolDescriptor(
                serverName = "browser-mcp",
                toolName = "browser_wait",
                description = "Wait 1 to 6 seconds for dynamic web apps (WhatsApp/Telegram/Instagram) to finish rendering.",
                inputHint = """{"seconds":2}"""
            )
        )
    }

    private val _sessionState = MutableStateFlow(BrowserSessionState())
    val sessionState: StateFlow<BrowserSessionState> = _sessionState.asStateFlow()

    @Volatile
    private var webView: WebView? = null

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(context: Context): WebView {
        val existing = webView
        if (existing != null) {
            (existing.parent as? ViewGroup)?.removeView(existing)
            return existing
        }

        val wv = WebView(context.applicationContext).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                setSupportZoom(true)
                mediaPlaybackRequiresUserGesture = false
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                allowFileAccess = false
                allowContentAccess = false
                userAgentString = if (_sessionState.value.desktopMode) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
            }

            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    _sessionState.update {
                        it.copy(
                            loadProgress = newProgress,
                            isLoading = newProgress in 1..99
                        )
                    }
                }

                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if (!title.isNullOrBlank()) {
                        _sessionState.update { it.copy(pageTitle = title) }
                    }
                }
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return false
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    // Keep navigation strictly within http/https inside the official browser sandbox.
                    return scheme != "https" && scheme != "http"
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    _sessionState.update {
                        it.copy(
                            currentUrl = url ?: it.currentUrl,
                            isLoading = true,
                            loadError = null,
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false
                        )
                    }
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        _sessionState.update {
                            it.copy(
                                isLoading = false,
                                loadProgress = 0,
                                loadError = error?.description?.toString()
                                    ?: "Page failed to load. Check your connection and try Reload."
                            )
                        }
                    }
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    CookieManager.getInstance().flush()
                    refreshCookieIndicators()
                    _sessionState.update {
                        it.copy(
                            currentUrl = url ?: it.currentUrl,
                            pageTitle = view?.title?.takeIf { t -> t.isNotBlank() } ?: it.pageTitle,
                            isLoading = false,
                            loadProgress = 100,
                            canGoBack = view?.canGoBack() ?: false,
                            canGoForward = view?.canGoForward() ?: false
                        )
                    }
                }
            }

            loadUrl(_sessionState.value.currentUrl)
        }

        webView = wv
        refreshCookieIndicators()
        return wv
    }

    fun validateAndNormalizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val alias = when (trimmed.lowercase()) {
            "whatsapp", "wa", "web.whatsapp.com" -> SocialPlatform.WHATSAPP.url
            "telegram", "tg", "web.telegram.org" -> SocialPlatform.TELEGRAM.url
            "instagram", "ig", "instagram.com" -> SocialPlatform.INSTAGRAM.url
            else -> trimmed
        }
        val withScheme = if (!alias.contains("://")) "https://$alias" else alias
        val uri = Uri.parse(withScheme)
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "https" && scheme != "http") return null
        if (uri.host.isNullOrBlank()) return null
        return withScheme
    }

    suspend fun navigate(urlOrAlias: String): String = withContext(Dispatchers.Main) {
        val normalized = validateAndNormalizeUrl(urlOrAlias)
            ?: return@withContext "Blocked invalid or non-HTTP(S) URL: $urlOrAlias"
        val wv = getOrCreateWebView(appContext)
        // Automatically ensure Desktop UA for WhatsApp Web so official QR/phone link loads cleanly.
        if (normalized.contains("web.whatsapp.com", ignoreCase = true) && !_sessionState.value.desktopMode) {
            applyDesktopModeInternal(wv, true)
        }
        _sessionState.update { it.copy(currentUrl = normalized, isLoading = true) }
        wv.loadUrl(normalized)
        // Wait briefly for initial page load so autonomous next steps see rendered DOM.
        var waited = 0
        while (waited < 2400 && _sessionState.value.isLoading) {
            delay(300)
            waited += 300
        }
        refreshCookieIndicators()
        "Navigated Browser MCP to $normalized (Desktop UA=${_sessionState.value.desktopMode}, title='${_sessionState.value.pageTitle}')"
    }

    suspend fun openPlatform(platform: SocialPlatform): String = withContext(Dispatchers.Main) {
        val wv = getOrCreateWebView(appContext)
        if (_sessionState.value.desktopMode != platform.preferDesktopUa) {
            applyDesktopModeInternal(wv, platform.preferDesktopUa)
        }
        _sessionState.update {
            it.copy(
                currentUrl = platform.url,
                pageTitle = platform.title,
                isLoading = true
            )
        }
        wv.loadUrl(platform.url)
        "Opened official ${platform.title} at ${platform.url}"
    }

    suspend fun setDesktopMode(enabled: Boolean): String = withContext(Dispatchers.Main) {
        val wv = getOrCreateWebView(appContext)
        applyDesktopModeInternal(wv, enabled)
        wv.reload()
        "Browser User-Agent switched to ${if (enabled) "Desktop Chrome" else "Mobile Chrome"} and reloaded."
    }

    private fun applyDesktopModeInternal(wv: WebView, enabled: Boolean) {
        wv.settings.userAgentString = if (enabled) DESKTOP_USER_AGENT else MOBILE_USER_AGENT
        wv.settings.useWideViewPort = true
        wv.settings.loadWithOverviewMode = true
        _sessionState.update { it.copy(desktopMode = enabled) }
    }

    fun goBack() {
        webView?.post {
            if (webView?.canGoBack() == true) webView?.goBack()
        }
    }

    fun goForward() {
        webView?.post {
            if (webView?.canGoForward() == true) webView?.goForward()
        }
    }

    fun reload() {
        webView?.post { webView?.reload() }
    }

    fun refreshCookieIndicators() {
        val cm = CookieManager.getInstance()
        val waCookies = cm.getCookie("https://web.whatsapp.com").orEmpty()
        val tgCookies = cm.getCookie("https://web.telegram.org").orEmpty()
        val igCookies = cm.getCookie("https://www.instagram.com").orEmpty()
        _sessionState.update {
            it.copy(
                whatsappCookiesPresent = waCookies.isNotBlank(),
                telegramCookiesPresent = tgCookies.isNotBlank(),
                instagramCookiesPresent = igCookies.contains("sessionid", ignoreCase = true) ||
                    igCookies.contains("ds_user_id", ignoreCase = true) ||
                    igCookies.length > 40
            )
        }
    }

    suspend fun getSessionStatus(): String = withContext(Dispatchers.Main) {
        refreshCookieIndicators()
        val s = _sessionState.value
        val authHint = evaluateJsSafe(
            """
            (function() {
              var txt = (document.body && document.body.innerText) ? document.body.innerText.slice(0, 800) : '';
              var hasQr = !!document.querySelector('canvas[aria-label*="Scan"], canvas[aria-label*="QR"], [data-ref]');
              var hasLoginInput = !!document.querySelector('input[name="username"], input[type="password"], input[type="tel"]');
              var hasChatList = !!document.querySelector('#pane-side, .chatlist, [aria-label*="Chat list"], [aria-label*="Direct"]');
              return JSON.stringify({
                title: document.title || '',
                href: window.location.href || '',
                hasQrPrompt: hasQr,
                hasLoginForm: hasLoginInput,
                hasAuthenticatedChatUi: hasChatList,
                textSample: txt.replace(/\s+/g, ' ').trim().slice(0, 220)
              });
            })();
            """.trimIndent()
        )
        val summary = buildString {
            appendLine("Current URL: ${s.currentUrl}")
            appendLine("Page Title: ${s.pageTitle}")
            appendLine("User-Agent: ${if (s.desktopMode) "Desktop Chrome" else "Mobile Chrome"}")
            appendLine("Cookies -> WhatsApp: ${if (s.whatsappCookiesPresent) "Present" else "None"}, Telegram: ${if (s.telegramCookiesPresent) "Present" else "None"}, Instagram: ${if (s.instagramCookiesPresent) "Present" else "None"}")
            appendLine("Live DOM Check: $authHint")
        }
        _sessionState.update { it.copy(lastMcpInspection = summary) }
        summary
    }

    suspend fun readPageDom(maxChars: Int = 2400): String = withContext(Dispatchers.Main) {
        val safeMax = maxChars.coerceIn(300, 5000)
        val result = evaluateJsSafe(
            """
            (function() {
              var bodyText = (document.body && document.body.innerText) ? document.body.innerText : '';
              var compact = bodyText.replace(/\n{3,}/g, '\n\n').trim().slice(0, $safeMax);
              var buttons = Array.from(document.querySelectorAll('button, a, [role="button"]'))
                .map(function(el) { return (el.getAttribute('aria-label') || el.innerText || '').trim(); })
                .filter(function(t) { return t.length > 0 && t.length < 60; })
                .slice(0, 20);
              var inputs = Array.from(document.querySelectorAll('input, textarea, [contenteditable="true"]'))
                .map(function(el) {
                  return el.tagName.toLowerCase() +
                    (el.getAttribute('aria-label') ? '[aria-label="' + el.getAttribute('aria-label') + '"]' : '') +
                    (el.getAttribute('placeholder') ? '[placeholder="' + el.getAttribute('placeholder') + '"]' : '');
                })
                .slice(0, 12);
              return JSON.stringify({
                url: window.location.href,
                title: document.title,
                interactiveControls: buttons,
                inputs: inputs,
                visibleText: compact
              });
            })();
            """.trimIndent()
        )
        _sessionState.update { it.copy(lastMcpInspection = result.take(1200)) }
        result
    }

    suspend fun clickElement(query: String): String = withContext(Dispatchers.Main) {
        val escaped = JSONObject.quote(query.trim())
        val js = """
            (function() {
              var q = $escaped;
              if (!q) return 'Empty click query';
              var el = null;
              try { el = document.querySelector(q); } catch(e) {}
              if (!el) {
                var lower = q.toLowerCase();
                var candidates = Array.from(document.querySelectorAll('button, a, [role="button"], [role="listitem"], span, div'));
                el = candidates.find(function(node) {
                  var label = (node.getAttribute('aria-label') || node.innerText || '').trim().toLowerCase();
                  return label === lower || (label.length > 0 && label.length < 80 && label.indexOf(lower) !== -1);
                });
              }
              if (!el) return 'Element not found for: ' + q;
              el.scrollIntoView({behavior: 'smooth', block: 'center'});
              el.click();
              return 'Clicked element: ' + (el.getAttribute('aria-label') || el.innerText || el.tagName).trim().slice(0, 80);
            })();
        """.trimIndent()
        evaluateJsSafe(js)
    }

    suspend fun typeText(selector: String, text: String, pressEnter: Boolean = false): String =
        withContext(Dispatchers.Main) {
            val escapedSel = JSONObject.quote(selector.trim())
            val escapedText = JSONObject.quote(text)
            val js = """
                (function() {
                  var sel = $escapedSel;
                  var val = $escapedText;
                  var el = null;
                  if (sel) {
                    try { el = document.querySelector(sel); } catch(e) {}
                  }
                  if (!el) {
                    el = document.querySelector('[contenteditable="true"], textarea, input[type="text"], input[type="search"]');
                  }
                  if (!el) return 'No editable input element found.';
                  el.focus();
                  if (el.isContentEditable) {
                    document.execCommand('insertText', false, val);
                    el.dispatchEvent(new InputEvent('input', { bubbles: true, data: val }));
                  } else {
                    el.value = val;
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                  }
                  if ($pressEnter) {
                    el.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true }));
                    el.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true }));
                  }
                  return 'Entered text (' + val.length + ' chars) into ' + el.tagName.toLowerCase();
                })();
            """.trimIndent()
            evaluateJsSafe(js)
        }

    suspend fun scrollPage(direction: String): String = withContext(Dispatchers.Main) {
        val dir = direction.trim().lowercase()
        val js = when (dir) {
            "up" -> "window.scrollBy(0, -550); 'Scrolled up';"
            "top" -> "window.scrollTo(0, 0); 'Scrolled to top';"
            "bottom" -> "window.scrollTo(0, document.body.scrollHeight); 'Scrolled to bottom';"
            else -> "window.scrollBy(0, 550); 'Scrolled down';"
        }
        evaluateJsSafe(js)
    }

    suspend fun waitSeconds(seconds: Int): String {
        val clamped = seconds.coerceIn(1, 6)
        delay(clamped * 1000L)
        refreshCookieIndicators()
        return "Waited ${clamped}s. Current URL: ${_sessionState.value.currentUrl}, title: '${_sessionState.value.pageTitle}'"
    }

    suspend fun listClickableElements(): String = withContext(Dispatchers.Main) {
        val js = """
            (function() {
              var nodes = Array.from(document.querySelectorAll('a, button, [role="button"], [role="listitem"], [role="row"], input, textarea, [contenteditable="true"]'));
              var items = nodes.map(function(el, idx) {
                var tag = el.tagName.toLowerCase();
                var label = (el.getAttribute('aria-label') || el.getAttribute('placeholder') || el.innerText || '').replace(/\s+/g, ' ').trim().slice(0, 70);
                return label ? (tag + ': ' + label) : null;
              }).filter(Boolean).slice(0, 35);
              return JSON.stringify({ url: window.location.href, count: items.length, elements: items });
            })();
        """.trimIndent()
        val res = evaluateJsSafe(js)
        _sessionState.update { it.copy(lastMcpInspection = res.take(1200)) }
        res
    }

    private suspend fun evaluateJsSafe(script: String): String {
        val wv = webView ?: return "Browser tab has not been opened yet. Navigate first or open the Browser tab."
        return withTimeoutOrNull(10_000L) {
            suspendCancellableCoroutine { cont ->
                wv.evaluateJavascript(script) { raw ->
                    val cleaned = decodeJsResult(raw)
                    if (cont.isActive) cont.resume(cleaned)
                }
            }
        } ?: "Browser evaluation timed out (page may still be loading). Try again in a moment."
    }

    private fun decodeJsResult(raw: String?): String {
        if (raw == null || raw == "null") return ""
        return try {
            JSONObject("{\"v\":$raw}").getString("v")
        } catch (_: Exception) {
            raw.trim('"')
        }
    }

    fun destroy() {
        webView?.destroy()
        webView = null
    }
}
