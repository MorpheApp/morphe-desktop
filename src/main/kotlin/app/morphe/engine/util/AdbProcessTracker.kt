/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.util

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Snapshot of an actively running user-facing ADB subprocess. */
data class ActiveAdbProcess(
    val id: Long,
    val label: String,
    val deviceId: String? = null,
    val command: String = "",
    val startedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Shared registry of active ADB subprocesses across all [AdbManager] instances so the UI
 * can show running operations and let the user manually stop them.
 */
object AdbProcessTracker {
    private val nextId = AtomicLong(1L)
    private val handles = ConcurrentHashMap<Long, Process>()
    private val stoppedByUserIds = ConcurrentHashMap.newKeySet<Long>()

    private val _activeProcesses = MutableStateFlow<List<ActiveAdbProcess>>(emptyList())
    val activeProcesses: StateFlow<List<ActiveAdbProcess>> = _activeProcesses.asStateFlow()

    fun register(
        label: String,
        deviceId: String?,
        command: String,
        process: Process,
    ): Long {
        val id = nextId.getAndIncrement()
        handles[id] = process
        val entry = ActiveAdbProcess(
            id = id,
            label = label,
            deviceId = deviceId,
            command = command,
        )
        _activeProcesses.update { it + entry }
        return id
    }

    fun unregister(id: Long) {
        handles.remove(id)
        stoppedByUserIds.remove(id)
        _activeProcesses.update { list -> list.filterNot { it.id == id } }
    }

    fun wasStoppedByUser(id: Long): Boolean = id in stoppedByUserIds

    /** Forcibly terminates the tracked subprocess with [id]. Returns true if it was active. */
    fun stop(id: Long): Boolean {
        val process = handles[id] ?: return false
        stoppedByUserIds.add(id)
        Logger.info("Stopping ADB process #$id by user request")
        process.destroyForcibly()
        return true
    }

    /** Forcibly terminates all currently tracked ADB subprocesses. */
    fun stopAll() {
        val ids = handles.keys.toList()
        ids.forEach { stop(it) }
    }
}
