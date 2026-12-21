package com.alterego.devicecontrol.model

import com.alterego.devicecontrol.ToolDescriptor

data class ChatMessage(
    /** "user" | "assistant" | "tool" */
    val role: String,
    val content: String,
    /** Renseigné sur un message role="tool" : à quel appel d'outil cette réponse correspond. */
    val toolCallId: String? = null,
)

data class ToolCallRequest(
    val id: String,
    val toolName: String,
    val arguments: Map<String, Any?>,
)

/** Soit du texte final, soit une liste d'appels d'outils à exécuter avant de rappeler le modèle. */
sealed class ModelResponse {
    data class Text(val content: String) : ModelResponse()
    data class ToolCalls(val calls: List<ToolCallRequest>) : ModelResponse()
}

/**
 * Un seul appel par tour de boucle : AgentLoop fournit l'historique complet (y compris les
 * résultats d'outils déjà obtenus) et reçoit soit une réponse finale, soit de nouveaux appels
 * à exécuter. Pas de streaming dans cette V1 — plus simple à boucler avec exécution d'outils
 * entre chaque tour.
 *
 * ChatMessage/ToolCallRequest sont une représentation volontairement simplifiée, commune aux
 * trois fournisseurs. En interne, l'implémentation concrète (une fois le fournisseur choisi)
 * devra très probablement garder sa PROPRE représentation native de la conversation en plus de
 * celle-ci — Claude (content blocks tool_use), OpenAI (assistant.tool_calls) et Gemini
 * (functionCall parts) structurent chacun différemment "le modèle a demandé cet appel", et
 * aplatir ça en ChatMessage perdrait des informations nécessaires au tour suivant.
 */
interface ModelClient {
    suspend fun chat(messages: List<ChatMessage>, tools: List<ToolDescriptor>): ModelResponse
}
