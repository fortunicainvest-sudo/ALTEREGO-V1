package com.alterego.devicecontrol.security

import android.content.Context
import android.content.Intent
import com.alterego.devicecontrol.RiskLevel
import kotlinx.coroutines.CompletableDeferred
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Miroir de l'ActionGuard C# : ReadOnly/Reversible passent sans confirmation ; Sensitive/
 * Destructive affichent toujours ConfirmationActivity et suspendent l'appelant jusqu'à la
 * réponse de l'utilisateur. Pas de minuteur, pas d'auto-approbation.
 */
object ActionGuard {
    private val pending = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()

    suspend fun authorize(context: Context, risk: RiskLevel, action: String, explanation: String): Boolean {
        if (risk == RiskLevel.ReadOnly || risk == RiskLevel.Reversible) return true

        val requestId = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<Boolean>()
        pending[requestId] = deferred

        val intent = Intent(context, ConfirmationActivity::class.java).apply {
            putExtra(ConfirmationActivity.EXTRA_REQUEST_ID, requestId)
            putExtra(ConfirmationActivity.EXTRA_ACTION, action)
            putExtra(ConfirmationActivity.EXTRA_EXPLANATION, explanation)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)

        return try {
            deferred.await()
        } finally {
            pending.remove(requestId)
        }
    }

    /** Appelé par ConfirmationActivity quand l'utilisateur répond (ou ferme sans répondre). */
    fun resolve(requestId: String, approved: Boolean) {
        pending[requestId]?.complete(approved)
    }
}
