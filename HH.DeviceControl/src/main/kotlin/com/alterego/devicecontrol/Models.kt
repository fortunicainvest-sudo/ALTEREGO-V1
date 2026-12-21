package com.alterego.devicecontrol

/** Miroir du HH.Core C# : catégories de capacité qu'un outil déclare utiliser. */
enum class Permission { ScreenObservation, TapControl, TextInput, AppLaunch, Navigation }

/** Miroir du HH.Core C# : ReadOnly/Reversible passent sans confirmation, Sensitive/Destructive
 *  déclenchent toujours ActionGuard avant exécution. */
enum class RiskLevel { ReadOnly, Reversible, Sensitive, Destructive }

data class ToolDescriptor(
    val name: String,
    val description: String,
    val permissions: List<Permission>,
    val risk: RiskLevel,
)

data class ToolResult(
    val success: Boolean,
    val message: String,
    val data: Any? = null,
)
