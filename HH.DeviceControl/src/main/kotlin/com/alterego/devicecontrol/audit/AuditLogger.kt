package com.alterego.devicecontrol.audit

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.util.concurrent.locks.ReentrantLock

class AuditLogger(context: Context, fileName: String = "hh-audit.jsonl") {
    private val logFile = File(context.filesDir, fileName)
    private val lock = ReentrantLock()

    fun write(event: String, details: Map<String, Any?>) {
        val entry = JSONObject().apply {
            put("timestamp", Instant.now().toString())
            put("event", event)
            details.forEach { (key, value) -> put(key, value) }
        }
        lock.lock()
        try {
            logFile.appendText(entry.toString() + "\n")
        } finally {
            lock.unlock()
        }
    }
}
