package com.alterego.devicecontrol.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.alterego.devicecontrol.runtime.DeviceControlRuntime

/**
 * Déclaré dans AndroidManifest.xml + accessibility_service_config.xml. L'utilisateur doit
 * l'activer manuellement dans Paramètres > Accessibilité — aucun moyen programmatique de
 * contourner ça, c'est une barrière posée volontairement par Android.
 */
class AlterEgoAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        DeviceControlRuntime.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Les outils lisent rootInActiveWindow à la demande (pull plutôt que push) ; pas besoin
        // de réagir à chaque événement ici pour l'instant.
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        DeviceControlRuntime.detach()
        super.onDestroy()
    }
}
