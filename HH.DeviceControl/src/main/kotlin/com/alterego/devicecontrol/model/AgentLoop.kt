package com.alterego.devicecontrol.model

import com.alterego.devicecontrol.memory.ConversationTurn
import com.alterego.devicecontrol.memory.MemoryDatabase
import com.alterego.devicecontrol.memory.TaskEntity
import com.alterego.devicecontrol.memory.TaskStep
import com.alterego.devicecontrol.runtime.DeviceControlRuntime
import org.json.JSONObject

/**
 * Oriente une demande utilisateur à travers : mémoire (contexte + enregistrement de la tâche) →
 * modèle (décide quoi faire) → DeviceControlRuntime (exécute, avec ActionGuard et audit déjà
 * en place) → retour au modèle → ... jusqu'à une réponse finale ou la limite anti-boucle.
 */
class AgentLoop(
    private val client: ModelClient,
    private val memory: MemoryDatabase,
) {
    companion object {
        private const val MAX_STEPS_PER_TURN = 8 // Garde-fou anti-boucle, comme côté Windows.
        private const val SYSTEM_PROMPT =
            "Tu es un agent qui pilote un téléphone Android pour l'utilisateur. Appelle " +
                "toujours find_accessible_elements ou read_foreground_app avant click_node " +
                "ou type_text pour connaître la bonne cible. Réponds en français."
    }

    suspend fun run(userInput: String): String {
        memory.conversation().insert(ConversationTurn(role = "user", content = userInput, createdAt = now()))
        memory.conversation().pruneKeepingLast()

        val taskId = memory.tasks().insert(
            TaskEntity(description = userInput, status = "in_progress", createdAt = now())
        )

        val history = buildInitialHistory(userInput)
        val tools = DeviceControlRuntime.registry.getTools()

        repeat(MAX_STEPS_PER_TURN) {
            when (val response = client.chat(history, tools)) {
                is ModelResponse.Text -> {
                    memory.tasks().complete(taskId, "done", now(), response.content)
                    memory.conversation().insert(ConversationTurn(role = "assistant", content = response.content, createdAt = now()))
                    return response.content
                }
                is ModelResponse.ToolCalls -> {
                    for (call in response.calls) {
                        val result = DeviceControlRuntime.execute(call.toolName, call.arguments)
                        val resultJson = JSONObject().apply {
                            put("success", result.success)
                            put("message", result.message)
                        }.toString()

                        memory.taskSteps().insert(
                            TaskStep(
                                taskId = taskId,
                                toolName = call.toolName,
                                argumentsJson = JSONObject(call.arguments).toString(),
                                resultSummary = result.message,
                                createdAt = now(),
                            )
                        )

                        history.add(ChatMessage(role = "assistant", content = "", toolCallId = call.id))
                        history.add(ChatMessage(role = "tool", content = resultJson, toolCallId = call.id))
                    }
                }
            }
        }

        val timeoutMessage = "Je me suis arrêté après $MAX_STEPS_PER_TURN étapes sans conclure — dis-moi si je dois continuer."
        memory.tasks().complete(taskId, "failed", now(), timeoutMessage)
        return timeoutMessage
    }

    private fun buildInitialHistory(userInput: String): MutableList<ChatMessage> = mutableListOf(
        ChatMessage(role = "system", content = SYSTEM_PROMPT),
        ChatMessage(role = "user", content = userInput),
    )

    private fun now(): Long = System.currentTimeMillis()
}
