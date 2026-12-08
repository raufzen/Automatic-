package com.example.engine

import android.util.Log
import com.example.data.SecureKeyStore
import com.example.model.AiProviderId
import com.example.model.McpToolDescriptor
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "AiAutomationEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class ParsedToolCall(
    val toolName: String,
    val args: JSONObject
)

class AiAutomationEngine(
    private val secureKeyStore: SecureKeyStore
) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val geminiFallbackModel: GenerativeModel by lazy {
        createGeminiModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL
        )
    }

    private val geminiModelCache = mutableMapOf<String, GenerativeModel>()

    private fun getOrCreatePrimaryGemini(modelName: String): GenerativeModel {
        val safeName = when (modelName) {
            "gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-3.8-flash" -> modelName
            else -> "gemini-4-hydrogen"
        }
        val level = if (safeName == "gemini-3.5-flash-lite") {
            ThinkingLevel.MINIMAL
        } else {
            // gemini-4-hydrogen and gemini-3.8-flash reject MINIMAL with HTTP 400.
            ThinkingLevel.LOW
        }
        return synchronized(geminiModelCache) {
            geminiModelCache.getOrPut(safeName) {
                createGeminiModel(safeName, level)
            }
        }
    }

    private fun createGeminiModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    /**
     * True only when FirebaseApp was successfully initialized with a real
     * google-services config. Builds without google-services.json (or with the
     * CI placeholder) must report Firebase AI as unavailable instead of
     * crashing later inside the Firebase SDK.
     */
    fun isFirebaseAvailable(): Boolean {
        return try {
            FirebaseApp.getInstance()
            true
        } catch (e: Exception) {
            false
        }
    }

    fun isProviderConfigured(provider: AiProviderId): Boolean {
        return when (provider) {
            AiProviderId.GEMINI_FIREBASE -> isFirebaseAvailable() || hasUserCustomKey(provider)
            AiProviderId.XAI_GROK,
            AiProviderId.OPENAI_CODEX,
            AiProviderId.ANTHROPIC_CLAUDE -> secureKeyStore.hasApiKey(provider)
        }
    }

    fun hasUserCustomKey(provider: AiProviderId): Boolean =
        secureKeyStore.hasApiKey(provider)

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    fun buildSystemPrompt(
        availableTools: List<McpToolDescriptor>,
        browserSummary: String,
        linuxReady: Boolean
    ): String {
        val toolsCatalog = availableTools.joinToString("\n") { tool ->
            "- ${tool.toolName} [server=${tool.serverName}]: ${tool.description} | args example: ${tool.inputHint}"
        }
        return """
            You are TermMCP Autonomous Agent running inside an Android Browser MCP + Linux Terminal + Multi-MCP automation app.
            Reply in the same language as the user (Hindi, Hinglish, or English). Be concise, proactive, and thorough.

            LIVE ENVIRONMENT CONTEXT:
            - Browser state: $browserSummary
            - Linux Environment: ${if (linuxReady) "Installed and active" else "Not downloaded yet (user can download it in the Terminal tab)"}

            AVAILABLE MCP TOOLS:
            $toolsCatalog

            AUTONOMOUS EXECUTION PROTOCOL:
            You operate in full Auto-Pilot mode (up to 8 chained tool steps per task). Do NOT ask the user to manually do steps you can perform yourself via MCP tools!
            Plan and chain the necessary tools step by step (for example: browser_navigate -> browser_wait -> browser_get_session_status -> browser_read_page_dom / browser_list_clickable -> browser_click_element / browser_type_text -> terminal_write_file).
            Whenever you want to execute the next tool step, respond ONLY with a single tool call marker in this exact format:
            [[TOOL_CALL:{"tool":"<tool_name>","args":{...}}]]

            Wait for the real tool output before taking the next step. Never fabricate browser DOM content, cookie status, or command outputs.
            Only stop calling tools and give your final response when the full user task is completed (or if an official login/QR/OTP screen genuinely requires the user to scan/sign in).
        """.trimIndent()
    }

    fun parseToolCall(text: String): ParsedToolCall? {
        val startToken = "[[TOOL_CALL:"
        val startIdx = text.indexOf(startToken)
        if (startIdx == -1) return null
        val jsonStart = startIdx + startToken.length
        val endIdx = text.indexOf("]]", jsonStart)
        val rawJson = if (endIdx != -1) text.substring(jsonStart, endIdx).trim() else text.substring(jsonStart).trim()
        return try {
            val obj = JSONObject(rawJson)
            val tool = obj.optString("tool").trim()
            if (tool.isEmpty()) null else ParsedToolCall(tool, obj.optJSONObject("args") ?: JSONObject())
        } catch (e: Exception) {
            Log.w(TAG, "Could not parse tool call marker", e)
            null
        }
    }

    suspend fun generateTurn(
        provider: AiProviderId,
        modelName: String,
        systemPrompt: String,
        conversationTranscript: List<Pair<String, String>>,
        onStreamChunk: (String) -> Unit
    ): String {
        return when (provider) {
            AiProviderId.GEMINI_FIREBASE -> {
                val userGeminiKey = secureKeyStore.getApiKey(AiProviderId.GEMINI_FIREBASE)
                if (userGeminiKey.isNotBlank()) {
                    callUserGeminiKey(
                        apiKey = userGeminiKey,
                        model = modelName,
                        systemPrompt = systemPrompt,
                        transcript = conversationTranscript,
                        onStreamChunk = onStreamChunk
                    )
                } else {
                    runGeminiWithFailover(
                        modelName = modelName,
                        systemPrompt = systemPrompt,
                        transcript = conversationTranscript,
                        onStreamChunk = onStreamChunk
                    )
                }
            }
            AiProviderId.XAI_GROK -> callOpenAiCompatible(
                providerName = "xAI Grok",
                endpoint = "https://api.x.ai/v1/chat/completions",
                apiKey = secureKeyStore.getApiKey(AiProviderId.XAI_GROK),
                model = modelName,
                systemPrompt = systemPrompt,
                transcript = conversationTranscript,
                onStreamChunk = onStreamChunk
            )
            AiProviderId.OPENAI_CODEX -> callOpenAiCompatible(
                providerName = "OpenAI / Codex",
                endpoint = "https://api.openai.com/v1/chat/completions",
                apiKey = secureKeyStore.getApiKey(AiProviderId.OPENAI_CODEX),
                model = modelName,
                systemPrompt = systemPrompt,
                transcript = conversationTranscript,
                onStreamChunk = onStreamChunk
            )
            AiProviderId.ANTHROPIC_CLAUDE -> callAnthropic(
                apiKey = secureKeyStore.getApiKey(AiProviderId.ANTHROPIC_CLAUDE),
                model = modelName,
                systemPrompt = systemPrompt,
                transcript = conversationTranscript,
                onStreamChunk = onStreamChunk
            )
        }
    }

    private suspend fun callUserGeminiKey(
        apiKey: String,
        model: String,
        systemPrompt: String,
        transcript: List<Pair<String, String>>,
        onStreamChunk: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        // Gemini requires the first content to be a user turn and roles to
        // alternate; normalize chat history that may start with the assistant
        // or contain consecutive same-role messages.
        val normalized = mutableListOf<Pair<String, String>>()
        for ((role, text) in transcript) {
            val geminiRole = if (role == "assistant") "model" else "user"
            val last = normalized.lastOrNull()
            if (last != null && last.first == geminiRole) {
                normalized[normalized.lastIndex] = geminiRole to (last.second + "\n" + text)
            } else {
                normalized.add(geminiRole to text)
            }
        }
        while (normalized.firstOrNull()?.first == "model") {
            normalized.removeAt(0)
        }
        if (normalized.isEmpty()) {
            normalized.add("user" to "Hello")
        }
        val contents = JSONArray().apply {
            normalized.forEach { (geminiRole, text) ->
                put(
                    JSONObject()
                        .put("role", geminiRole)
                        .put("parts", JSONArray().put(JSONObject().put("text", text)))
                )
            }
        }
        val payload = JSONObject().apply {
            put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
            put("contents", contents)
        }
        val safeModel = model.trim().replace(Regex("[^A-Za-z0-9._-]"), "")
            .ifBlank { "gemini-3.5-flash-lite" }
        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$safeModel:generateContent")
            .header("x-goog-api-key", apiKey.trim())
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Gemini API HTTP ${resp.code}: ${body.take(220)}")
            }
            val json = JSONObject(body)
            val text = json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                ?.trim()
                .orEmpty()
            if (text.isEmpty()) {
                throw IllegalStateException("Gemini API returned an empty response.")
            }
            onStreamChunk(text)
            text
        }
    }

    private suspend fun runGeminiWithFailover(
        modelName: String,
        systemPrompt: String,
        transcript: List<Pair<String, String>>,
        onStreamChunk: (String) -> Unit
    ): String {
        val promptContent = buildString {
            appendLine(systemPrompt)
            appendLine()
            appendLine("CONVERSATION:")
            transcript.forEach { (role, text) ->
                appendLine("${role.uppercase()}: $text")
            }
        }

        if (!isFirebaseAvailable()) {
            throw IllegalStateException(
                "Firebase AI is not configured in this build (missing google-services.json). " +
                    "Add a real google-services.json, or set your own Gemini API key in MCP & AI Hub."
            )
        }

        val primary = getOrCreatePrimaryGemini(modelName)
        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                streamGeminiModel(primary, promptContent, onStreamChunk)
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                streamGeminiModel(geminiFallbackModel, promptContent, onStreamChunk)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary Gemini model hit transient error; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) {
                streamGeminiModel(geminiFallbackModel, promptContent, onStreamChunk)
            }
        }
    }

    private suspend fun streamGeminiModel(
        model: GenerativeModel,
        prompt: String,
        onStreamChunk: (String) -> Unit
    ): String {
        val sb = StringBuilder()
        model.generateContentStream(content("user") { text(prompt) }).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                sb.append(delta)
                onStreamChunk(sb.toString())
            }
        }
        val result = sb.toString().trim()
        if (result.isEmpty()) {
            throw IllegalStateException("Gemini returned an empty response.")
        }
        return result
    }

    private suspend fun callOpenAiCompatible(
        providerName: String,
        endpoint: String,
        apiKey: String,
        model: String,
        systemPrompt: String,
        transcript: List<Pair<String, String>>,
        onStreamChunk: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw IllegalStateException(
                "$providerName API key is not set. Open the MCP & AI tab -> tap 'API Key' on $providerName to enter your own key."
            )
        }
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            transcript.forEach { (role, text) ->
                val mappedRole = if (role == "assistant") "assistant" else "user"
                put(JSONObject().put("role", mappedRole).put("content", text))
            }
        }
        val payload = JSONObject().apply {
            put("model", model)
            put("messages", messages)
            put("temperature", 0.3)
        }
        val req = Request.Builder()
            .url(endpoint)
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("$providerName HTTP ${resp.code}: ${body.take(220)}")
            }
            val json = JSONObject(body)
            val content = json.optJSONArray("choices")
                ?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                ?.trim()
                .orEmpty()
            if (content.isEmpty()) {
                throw IllegalStateException("$providerName returned an empty response.")
            }
            onStreamChunk(content)
            content
        }
    }

    private suspend fun callAnthropic(
        apiKey: String,
        model: String,
        systemPrompt: String,
        transcript: List<Pair<String, String>>,
        onStreamChunk: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            throw IllegalStateException(
                "Anthropic API key is not set. Open the MCP & AI tab -> tap 'API Key' on Anthropic Claude to enter your own key."
            )
        }
        val messages = JSONArray().apply {
            transcript.forEach { (role, text) ->
                val mappedRole = if (role == "assistant") "assistant" else "user"
                put(JSONObject().put("role", mappedRole).put("content", text))
            }
        }
        val payload = JSONObject().apply {
            put("model", model)
            put("max_tokens", 1024)
            put("system", systemPrompt)
            put("messages", messages)
        }
        val req = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .header("x-api-key", apiKey.trim())
            .header("anthropic-version", "2023-06-01")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("Anthropic HTTP ${resp.code}: ${body.take(220)}")
            }
            val json = JSONObject(body)
            val arr = json.optJSONArray("content")
            val text = buildString {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val block = arr.optJSONObject(i)
                        if (block?.optString("type") == "text") {
                            append(block.optString("text"))
                        }
                    }
                }
            }.trim()
            if (text.isEmpty()) {
                throw IllegalStateException("Anthropic returned an empty response.")
            }
            onStreamChunk(text)
            text
        }
    }
}
