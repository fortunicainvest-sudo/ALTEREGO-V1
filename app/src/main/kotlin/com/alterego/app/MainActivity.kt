package com.alterego.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import com.alterego.devicecontrol.model.AlterEgoAgent
import com.alterego.devicecontrol.onboarding.ApiKeyActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Écran minimal : configurer la clé API, activer le service d'accessibilité (les deux
 * préalables obligatoires), puis envoyer une demande en langage naturel à ALTEREGO.
 */
class MainActivity : Activity() {

    // Activity "nue" (pas ComponentActivity) pour rester cohérent avec le reste du module, donc
    // pas de lifecycleScope tout fait — on gère l'annulation nous-mêmes dans onDestroy().
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private lateinit var input: EditText
    private lateinit var output: TextView
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(56, 96, 56, 56)
        }

        root.addView(TextView(this).apply {
            text = "ALTEREGO"
            textSize = 24f
        })

        root.addView(Button(this).apply {
            text = "Configurer la clé API"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, ApiKeyActivity::class.java))
            }
        })

        root.addView(Button(this).apply {
            text = "Activer le service d'accessibilité"
            setOnClickListener {
                Toast.makeText(
                    this@MainActivity,
                    "Cherchez « ALTEREGO — contrôle d'appareil » dans la liste",
                    Toast.LENGTH_LONG,
                ).show()
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        input = EditText(this).apply {
            hint = "Que veux-tu que je fasse ? (ex. « ouvre YouTube »)"
        }
        root.addView(input)

        root.addView(Button(this).apply {
            text = "Envoyer"
            setOnClickListener { submit() }
        })

        progress = ProgressBar(this).apply { visibility = View.GONE }
        root.addView(progress)

        output = TextView(this).apply {
            setPadding(0, 48, 0, 0)
        }
        root.addView(output)

        setContentView(root)
    }

    private fun submit() {
        val request = input.text.toString().trim()
        if (request.isEmpty()) return

        progress.visibility = View.VISIBLE
        output.text = ""

        scope.launch {
            val result = try {
                AlterEgoAgent.ask(this@MainActivity, request)
            } catch (ex: Exception) {
                // Erreur réseau/API inattendue : on l'affiche plutôt que de laisser planter l'écran.
                AlterEgoAgent.AskResult.Success("Erreur : ${ex.message}")
            }

            progress.visibility = View.GONE

            when (result) {
                is AlterEgoAgent.AskResult.Success -> output.text = result.answer
                AlterEgoAgent.AskResult.MissingApiKey -> {
                    output.text = "Aucune clé API enregistrée — configure-la d'abord."
                    startActivity(Intent(this@MainActivity, ApiKeyActivity::class.java))
                }
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
