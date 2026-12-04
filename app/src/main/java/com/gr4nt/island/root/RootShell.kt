package com.gr4nt.island.root

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * One long-lived `su` process. Commands are serialised on a single thread so the root
 * manager sees a single session instead of a new su request (and toast) per command.
 */
object RootShell {
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "island-root").apply { isDaemon = true } }
    private var process: Process? = null
    private var writer: OutputStreamWriter? = null
    private var reader: BufferedReader? = null
    private var counter = 0

    /** null = not checked yet. */
    @Volatile var available: Boolean? = null
        private set

    /** Runs [cmd] as root and returns its output, or null if root is unavailable or it timed out. */
    fun run(cmd: String, timeoutMs: Long = 5_000): String? {
        if (available == false) return null
        val future = executor.submit<String?> { runLocked(cmd) }
        return try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (e: Exception) {
            future.cancel(true)
            close()
            null
        }
    }

    /** Asks for root (may show the root manager's prompt). Blocking: call off the main thread. */
    fun check(): Boolean {
        available = null
        val ok = run("id -u", timeoutMs = 20_000)?.trim() == "0"
        available = ok
        return ok
    }

    private fun runLocked(cmd: String): String? {
        if (process == null && !open()) return null
        val marker = "__ISLAND_END_${counter++}__"
        return try {
            val w = writer!!
            w.write("$cmd\necho $marker\n")
            w.flush()
            val out = StringBuilder()
            while (true) {
                val line = reader!!.readLine() ?: run { close(); return null }
                if (line == marker) break
                out.append(line).append('\n')
            }
            out.toString()
        } catch (e: Exception) {
            close()
            null
        }
    }

    private fun open(): Boolean = try {
        val p = ProcessBuilder("su").redirectErrorStream(true).start()
        process = p
        writer = OutputStreamWriter(p.outputStream)
        reader = BufferedReader(InputStreamReader(p.inputStream))
        true
    } catch (e: Exception) {
        available = false
        false
    }

    private fun close() {
        try { process?.destroy() } catch (_: Exception) {}
        process = null; writer = null; reader = null
    }
}
