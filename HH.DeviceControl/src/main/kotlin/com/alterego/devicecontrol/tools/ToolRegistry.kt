package com.alterego.devicecontrol.tools

import com.alterego.devicecontrol.ToolDescriptor
import com.alterego.devicecontrol.ToolResult
import kotlinx.coroutines.CancellationException

class ToolRegistry {
    private val tools = mutableMapOf<String, IDeviceTool>()

    fun register(tool: IDeviceTool) {
        tools[tool.descriptor.name.lowercase()] = tool
    }

    fun getTools(): List<ToolDescriptor> = tools.values.map { it.descriptor }

    fun find(name: String): ToolDescriptor? = tools[name.lowercase()]?.descriptor

    suspend fun execute(name: String, args: Map<String, Any?>): ToolResult {
        val tool = tools[name.lowercase()] ?: return ToolResult(false, "Outil inconnu : $name")
        return try {
            tool.execute(args)
        } catch (ex: CancellationException) {
            throw ex // Laisser l'annulation de coroutine se propager normalement.
        } catch (ex: Exception) {
            // Une exception d'outil ne doit jamais faire planter le service d'accessibilité.
            ToolResult(false, "Erreur interne dans l'outil '$name' : ${ex.message}")
        }
    }
}
