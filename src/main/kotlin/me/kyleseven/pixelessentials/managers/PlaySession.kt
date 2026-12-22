package me.kyleseven.pixelessentials.managers

/**
 * A player's playtime that hasn't been saved yet. The clock only runs while the player is active.
 *
 * Times are in milliseconds from any steadily increasing clock. Not thread safe.
 */
class PlaySession(now: Long) {
    // Null while paused
    private var activeSince: Long? = now
    private var unsavedMillis = 0L

    fun pause(now: Long) {
        collect(now)
        activeSince = null
    }

    fun resume(now: Long) {
        if (activeSince == null) activeSince = now
    }

    /**
     * Take the unsaved playtime in whole seconds. The leftover fraction is kept for the next call.
     */
    fun drainSeconds(now: Long): Long {
        collect(now)
        val seconds = unsavedMillis / 1000
        unsavedMillis %= 1000
        return seconds
    }

    private fun collect(now: Long) {
        val since = activeSince ?: return
        unsavedMillis += now - since
        activeSince = now
    }
}
