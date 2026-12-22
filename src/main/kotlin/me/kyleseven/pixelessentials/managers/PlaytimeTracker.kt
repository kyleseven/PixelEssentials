package me.kyleseven.pixelessentials.managers

import me.kyleseven.pixelessentials.PixelEssentials
import me.kyleseven.pixelessentials.utils.runDbTask
import me.kyleseven.pixelessentials.utils.runTask
import org.bukkit.Bukkit
import org.bukkit.scheduler.BukkitTask
import java.util.*

/**
 * Tracks online players' playtime. Must only be used from the main thread; only the saving happens elsewhere.
 */
class PlaytimeTracker(private val plugin: PixelEssentials) {
    private val sessions = HashMap<UUID, PlaySession>()

    // Seconds from failed saves, retried with the next save
    private val failedPlaytimes = HashMap<UUID, Long>()

    private val saveIntervalTicks = 6000L
    private var task: BukkitTask? = null

    /**
     * Initialize the playtime tracker
     */
    fun initialize() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, Runnable {
            savePlaytimes()
        }, saveIntervalTicks, saveIntervalTicks)
    }

    /**
     * Shutdown the playtime tracker, queueing a final save for all online players
     */
    fun shutdown() {
        task?.cancel()
        savePlaytimes()
        sessions.clear()
    }

    /**
     * Start tracking a player's session
     */
    fun startSession(uuid: UUID) {
        sessions[uuid] = PlaySession(now())
    }

    /**
     * Stop counting a player's playtime, e.g. while they are AFK
     */
    fun pauseSession(uuid: UUID) {
        sessions[uuid]?.pause(now())
    }

    /**
     * Continue counting a paused player's playtime
     */
    fun resumeSession(uuid: UUID) {
        sessions[uuid]?.resume(now())
    }

    /**
     * End a player's session
     *
     * @return The playtime in seconds that still has to be saved.
     */
    fun endSession(uuid: UUID): Long {
        return sessions.remove(uuid)?.drainSeconds(now()) ?: 0
    }

    private fun savePlaytimes() {
        val now = now()
        val playtimes = HashMap(failedPlaytimes)
        failedPlaytimes.clear()
        sessions.forEach { (uuid, session) ->
            val seconds = session.drainSeconds(now)
            if (seconds > 0) playtimes.merge(uuid, seconds, Long::plus)
        }
        if (playtimes.isEmpty()) return

        runDbTask(plugin) {
            try {
                plugin.playerRepository.addPlaytimes(playtimes)
            } catch (e: Exception) {
                runTask(plugin) {
                    playtimes.forEach { (uuid, seconds) -> failedPlaytimes.merge(uuid, seconds, Long::plus) }
                }
                throw e
            }
        }
    }

    // Not affected by system time changes
    private fun now(): Long {
        return System.nanoTime() / 1_000_000
    }
}
