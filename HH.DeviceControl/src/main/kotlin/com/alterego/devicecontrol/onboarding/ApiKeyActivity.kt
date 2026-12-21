package com.alterego.devicecontrol.onboarding

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.alterego.devicecontrol.model.ApiKeyStore

/**
 * Écran affiché une fois à l'installation (et accessible depuis les réglages ensuite). Le texte
 * de consentement ci-dessous est un PREMIER JET à faire relire/adapter — mais le principe ne
 * doit pas changer : dire clairement que le contenu de l'écran observé par ALTEREGO part vers
 * le fournisseur du modèle à chaque action, pas seulement "votre message".
 */
class ApiKeyActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val store = ApiKeyStore(this)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 96, 56, 56)
        }

        layout.addView(TextView(this).apply {
            text = "Connecter votre clé API"
            textSize = 20f
        })

        layout.addView(TextView(this).apply {
            setPadding(0, 32, 0, 32)
            text = """
                ALTEREGO a besoin d'une clé API pour raisonner sur vos demandes. Cette clé est
                stockée chiffrée sur cet appareil et n'est envoyée qu'au fournisseur du modèle —
                jamais à un serveur d'ALTEREGO (il n'y en a pas).

                Important : pour exécuter une demande, ALTEREGO envoie au fournisseur le contenu
                pertinent de votre écran (texte des éléments visibles, y compris dans des apps
                comme WhatsApp) — pas seulement ce que vous tapez. Vérifiez la politique de
                confidentialité de votre fournisseur avant de continuer.
            """.trimIndent()
        })

        val input = EditText(this).apply {
            hint = "Collez votre clé API ici"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        layout.addView(input)

        if (store.isConfigured()) {
            layout.addView(TextView(this).apply {
                setPadding(0, 16, 0, 0)
                text = "Une clé est déjà enregistrée."
            })
        }

        layout.addView(Button(this).apply {
            text = "Enregistrer"
            setOnClickListener {
                val key = input.text.toString().trim()
                if (key.isNotEmpty()) {
                    store.save(key)
                    finish()
                }
            }
        })

        if (store.isConfigured()) {
            layout.addView(Button(this).apply {
                text = "Supprimer la clé enregistrée"
                setOnClickListener {
                    store.clear()
                    finish()
                }
            })
        }

        setContentView(layout)
    }
}
