/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.util

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CancellationException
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
    fun `successful process returns output and exit code`() {
        val pb = shellCommand(if (isWindows) "Write-Output 'hello adb'" else "echo 'hello adb'")
            .redirectErrorStream(true)
        val res = adbManager.runProcessBlocking(pb, timeoutMs = 5_000L)
        assertFalse(res.timedOut)
        assertTrue(res.outputComplete)
        assertEquals(0, res.exitCode)
        assertEquals("hello adb", res.text.trim())
    }

    @Test
    fun `non-zero exit code is reported correctly`() {
        val pb = shellCommand(if (isWindows) "Write-Output 'boom'; exit 7" else "echo 'boom'; exit 7")
            .redirectErrorStream(true)
        val res = adbManager.runProcessBlocking(pb, timeoutMs = 5_000L)
        assertFalse(res.timedOut)
        assertTrue(res.outputComplete)
        assertEquals(7, res.exitCode)
        assertTrue(res.text.contains("boom"))
    }

    @Test
    fun `large stdout and stderr do not deadlock`() {
        val script = if (isWindows) {
            "1..3000 | ForEach-Object { Write-Output ('O' * 80); [Console]::Error.WriteLine('E' * 80) }"
        } else {
            "i=0; while [ \$i -lt 3000 ]; do printf '%080d\\n' \$i; printf '%080d\\n' \$i >&2; i=\$((i+1)); done"
        }
        val res = adbManager.runProcessBlocking(
            shellCommand(script).redirectErrorStream(true),
            timeoutMs = 15_000L,
        )
        assertFalse(res.timedOut)
        assertTrue(res.outputComplete)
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
    fun `callback exception does not stop output collection`() {
        val script = if (isWindows) {
            "1..5 | ForEach-Object { Write-Output \"line-\$_\"; }"
        } else {
            "for i in 1 2 3 4 5; do echo \"line-\$i\"; done"
        }
        val seen = mutableListOf<String>()
        val res = adbManager.runProcessBlocking(
            shellCommand(script).redirectErrorStream(true),
            timeoutMs = 5_000L,
        ) { line ->
            seen += line.trim()
            if (line.contains("line-2")) throw IllegalStateException("callback failure")
        }
        assertFalse(res.timedOut)
        assertTrue(res.outputComplete)
        assertEquals(0, res.exitCode)
        assertEquals(listOf("line-1", "line-2", "line-3", "line-4", "line-5"), seen)
        assertTrue(res.text.contains("line-5"))
    }

    @Test
    fun `process waiting for stdin EOF finishes because stdin is closed`() {
        val script = if (isWindows) {
            "\$data = [Console]::In.ReadToEnd(); Write-Output 'eof-ok'"
        } else {
            "cat >/dev/null; echo 'eof-ok'"
        }
        val res = adbManager.runProcessBlocking(
            shellCommand(script).redirectErrorStream(true),
            timeoutMs = 5_000L,
        )
        assertFalse(res.timedOut)
        assertTrue(res.outputComplete)
        assertEquals(0, res.exitCode)
        assertTrue(res.text.contains("eof-ok"))
    }

    @Test
    fun `cancellable runProcess propagates CancellationException and terminates subprocess`() = runBlocking {
        val script = if (isWindows) {
            "Write-Output \"PID:\$PID\"; Start-Sleep -Seconds 30"
        } else {
            "echo \"PID:\$\$\"; sleep 30"
        }
        val pidRef = java.util.concurrent.atomic.AtomicLong(-1L)
        var caughtCancellation = false
        val job = launch {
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
        val deadline = System.currentTimeMillis() + 5_000L
        while (pidRef.get() == -1L && System.currentTimeMillis() < deadline) {
            delay(50L)
        }
        val pid = pidRef.get()
        assertTrue(pid > 0L, "Expected subprocess to report its PID before cancellation")

        job.cancel()
        job.join()
        assertTrue(caughtCancellation)

        val exitDeadline = System.currentTimeMillis() + 3_000L
        var alive = ProcessHandle.of(pid).map { it.isAlive }.orElse(false) == true
        while (alive && System.currentTimeMillis() < exitDeadline) {
            delay(50L)
            alive = ProcessHandle.of(pid).map { it.isAlive }.orElse(false) == true
        }
        assertFalse(alive, "Expected subprocess PID $pid to be terminated after cancellation")
    }

    @Test
    fun `non-cancellable runProcess survives caller cancellation`() = runBlocking {
        val script = if (isWindows) {
            "Start-Sleep -Milliseconds 800; Write-Output 'finished'"
        } else {
            "sleep 0.8; echo 'finished'"
        }
        var result: AdbManager.ProcessResult? = null
        val job = launch {
            result = adbManager.runProcess(
                shellCommand(script).redirectErrorStream(true),
                timeoutMs = 10_000L,
                cancellable = false,
            )
        }
        delay(200L)
        job.cancel()
        job.join()
        assertTrue(result != null && !result!!.timedOut && result!!.exitCode == 0)
        assertTrue(result!!.text.contains("finished"))
    }

    @Test
    fun `deployBootScriptWith returns success when push and su succeed`() = runBlocking {
        var pushedFileExisted = false
        val res = adbManager.deployBootScriptWith(
            deviceId = "fake-device",
            remoteScriptPath = "/data/adb/service.d/test.sh",
            content = "#!/system/bin/sh\necho ok\n",
            runPush = { localPath, _ ->
                pushedFileExisted = File(localPath).exists()
                AdbManager.ProcessResult(exitCode = 0, bytes = ByteArray(0), timedOut = false)
            },
            runSu = { Result.success("") },
        )
        assertTrue(pushedFileExisted)
        assertTrue(res.isSuccess)
    }

    @Test
    fun `deployBootScriptWith returns failure when push fails`() = runBlocking {
        var suCalled = false
        val res = adbManager.deployBootScriptWith(
            deviceId = "fake-device",
            remoteScriptPath = "/data/adb/service.d/test.sh",
            content = "#!/system/bin/sh\necho ok\n",
            runPush = { _, _ ->
                AdbManager.ProcessResult(exitCode = 1, bytes = "permission denied".toByteArray(), timedOut = false)
            },
            runSu = {
                suCalled = true
                Result.success("")
            },
        )
        assertFalse(suCalled)
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()?.message?.contains("permission denied") == true)
    }

    @Test
    fun `deployBootScriptWith returns failure when push times out`() = runBlocking {
        var suCalled = false
        val res = adbManager.deployBootScriptWith(
            deviceId = "fake-device",
            remoteScriptPath = "/data/adb/service.d/test.sh",
            content = "#!/system/bin/sh\necho ok\n",
            runPush = { _, _ ->
                AdbManager.ProcessResult(exitCode = -1, bytes = "partial".toByteArray(), timedOut = true, outputComplete = false)
            },
            runSu = {
                suCalled = true
                Result.success("")
            },
        )
        assertFalse(suCalled)
        assertTrue(res.isFailure)
        val msg = res.exceptionOrNull()?.message.orEmpty()
        assertTrue(msg.contains("timed out"))
        assertTrue(msg.contains("partial"))
    }

    @Test
    fun `deployBootScriptWith returns failure when root install fails`() = runBlocking {
        val res = adbManager.deployBootScriptWith(
            deviceId = "fake-device",
            remoteScriptPath = "/data/adb/service.d/test.sh",
            content = "#!/system/bin/sh\necho ok\n",
            runPush = { _, _ ->
                AdbManager.ProcessResult(exitCode = 0, bytes = ByteArray(0), timedOut = false)
            },
            runSu = { Result.failure(Exception("chmod failed")) },
        )
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()?.message?.contains("chmod failed") == true)
    }
}
