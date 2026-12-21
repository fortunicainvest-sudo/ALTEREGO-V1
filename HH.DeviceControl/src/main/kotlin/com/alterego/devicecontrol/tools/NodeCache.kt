package com.alterego.devicecontrol.tools

import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Les nœuds renvoyés par find_accessible_elements ne restent valides que jusqu'au prochain
 * appel à find_accessible_elements (ou jusqu'à ce que l'écran change sous eux) —
 * AccessibilityNodeInfo devient obsolète très vite. Chaque appel à find_accessible_elements
 * REMPLACE tout le cache plutôt que de l'accumuler ; click_node/type_text appellent node.refresh()
 * avant d'agir pour détecter un nœud devenu obsolète plutôt que de risquer une exception ou,
 * pire, d'agir sur le mauvais élément.
 *
 * node.recycle() est devenu un no-op à partir de l'API 33 (le système gère lui-même le cycle de
 * vie des nœuds sur les versions récentes) ; on l'appelle quand même par prudence sur les
 * versions antérieures, entouré d'un try/catch puisqu'il peut déjà être invalide.
 */
object NodeCache {
    private val counter = AtomicInteger(0)
    private var cache = ConcurrentHashMap<String, AccessibilityNodeInfo>()

    fun reset(): ConcurrentHashMap<String, AccessibilityNodeInfo> {
        cache.values.forEach { node -> try { @Suppress("DEPRECATION") node.recycle() } catch (_: Exception) {} }
        cache = ConcurrentHashMap()
        counter.set(0)
        return cache
    }

    fun put(node: AccessibilityNodeInfo): String {
        val id = "n${counter.incrementAndGet()}"
        cache[id] = node
        return id
    }

    fun get(id: String): AccessibilityNodeInfo? = cache[id]
}
