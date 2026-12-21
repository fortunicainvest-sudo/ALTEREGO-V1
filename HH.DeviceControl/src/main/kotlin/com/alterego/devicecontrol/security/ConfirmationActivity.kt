package com.alterego.devicecontrol.security

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class ConfirmationActivity : Activity() {

    private var requestId: String? = null
    private var resolved = false

    companion object {
        const val EXTRA_REQUEST_ID = "request_id"
        const val EXTRA_ACTION = "action"
        const val EXTRA_EXPLANATION = "explanation"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        requestId = intent.getStringExtra(EXTRA_REQUEST_ID)
        if (requestId == null) { finish(); return }

        val action = intent.getStringExtra(EXTRA_ACTION).orEmpty()
        val explanation = intent.getStringExtra(EXTRA_EXPLANATION).orEmpty()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 96, 56, 56)
        }
        layout.addView(TextView(this).apply {
            text = "$action\n\n$explanation"
            textSize = 16f
        })

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, 48, 0, 0)
        }
        buttons.addView(Button(this).apply {
            text = "Refuser"
            setOnClickListener { answer(false) }
        })
        buttons.addView(Button(this).apply {
            text = "Autoriser"
            setOnClickListener { answer(true) }
        })
        layout.addView(buttons)

        setContentView(layout)
    }

    private fun answer(approved: Boolean) {
        requestId?.let { ActionGuard.resolve(it, approved) }
        resolved = true
        finish()
    }

    override fun onDestroy() {
        // Fermée sans réponse explicite (retour système, tap en dehors...) : c'est un refus,
        // jamais une approbation silencieuse par défaut.
        if (!resolved) requestId?.let { ActionGuard.resolve(it, false) }
        super.onDestroy()
    }
}
