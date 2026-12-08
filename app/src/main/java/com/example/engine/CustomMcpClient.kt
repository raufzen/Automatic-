package com.example.engine

import com.example.model.McpToolDescriptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

data class McpDiscoveryResult(
    val serverName: String,
    val protocolVersion: String,
    val tools: List<McpToolDescriptor>,
    val rawToolsJson: String
)

class CustomMcpClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val rpcId = AtomicInteger(1)

    fun validateEndpointUrl(url: String): String? {
        val trimmed = url.trim()
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            return "Invalid URL syntax."
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https") {
            return "Custom MCP endpoints must use https:// for security."
        }
        val host = uri.host?.lowercase() ?: return "Endpoint URL must contain a valid hostname."
        if (host == "localhost" || host == "169.254.169.254" || host == "0.0.0.0") {
            return "Loopback and metadata endpoints are blocked."
        }
        return null
    }

    private fun isBlockedAddress(url: String): Boolean {
        return try {
            val host = URI(url).host ?: return true
            if (host.equals("localhost", true) || host == "169.254.169.254") return true
            val addr = InetAddress.getByName(host)
            addr.isLoopbackAddress || addr.isAnyLocalAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress
        } catch (_: Exception) {
            // Fail closed: an unresolvable/suspicious host is treated as blocked.
            true
        }
    }

    suspend fun discoverTools(
        serverName: String,
        endpointUrl: String
    ): Result<McpDiscoveryResult> = withContext(Dispatchers.IO) {
        validateEndpointUrl(endpointUrl)?.let { return@withContext Result.failure(IllegalArgumentException(it)) }
        if (isBlockedAddress(endpointUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Private or loopback MCP hosts are blocked."))
        }

        try {
            // 1. MCP JSON-RPC 2.0 initialize handshake
            val initPayload = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", rpcId.getAndIncrement())
                put("method", "initialize")
                put("params", JSONObject().apply {
                    put("protocolVersion", "2024-11-05")
                    put("capabilities", JSONObject())
                    put("clientInfo", JSONObject().apply {
                        put("name", "TermMCP-Android")
                        put("version", "1.0.0")
                    })
                })
            }
            val initResp = postJsonRpc(endpointUrl, initPayload)
            val protocol = initResp.optJSONObject("result")?.optString("protocolVersion").orEmpty()
                .ifBlank { "2024-11-05" }

            // 2. MCP tools/list discovery
            val listPayload = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", rpcId.getAndIncrement())
                put("method", "tools/list")
                put("params", JSONObject())
            }
            val listResp = postJsonRpc(endpointUrl, listPayload)
            val toolsArr = listResp.optJSONObject("result")?.optJSONArray("tools") ?: JSONArray()
            val tools = mutableListOf<McpToolDescriptor>()
            for (i in 0 until toolsArr.length()) {
                val obj = toolsArr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                if (name.isNotEmpty()) {
                    tools.add(
                        McpToolDescriptor(
                            serverName = serverName,
                            toolName = name,
                            description = obj.optString("description", "Custom MCP tool"),
                            inputHint = obj.optJSONObject("inputSchema")?.toString()?.take(180) ?: "{}"
                        )
                    )
                }
            }
            Result.success(
                McpDiscoveryResult(
                    serverName = serverName,
                    protocolVersion = protocol,
                    tools = tools,
                    rawToolsJson = toolsArr.toString()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun callTool(
        endpointUrl: String,
        toolName: String,
        arguments: JSONObject
    ): Result<String> = withContext(Dispatchers.IO) {
        validateEndpointUrl(endpointUrl)?.let { return@withContext Result.failure(IllegalArgumentException(it)) }
        if (isBlockedAddress(endpointUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Private or loopback MCP hosts are blocked."))
        }
        try {
            val payload = JSONObject().apply {
                put("jsonrpc", "2.0")
                put("id", rpcId.getAndIncrement())
                put("method", "tools/call")
                put("params", JSONObject().apply {
                    put("name", toolName)
                    put("arguments", arguments)
                })
            }
            val resp = postJsonRpc(endpointUrl, payload)
            val errorObj = resp.optJSONObject("error")
            if (errorObj != null) {
                return@withContext Result.failure(
                    IllegalStateException("MCP error ${errorObj.optInt("code")}: ${errorObj.optString("message")}")
                )
            }
            val resultObj = resp.optJSONObject("result")
            val contentArr = resultObj?.optJSONArray("content")
            if (contentArr != null && contentArr.length() > 0) {
                val texts = (0 until contentArr.length()).mapNotNull { idx ->
                    val item = contentArr.optJSONObject(idx)
                    item?.optString("text")?.takeIf { it.isNotBlank() } ?: item?.toString()
                }
                Result.success(texts.joinToString("\n"))
            } else {
                Result.success(resultObj?.toString() ?: resp.toString())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun postJsonRpc(endpointUrl: String, payload: JSONObject): JSONObject {
        val req = Request.Builder()
            .url(endpointUrl)
            .header("Accept", "application/json, text/event-stream")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        client.newCall(req).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("MCP server returned HTTP ${response.code}: ${raw.take(200)}")
            }
            // Handle either direct JSON response or SSE `data: {...}` frame
            val jsonCandidate = if (raw.trimStart().startsWith("{")) {
                raw
            } else {
                raw.lineSequence()
                    .map { it.trim() }
                    .firstOrNull { it.startsWith("data:") && it.contains("{") }
                    ?.removePrefix("data:")
                    ?.trim()
                    ?: throw IllegalStateException("Unexpected non-JSON MCP response.")
            }
            return JSONObject(jsonCandidate)
        }
    }

    fun parseCachedTools(serverName: String, toolsJson: String): List<McpToolDescriptor> {
        return try {
            val arr = JSONArray(toolsJson)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = obj.optString("name").trim()
                if (name.isEmpty()) return@mapNotNull null
                McpToolDescriptor(
                    serverName = serverName,
                    toolName = name,
                    description = obj.optString("description", "Custom MCP tool"),
                    inputHint = obj.optJSONObject("inputSchema")?.toString()?.take(180) ?: "{}"
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
