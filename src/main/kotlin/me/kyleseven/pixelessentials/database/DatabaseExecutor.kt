package me.kyleseven.pixelessentials.database

import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.logging.Level
import java.util.logging.Logger

/**
 * Runs database tasks one at a time, in the order they were submitted.
 */
class DatabaseExecutor(private val logger: Logger) {
    private val executor = Executors.newSingleThreadExecutor { task ->
        Thread(task, "PixelEssentials-Database").apply { isDaemon = true }
    }

    fun execute(task: () -> Unit) {
        try {
            executor.execute {
                try {
                    task()
                } catch (e: Exception) {
                    logger.log(Level.SEVERE, "Database task failed:", e)
                }
            }
        } catch (_: RejectedExecutionException) {
            logger.warning("Skipped a database task because the database is shutting down.")
        }
    }

    /**
     * Stop accepting tasks and wait for the queued ones to finish.
     *
     * @return False if they didn't finish in time. The remaining tasks are dropped.
     */
    fun shutdown(timeoutSeconds: Long): Boolean {
        executor.shutdown()
        if (executor.awaitTermination(timeoutSeconds, TimeUnit.SECONDS)) return true

        val dropped = executor.shutdownNow().size
        logger.warning("Database tasks didn't finish within $timeoutSeconds seconds. Dropped $dropped queued tasks.")
        return false
    }
}
