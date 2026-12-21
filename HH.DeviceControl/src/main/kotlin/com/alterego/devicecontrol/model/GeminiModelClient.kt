package com.alterego.devicecontrol.model

import com.alterego.devicecontrol.ToolDescriptor
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Implémentation concrète pour l'API Gemini (generativelanguage.googleapis.com). Remplaçable
 * par Claude/OpenAI sans toucher à AgentLoop : il suffit d'implémenter ModelClient.
 *
 * Particularités du format Gemini à garder en tête si on écrit un autre client plus tard :
 * - rôle "model" (pas "assistant"), rôle "function" (pas "tool") pour les résultats d'outils.
 * - le system prompt est un champ séparé (systemInstruction), pas un message dans "contents".
 * - les arguments d'un appel de fonction sont un objet JSON direct (functionCall.args), pas une
 *   chaîne JSON à reparser, contrairement à OpenAI.
 */
class GeminiModelClient(
    private val apiKey: String,
    private val model: String = "gemini-2.5-flash",
) : ModelClient {

    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    override suspend fun chat(messages: List<ChatMessage>, tools: List<ToolDescriptor>): ModelResponse {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"

        val body = JSONObject().apply {
            put("contents", buildContents(messages))
            if (tools.isNotEmpty()) put("tools", JSONArray().put(buildToolDeclarations(tools)))
            messages.firstOrNull { it.role == "system" }?.let { systemMessage ->
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", systemMessage.content)))
                })
            }
        }

        val request = Request.Builder()
            .url(url)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val responseText = executeAsync(request)
        return parseResponse(JSONObject(responseText))
    }

    private fun buildContents(messages: List<ChatMessage>): JSONArray {
        val contents = JSONArray()
        for (message in messages) {
            when (message.role) {
                "system" -> {} // Géré à part via systemInstruction, pas un tour de conversation.
                "user" -> contents.put(textContent("user", message.content))
                "assistant" -> {
                    // AgentLoop insère un message assistant vide comme simple marqueur de
                    // position pour chaque appel d'outil ; seul le texte éventuel nous intéresse
                    // ici (le functionResponse qui suit porte déjà le nom de la fonction).
                    if (message.content.isNotBlank()) contents.put(textContent("model", message.content))
                }
                "tool" -> {
                    val payload = JSONObject(message.content)
                    contents.put(JSONObject().apply {
                        put("role", "function")
                        put("parts", JSONArray().put(JSONObject().apply {
                            put("functionResponse", JSONObject().apply {
                                put("name", message.toolCallId ?: "unknown")
                                put("response", payload)
                            })
                        }))
                    })
                }
            }
        }
        return contents
    }

    private fun textContent(role: String, text: String) = JSONObject().apply {
        put("role", role)
        put("parts", JSONArray().put(JSONObject().put("text", text)))
    }

    private fun buildToolDeclarations(tools: List<ToolDescriptor>): JSONObject {
        val declarations = JSONArray()
        for (tool in tools) {
            declarations.put(JSONObject().apply {
                put("name", tool.name)
                put("description", tool.description)
                // Schéma générique volontairement permissif : les arguments précis par outil
                // (x/y pour tap_at, nodeId/text pour type_text...) sont documentés dans la
                // description de chaque ToolDescriptor plutôt que validés ici côté schéma —
                // à affiner outil par outil si la précision des appels doit être resserrée.
                put("parameters", JSONObject().apply {
                    put("type", "OBJECT")
                    put("properties", JSONObject())
                })
            })
        }
        return JSONObject().apply { put("functionDeclarations", declarations) }
    }

    private fun parseResponse(json: JSONObject): ModelResponse {
        val candidates = json.optJSONArray("candidates")
        if (candidates == null || candidates.length() == 0) {
            val blockReason = json.optJSONObject("promptFeedback")?.optString("blockReason")
            return ModelResponse.Text(
                if (!blockReason.isNullOrBlank()) "Réponse bloquée par Gemini : $blockReason"
                else "Gemini n'a renvoyé aucune réponse exploitable."
            )
        }

        val parts = candidates.getJSONObject(0).getJSONObject("content").optJSONArray("parts") ?: JSONArray()
        val calls = mutableListOf<ToolCallRequest>()
        val textBuilder = StringBuilder()

        for (i in 0 until parts.length()) {
            val part = parts.getJSONObject(i)
            if (part.has("functionCall")) {
                val functionCall = part.getJSONObject("functionCall")
                val arguments = mutableMapOf<String, Any?>()
                functionCall.optJSONObject("args")?.let { argsJson ->
                    argsJson.keys().asSequence().forEach { key -> arguments[key] = argsJson.get(key) }
                }
                calls.add(ToolCallRequest(id = UUID.randomUUID().toString(), toolName = functionCall.getString("name"), arguments = arguments))
            }
            if (part.has("text")) textBuilder.append(part.getString("text"))
        }

        return if (calls.isNotEmpty()) ModelResponse.ToolCalls(calls) else ModelResponse.Text(textBuilder.toString())
    }

    private suspend fun executeAsync(request: Request): String = suspendCancellableCoroutine { continuation ->
        val call = http.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    val text = it.body?.string().orEmpty()
                    if (!it.isSuccessful) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(IOException("Gemini a répondu ${it.code} : $text"))
                        }
                    } else if (continuation.isActive) {
                        continuation.resume(text)
                    }
                }
            }
        })
    }
}
