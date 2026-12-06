package com.meraki.financas.data.diagnostics

import android.content.Context
import com.meraki.financas.BuildConfig
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Grava localmente (100% offline, no armazenamento interno do app) apenas o stack trace
 * do último crash não tratado, permitindo diagnóstico em Ajustes sem precisar de cabo USB.
 */
class LocalCrashLogger(
    private val crashFile: File,
    private val versionName: String = BuildConfig.VERSION_NAME,
    private val versionCode: Int = BuildConfig.VERSION_CODE
) {
    constructor(context: Context) : this(
        crashFile = File(context.filesDir, CRASH_LOG_FILE_NAME),
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE
    )

    fun install() {
        synchronized(INSTALL_LOCK) {
            val current = Thread.getDefaultUncaughtExceptionHandler()
            if (current is MerakiUncaughtHandler) return
            Thread.setDefaultUncaughtExceptionHandler(MerakiUncaughtHandler(this, current))
        }
    }

    fun writeCrash(
        threadName: String,
        throwable: Throwable,
        timestampMillis: Long = System.currentTimeMillis()
    ) {
        runCatching {
            crashFile.parentFile?.mkdirs()
            val formatted = formatCrashReport(threadName, throwable, timestampMillis)
            val truncated = if (formatted.length > MAX_LOG_CHARS) {
                formatted.take(MAX_LOG_CHARS) + "\n... [truncated]"
            } else {
                formatted
            }
            crashFile.writeText(truncated, Charsets.UTF_8)
        }
    }

    fun readLastCrash(): String? = runCatching {
        if (!crashFile.exists()) return@runCatching null
        crashFile.readText(Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
    }.getOrNull()

    fun hasCrashLog(): Boolean = readLastCrash() != null

    fun clearLastCrash() {
        runCatching {
            if (crashFile.exists()) {
                crashFile.delete()
            }
        }
    }

    internal fun formatCrashReport(
        threadName: String,
        throwable: Throwable,
        timestampMillis: Long = System.currentTimeMillis()
    ): String {
        val timestampIso = DateTimeFormatter.ISO_INSTANT.format(
            Instant.ofEpochMilli(timestampMillis).atOffset(ZoneOffset.UTC)
        )
        val stackTraceWriter = StringWriter()
        throwable.printStackTrace(PrintWriter(stackTraceWriter))
        val cleanThread = threadName.ifBlank { "unknown" }

        return buildString {
            appendLine("=== Meraki Finance — Local Crash Report ===")
            appendLine("Timestamp (UTC): $timestampIso")
            appendLine("App Version: v$versionName ($versionCode)")
            appendLine("Thread: $cleanThread")
            appendLine("Exception: ${throwable::class.java.name}: ${throwable.message.orEmpty()}")
            appendLine()
            append(stackTraceWriter.toString().trimEnd())
        }
    }

    private class MerakiUncaughtHandler(
        private val logger: LocalCrashLogger,
        private val previousHandler: Thread.UncaughtExceptionHandler?
    ) : Thread.UncaughtExceptionHandler {
        override fun uncaughtException(thread: Thread, throwable: Throwable) {
            logger.writeCrash(threadName = thread.name, throwable = throwable)
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        const val CRASH_LOG_FILE_NAME = "meraki_last_crash.log"
        const val MAX_LOG_CHARS = 32 * 1024
        private val INSTALL_LOCK = Any()
    }
}
