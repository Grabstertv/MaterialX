package com.grabsterstudios.materialx.data

import com.grabsterstudios.materialx.network.XApiClient
import java.io.File

/**
 * What a problem report can draw on (D38), kept in memory only: recent calls to X with their
 * timings and errors, the last few responses per operation, WebView console errors, and the last
 * crash (on disk, so it survives the restart after it). Nothing leaves the phone unless the person
 * builds a report and shares it.
 */
class Diagnostics(dir: File) {
    data class Call(val at: Long, val method: String, val op: String, val code: Int, val ms: Long, val error: String?)

    private val calls = ArrayDeque<Call>()
    private val bodies = LinkedHashMap<String, ArrayDeque<String>>()
    private val console = ArrayDeque<String>()
    private val crashFile = File(dir, "diag/last-crash.txt")

    @Synchronized fun record(c: XApiClient.ApiCall) {
        calls.addLast(Call(System.currentTimeMillis(), c.method, c.op, c.code, c.ms, c.error))
        while (calls.size > MAX_CALLS) calls.removeFirst()
        val body = c.body ?: return
        if (body.length > MAX_BODY) return
        val q = bodies.getOrPut(c.op) { ArrayDeque() }
        q.addLast(body)
        while (q.size > BODIES_PER_OP) q.removeFirst()
        // Oldest operations go first once there are many.
        while (bodies.size > MAX_OPS) bodies.remove(bodies.keys.first())
    }

    @Synchronized fun recentCalls(): List<Call> = calls.toList()

    /** The latest responses, newest last, per operation. */
    @Synchronized fun recentBodies(): Map<String, List<String>> = bodies.mapValues { it.value.toList() }

    @Synchronized fun console(message: String) {
        console.addLast(message.take(500))
        while (console.size > MAX_CONSOLE) console.removeFirst()
    }

    @Synchronized fun consoleErrors(): List<String> = console.toList()

    /** Keeps [e] for the next report, then lets the app crash as it normally would. */
    fun installCrashHandler(state: () -> String) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching {
                crashFile.parentFile?.mkdirs()
                crashFile.writeText(
                    buildString {
                        appendLine("time=${System.currentTimeMillis()}")
                        appendLine("thread=${thread.name}")
                        appendLine(runCatching(state).getOrDefault("state=?"))
                        appendLine(e.stackTraceToString())
                    },
                )
            }
            previous?.uncaughtException(thread, e)
        }
    }

    fun lastCrash(): String? = runCatching { crashFile.takeIf { it.exists() }?.readText() }.getOrNull()

    fun clearCrash() { runCatching { crashFile.delete() } }

    private companion object {
        const val MAX_CALLS = 200
        const val BODIES_PER_OP = 3
        const val MAX_OPS = 20
        const val MAX_BODY = 1_500_000
        const val MAX_CONSOLE = 100
    }
}
