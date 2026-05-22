package org.andhole.android.data.runtime

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-process ring buffer of diagnostic events emitted by the DNS service and refresh engine,
 * surfaced by the Settings → Diagnostics screen so the user can see what the foreground service
 * is doing without `adb logcat`.
 *
 * Strictly in-memory: cleared on process death. Levels mirror Android log levels at a glance.
 */
object DiagnosticLog {

    enum class Level { INFO, WARN, ERROR }

    data class Entry(
        val timestampMs: Long,
        val level: Level,
        val tag: String,
        val message: String,
    )

    private const val MAX_ENTRIES = 200

    private val _events = MutableStateFlow<List<Entry>>(emptyList())
    val events: StateFlow<List<Entry>> = _events.asStateFlow()

    fun info(tag: String, message: String) = emit(Level.INFO, tag, message)
    fun warn(tag: String, message: String) = emit(Level.WARN, tag, message)
    fun error(tag: String, message: String) = emit(Level.ERROR, tag, message)

    fun clear() {
        _events.value = emptyList()
    }

    private fun emit(level: Level, tag: String, message: String) {
        val entry = Entry(
            timestampMs = System.currentTimeMillis(),
            level = level,
            tag = tag,
            message = message,
        )
        val current = _events.value
        val next = if (current.size >= MAX_ENTRIES) {
            (current.drop(current.size - MAX_ENTRIES + 1) + entry)
        } else {
            current + entry
        }
        _events.value = next
    }
}
