package com.alterego.devicecontrol.model

import android.content.Context
import com.alterego.devicecontrol.memory.MemoryDatabase

/**
 * Point d'entrée pour l'app hôte : une seule méthode, `ask`, qui vérifie la clé, construit la
 * boucle et retourne la réponse finale du modèle. Garde ApiKeyStore/GeminiModelClient/
 * MemoryDatabase/AgentLoop comme des pièces indépendantes et testables séparément, mais évite à
 * l'app hôte d'avoir à les assembler elle-même à chaque appel.
 */
object AlterEgoAgent {

    sealed class AskResult {
        data class Success(val answer: String) : AskResult()
        object MissingApiKey : AskResult()
    }

    suspend fun ask(context: Context, userInput: String): AskResult {
        val keyStore = ApiKeyStore(context)
        val apiKey = keyStore.get() ?: return AskResult.MissingApiKey

        val client = GeminiModelClient(apiKey)
        val memory = MemoryDatabase.get(context)
        val loop = AgentLoop(client, memory)

        return AskResult.Success(loop.run(userInput))
    }
}
