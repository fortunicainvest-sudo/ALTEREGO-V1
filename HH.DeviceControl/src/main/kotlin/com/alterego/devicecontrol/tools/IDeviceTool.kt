package com.alterego.devicecontrol.tools

import com.alterego.devicecontrol.ToolDescriptor
import com.alterego.devicecontrol.ToolResult

interface IDeviceTool {
    val descriptor: ToolDescriptor
    suspend fun execute(args: Map<String, Any?>): ToolResult
}
