/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.util

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Snapshot of an actively running user-facing ADB subprocess.
 * Short-lived background polling and probes (e.g., `adb devices -l`, `getprop`, `start-server`,
 * `pm list`, `dumpsys`) are intentionally excluded to avoid flickering in the UI.
 */
data class ActiveAdbProcess(
    val id: Long,
    val label: String,
    val deviceLabel: String? = null,
    val command: String = "",
    val startedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Shared registry of active user-facing ADB subprocesses across all [AdbManager] instances so the
 * UI can show running operations and let the user request termination of the local ADB client.
 */
object AdbProcessTracker {
    private class TrackedHandle(
        val process: Process,
        val stoppedByUser: AtomicBoolean = AtomicBoolean(false),
    )

    private val nextId = AtomicLong(1L)
    private val handles = ConcurrentHashMap<Long, TrackedHandle>()

    private val _activeProcesses = MutableStateFlow<List<ActiveAdbProcess>>(emptyList())
    val activeProcesses: StateFlow<List<ActiveAdbProcess>> = _activeProcesses.asStateFlow()

    fun register(
        label: String,
        deviceLabel: String?,
        command: String,
        process: Process,
    ): Long {
        val id = nextId.getAndIncrement()
        handles[id] = TrackedHandle(process)
        val entry = ActiveAdbProcess(
            id = id,
            label = label,
            deviceLabel = deviceLabel,
            command = command,
        )
        _activeProcesses.update { it + entry }
        return id
    }

    fun unregister(id: Long) {
        handles.remove(id)
        _activeProcesses.update { list -> list.filterNot { it.id == id } }
    }

    fun wasStoppedByUser(id: Long): Boolean = handles[id]?.stoppedByUser?.get() == true

    /**
     * Forcibly terminates the local tracked subprocess with [id] if it is still alive.
     * Note: terminating the local ADB client may not roll back operations already running on the device.
     * Returns true if a live process was signaled.
     */
    fun stop(id: Long): Boolean {
        val handle = handles[id] ?: return false
        if (!handle.process.isAlive) return false
        handle.stoppedByUser.set(true)
        Logger.info("Stop requested for local ADB process #$id")
        handle.process.destroyForcibly()
        return true
    }

    /** Forcibly terminates all currently alive tracked local ADB subprocesses. */
    fun stopAll() {
        handles.keys.toList().forEach { stop(it) }
    }
}
