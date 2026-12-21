package com.alterego.devicecontrol.tools

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import com.alterego.devicecontrol.Permission
import com.alterego.devicecontrol.RiskLevel
import com.alterego.devicecontrol.ToolDescriptor
import com.alterego.devicecontrol.ToolResult
import com.alterego.devicecontrol.runtime.DeviceControlRuntime
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume

private const val MAX_ELEMENTS = 250

class ReadForegroundAppTool : IDeviceTool {
    override val descriptor = ToolDescriptor(
        "read_foreground_app",
        "Lit le nom du package et le titre de la fenêtre actuellement affichée.",
        listOf(Permission.ScreenObservation), RiskLevel.ReadOnly,
    )

    override suspend fun execute(args: Map<String, Any?>): ToolResult {
        val service = DeviceControlRuntime.service ?: return ToolResult(false, "Service non connecté.")
        val root = service.rootInActiveWindow ?: return ToolResult(false, "Aucune fenêtre active.")
        val packageName = root.packageName?.toString()
        val title = root.text?.toString() ?: root.contentDescription?.toString()
        return ToolResult(true, "Fenêtre active récupérée.", mapOf("package" to packageName, "title" to title))
    }
}

class FindAccessibleElementsTool : IDeviceTool {
    override val descriptor = ToolDescriptor(
        "find_accessible_elements",
        "Liste les éléments cliquables/saisissables de l'écran actuel, avec un nodeId à réutiliser pour click_node/type_text. Les nodeId expirent au prochain appel de cet outil.",
        listOf(Permission.ScreenObservation), RiskLevel.ReadOnly,
    )

    override suspend fun execute(args: Map<String, Any?>): ToolResult {
        val service = DeviceControlRuntime.service ?: return ToolResult(false, "Service non connecté.")
        val root = service.rootInActiveWindow ?: return ToolResult(false, "Aucune fenêtre active.")

        NodeCache.reset()
        val items = JSONArray()
        walk(root, items)
        return ToolResult(true, "${items.length()} éléments trouvés.", items)
    }

    private fun walk(node: AccessibilityNodeInfo, items: JSONArray) {
        if (items.length() >= MAX_ELEMENTS) return

        val isInteresting = node.isClickable || node.isEditable || node.isCheckable ||
            !node.text.isNullOrBlank() || !node.contentDescription.isNullOrBlank()

        if (isInteresting) {
            val id = NodeCache.put(node)
            val bounds = Rect().also { node.getBoundsInScreen(it) }

            // Jamais le contenu d'un champ mot de passe, même tronqué : masqué entièrement,
            // comme côté Windows (IsPasswordProperty).
            val label = if (node.isPassword) "[champ mot de passe masqué]"
                else (node.text?.toString() ?: node.contentDescription?.toString() ?: "")

            items.put(JSONObject().apply {
                put("nodeId", id)
                put("text", label.take(200))
                put("className", node.className?.toString())
                put("clickable", node.isClickable)
                put("editable", node.isEditable)
                put("bounds", JSONObject().apply {
                    put("x", bounds.centerX())
                    put("y", bounds.centerY())
                })
            })
        }

        for (i in 0 until node.childCount) {
            if (items.length() >= MAX_ELEMENTS) return
            val child = node.getChild(i) ?: continue
            walk(child, items)
        }
    }
}

class ClickNodeTool : IDeviceTool {
    override val descriptor = ToolDescriptor(
        "click_node",
        "Clique sur un élément précédemment listé par find_accessible_elements, via son nodeId. Toujours appeler find_accessible_elements juste avant.",
        listOf(Permission.TapControl), RiskLevel.Sensitive,
    )

    override suspend fun execute(args: Map<String, Any?>): ToolResult {
        val nodeId = args["nodeId"] as? String ?: return ToolResult(false, "Argument nodeId obligatoire.")
        val node = NodeCache.get(nodeId)
            ?: return ToolResult(false, "nodeId inconnu ou expiré — relance find_accessible_elements.")

        if (!node.refresh()) {
            return ToolResult(false, "Élément obsolète (l'écran a changé) — relance find_accessible_elements.")
        }

        if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return ToolResult(true, "Clic effectué.")
        }

        // Repli : taper au centre des bornes de l'élément si l'action directe est refusée.
        val bounds = Rect().also { node.getBoundsInScreen(it) }
        return tapAt(bounds.centerX(), bounds.centerY())
    }
}

class TapAtTool : IDeviceTool {
    override val descriptor = ToolDescriptor(
        "tap_at",
        "Tape à des coordonnées écran précises. Repli à utiliser seulement quand click_node échoue (ex. jeux, canvas custom).",
        listOf(Permission.TapControl), RiskLevel.Sensitive,
    )

    override suspend fun execute(args: Map<String, Any?>): ToolResult {
        val x = (args["x"] as? Number)?.toInt() ?: return ToolResult(false, "Argument x obligatoire.")
        val y = (args["y"] as? Number)?.toInt() ?: return ToolResult(false, "Argument y obligatoire.")
        return tapAt(x, y)
    }
}

private suspend fun tapAt(x: Int, y: Int): ToolResult {
    val service = DeviceControlRuntime.service ?: return ToolResult(false, "Service non connecté.")
    val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
    val gesture = GestureDescription.Builder()
        .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
        .build()

    return suspendCancellableCoroutine { continuation ->
        val callback = object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                if (continuation.isActive) continuation.resume(ToolResult(true, "Tap effectué en ($x,$y)."))
            }
            override fun onCancelled(gestureDescription: GestureDescription?) {
                if (continuation.isActive) continuation.resume(ToolResult(false, "Geste annulé par le système."))
            }
        }
        val dispatched = service.dispatchGesture(gesture, callback, null)
        if (!dispatched && continuation.isActive) {
            continuation.resume(ToolResult(false, "Échec de l'envoi du geste (dispatchGesture a refusé)."))
        }
    }
}

class TypeTextTool : IDeviceTool {
    override val descriptor = ToolDescriptor(
        "type_text",
        "Saisit du texte dans un champ précédemment listé par find_accessible_elements (nodeId). N'envoie/ne soumet rien automatiquement.",
        listOf(Permission.TextInput), RiskLevel.Sensitive,
    )

    override suspend fun execute(args: Map<String, Any?>): ToolResult {
        val nodeId = args["nodeId"] as? String ?: return ToolResult(false, "Argument nodeId obligatoire.")
        val text = args["text"] as? String ?: return ToolResult(false, "Argument text obligatoire.")
        val node = NodeCache.get(nodeId)
            ?: return ToolResult(false, "nodeId inconnu ou expiré — relance find_accessible_elements.")

        if (!node.refresh()) return ToolResult(false, "Élément obsolète — relance find_accessible_elements.")
        if (!node.isEditable) return ToolResult(false, "Cet élément n'est pas un champ de saisie.")

        val arguments = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)) {
            ToolResult(true, "Texte saisi.")
        } else {
            ToolResult(false, "Échec de la saisie (ACTION_SET_TEXT refusé par l'app).")
        }
    }
}

class OpenAppTool : IDeviceTool {
    override val descriptor = ToolDescriptor(
        "open_app",
        "Ouvre une application installée par son nom de package (ex. com.google.android.youtube, com.whatsapp).",
        listOf(Permission.AppLaunch), RiskLevel.Reversible,
    )

    override suspend fun execute(args: Map<String, Any?>): ToolResult {
        val packageName = args["packageName"] as? String ?: return ToolResult(false, "Argument packageName obligatoire.")
        val service = DeviceControlRuntime.service ?: return ToolResult(false, "Service non connecté.")
        val intent = service.packageManager.getLaunchIntentForPackage(packageName)
            ?: return ToolResult(false, "App introuvable ou non installée : $packageName")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        service.startActivity(intent)
        return ToolResult(true, "App lancée : $packageName")
    }
}

class GoBackTool : IDeviceTool {
    override val descriptor = ToolDescriptor(
        "go_back", "Appuie sur le bouton retour du système.",
        listOf(Permission.Navigation), RiskLevel.Reversible,
    )

    override suspend fun execute(args: Map<String, Any?>): ToolResult {
        val service = DeviceControlRuntime.service ?: return ToolResult(false, "Service non connecté.")
        val performed = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
        return ToolResult(performed, if (performed) "Retour effectué." else "Échec de l'action retour.")
    }
}

class GoHomeTool : IDeviceTool {
    override val descriptor = ToolDescriptor(
        "go_home", "Retourne à l'écran d'accueil.",
        listOf(Permission.Navigation), RiskLevel.Reversible,
    )

    override suspend fun execute(args: Map<String, Any?>): ToolResult {
        val service = DeviceControlRuntime.service ?: return ToolResult(false, "Service non connecté.")
        val performed = service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        return ToolResult(performed, if (performed) "Retour à l'accueil effectué." else "Échec de l'action accueil.")
    }
}

class ScrollTool : IDeviceTool {
    override val descriptor = ToolDescriptor(
        "scroll",
        "Fait défiler l'élément défilable le plus proche de la racine (listes de messages, d'abonnés, etc.). direction: 'forward' ou 'backward'.",
        listOf(Permission.Navigation), RiskLevel.Reversible,
    )

    override suspend fun execute(args: Map<String, Any?>): ToolResult {
        val service = DeviceControlRuntime.service ?: return ToolResult(false, "Service non connecté.")
        val direction = (args["direction"] as? String) ?: "forward"
        val root = service.rootInActiveWindow ?: return ToolResult(false, "Aucune fenêtre active.")
        val scrollable = findScrollable(root) ?: return ToolResult(false, "Aucun élément défilable trouvé.")

        val action = if (direction == "backward") AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
            else AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        val performed = scrollable.performAction(action)
        return ToolResult(performed, if (performed) "Défilement ($direction) effectué." else "Échec du défilement.")
    }

    private fun findScrollable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isScrollable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            findScrollable(child)?.let { return it }
        }
        return null
    }
}
