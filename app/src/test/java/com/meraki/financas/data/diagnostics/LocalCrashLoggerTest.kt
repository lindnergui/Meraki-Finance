package com.meraki.financas.data.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class LocalCrashLoggerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `writeCrash persists formatted trace, overwrites older crash, and clears cleanly`() {
        val crashFile = File(tempFolder.root, LocalCrashLogger.CRASH_LOG_FILE_NAME)
        val logger = LocalCrashLogger(crashFile = crashFile, versionName = "1.0.0", versionCode = 6)

        assertNull(logger.readLastCrash())
        assertFalse(logger.hasCrashLog())

        logger.writeCrash(
            threadName = "main",
            throwable = IllegalStateException("First crash"),
            timestampMillis = 1_765_000_000_000L
        )
        val firstContent = logger.readLastCrash()!!
        assertTrue(logger.hasCrashLog())
        assertTrue(firstContent.contains("v1.0.0 (6)"))
        assertTrue(firstContent.contains("Thread: main"))
        assertTrue(firstContent.contains("IllegalStateException: First crash"))

        logger.writeCrash(
            threadName = "worker-1",
            throwable = IllegalArgumentException("Second crash"),
            timestampMillis = 1_765_000_060_000L
        )
        val secondContent = logger.readLastCrash()!!
        assertFalse(secondContent.contains("First crash"))
        assertTrue(secondContent.contains("IllegalArgumentException: Second crash"))
        assertTrue(secondContent.contains("Thread: worker-1"))

        logger.clearLastCrash()
        assertNull(logger.readLastCrash())
        assertFalse(logger.hasCrashLog())
    }

    @Test
    fun `writeCrash truncates oversized stack traces safely`() {
        val crashFile = File(tempFolder.root, "big_crash.log")
        val logger = LocalCrashLogger(crashFile = crashFile, versionName = "1.0.0", versionCode = 6)

        val hugeMessage = "X".repeat(LocalCrashLogger.MAX_LOG_CHARS + 2_048)
        logger.writeCrash("main", RuntimeException(hugeMessage))

        val saved = logger.readLastCrash()!!
        assertTrue(saved.endsWith("... [truncated]"))
        assertTrue(saved.length <= LocalCrashLogger.MAX_LOG_CHARS + 32)
    }

    @Test
    fun `install wraps previous handler idempotently and delegates uncaught exception`() {
        val originalHandler = Thread.getDefaultUncaughtExceptionHandler()
        try {
            val delegated = AtomicBoolean(false)
            Thread.setDefaultUncaughtExceptionHandler { _, _ ->
                delegated.set(true)
            }

            val crashFile = File(tempFolder.root, "uncaught.log")
            val logger = LocalCrashLogger(crashFile = crashFile, versionName = "1.0.0", versionCode = 6)
            logger.install()
            val installedHandler = Thread.getDefaultUncaughtExceptionHandler()
            logger.install()

            // Calling install() a second time must not double-wrap itself
            assertEquals(installedHandler, Thread.getDefaultUncaughtExceptionHandler())

            installedHandler!!.uncaughtException(
                Thread.currentThread(),
                IllegalArgumentException("Key \"1\" was already used")
            )

            assertTrue(delegated.get())
            val stored = logger.readLastCrash()!!
            assertTrue(stored.contains("Key \"1\" was already used"))
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(originalHandler)
        }
    }
}
