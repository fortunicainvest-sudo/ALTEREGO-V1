package com.alterego.devicecontrol.runtime

import android.accessibilityservice.AccessibilityService
import com.alterego.devicecontrol.audit.AuditLogger
import com.alterego.devicecontrol.security.ActionGuard
import com.alterego.devicecontrol.tools.*
import com.alterego.devicecontrol.ToolResult

/**
 * Singleton plutôt qu'instance injectée : le cycle de vie d'un AccessibilityService est géré
 * par le système (il peut être recréé à tout moment), donc c'est lui qui s'attache/se détache
 * du runtime plutôt que l'inverse — même logique que HHRuntime côté C#, mais adaptée à cette
 * contrainte de plateforme.
 */
object DeviceControlRuntime {
    var service: AccessibilityService? = null
        private set

    private var auditLogger: AuditLogger? = null
    val registry = ToolRegistry()

    fun attach(service: AccessibilityService) {
        this.service = service
        if (auditLogger == null) auditLogger = AuditLogger(service)
        if (registry.getTools().isEmpty()) {
            registry.register(ReadForegroundAppTool())
            registry.register(FindAccessibleElementsTool())
            registry.register(ClickNodeTool())
            registry.register(TapAtTool())
            registry.register(TypeTextTool())
            registry.register(OpenAppTool())
            registry.register(GoBackTool())
            registry.register(GoHomeTool())
            registry.register(ScrollTool())
        }
    }

    fun detach() {
        service = null
    }

    suspend fun execute(name: String, args: Map<String, Any?>): ToolResult {
        val svc = service ?: return ToolResult(false, "Service d'accessibilité non connecté.")
        val audit = auditLogger ?: return ToolResult(false, "Audit non initialisé.")

        val descriptor = registry.find(name)
        if (descriptor == null) {
            audit.write("tool_unknown", mapOf("tool" to name))
            return ToolResult(false, "Outil inconnu.")
        }

        if (!ActionGuard.authorize(svc, descriptor.risk, name, descriptor.description)) {
            audit.write("confirmation_denied", mapOf("tool" to name, "risk" to descriptor.risk.name))
            return ToolResult(false, "Action refusée par l'utilisateur.")
        }

        val result = registry.execute(name, args)
        audit.write("tool_execution", mapOf("tool" to name, "success" to result.success, "message" to result.message))
        return result
    }
}
