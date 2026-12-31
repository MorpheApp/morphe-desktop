/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.util

import java.util.concurrent.atomic.AtomicLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class AdbManagerProcessTest {
    private val adbManager = AdbManager()
    private val isWindows = System.getProperty("os.name").lowercase().contains("windows")

    private fun shellCommand(script: String): ProcessBuilder =
        if (isWindows) {
            ProcessBuilder("powershell", "-NoProfile", "-Command", script)
        } else {
            ProcessBuilder("sh", "-c", script)
        }

    @Test
    fun `large stdout and stderr do not deadlock`() {
        val script = if (isWindows) {
            "1..3000 | ForEach-Object { Write-Output ('O' * 80); [Console]::Error.WriteLine('E' * 80) }"
        } else {
            $$"i=0; while [ $i -lt 3000 ]; do printf '%080d\\n' $i; printf '%080d\\n' $i >&2; i=$((i+1)); done"
        }
        val res = adbManager.runProcessBlocking(
            shellCommand(script).redirectErrorStream(true),
            timeoutMs = 15_000L,
        )
        assertFalse(res.timedOut)
        assertEquals(0, res.exitCode)
        assertTrue(res.bytes.size > 200_000)
    }

    @Test
    fun `timeout terminates process and preserves partial output`() {
        val script = if (isWindows) {
            "Write-Output 'before-sleep'; Start-Sleep -Seconds 30; Write-Output 'after-sleep'"
        } else {
            "echo 'before-sleep'; sleep 30; echo 'after-sleep'"
        }
        val res = adbManager.runProcessBlocking(
            shellCommand(script).redirectErrorStream(true),
            timeoutMs = 1_500L,
        )
        assertTrue(res.timedOut)
        assertEquals(-1, res.exitCode)
        assertTrue(res.text.contains("before-sleep"), "Expected partial output to be preserved, got: ${res.text}")
        assertFalse(res.text.contains("after-sleep"))
    }

    @Test
    fun `cancellable runProcess propagates CancellationException and terminates subprocess`() = runBlocking {
        val script = if (isWindows) {
            $$"Write-Output ('PID:' + $PID); Start-Sleep -Seconds 30"
        } else {
            "echo PID:$$; exec sleep 30"
        }
        val pidRef = AtomicLong(-1L)
        var caughtCancellation = false
        val job = launch(Dispatchers.IO) {
            try {
                adbManager.runProcess(
                    shellCommand(script).redirectErrorStream(true),
                    timeoutMs = 30_000L,
                    cancellable = true,
                ) { line ->
                    val parsed = line.trim().removePrefix("PID:").toLongOrNull()
                    if (parsed != null) pidRef.set(parsed)
                }
            } catch (_: CancellationException) {
                caughtCancellation = true
            }
        }
        try {
            val deadline = System.currentTimeMillis() + 10_000L
            while (pidRef.get() == -1L && System.currentTimeMillis() < deadline) {
                delay(50.milliseconds)
            }
            val pid = pidRef.get()
            assertTrue(pid > 0L, "Expected subprocess to report its PID before cancellation")

            job.cancel()
            job.join()
            assertTrue(caughtCancellation)

            val exitDeadline = System.currentTimeMillis() + 3_000L
            var alive = ProcessHandle.of(pid).map { it.isAlive }.orElse(false) == true
            while (alive && System.currentTimeMillis() < exitDeadline) {
                delay(50.milliseconds)
                alive = ProcessHandle.of(pid).map { it.isAlive }.orElse(false) == true
            }
            assertFalse(alive, "Expected subprocess PID $pid to be terminated after cancellation")
        } finally {
            job.cancel()
        }
    }

    @Test
    fun `non-cancellable runProcess survives caller cancellation`() = runBlocking {
        val script = if (isWindows) {
            "Start-Sleep -Milliseconds 800; Write-Output 'finished'"
        } else {
            "sleep 0.8; echo 'finished'"
        }
        var result: AdbManager.ProcessResult? = null
        val job = launch(Dispatchers.IO) {
            result = adbManager.runProcess(
                shellCommand(script).redirectErrorStream(true),
                timeoutMs = 10_000L,
                cancellable = false,
            )
        }
        delay(200.milliseconds)
        job.cancel()
        job.join()
        assertTrue(result != null && !result.timedOut && result.exitCode == 0)
        assertTrue(result.text.contains("finished"))
    }
}
