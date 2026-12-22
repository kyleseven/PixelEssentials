package me.kyleseven.pixelessentials.utils

import me.kyleseven.pixelessentials.PixelEssentials
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.minimessage.MiniMessage
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import java.text.SimpleDateFormat
import java.time.Duration
import java.util.*

/**
 * Deserialize a string into a [Component] using MiniMessage.
 *
 * @param s The string to deserialize.
 * @param resolvers Resolvers for placeholders in the string, e.g. `Placeholder.component("player", name)`.
 * @return The deserialized [Component].
 */
fun mmd(s: String, vararg resolvers: TagResolver): Component {
    return MiniMessage.miniMessage().deserialize(s, *resolvers)
}

/**
 * Remove all MiniMessage tags from untrusted text.
 *
 * Removing a tag can join the text around it into a new one, e.g. `<<red>click:...>` becomes `<click:...>`,
 * so this repeats until there is nothing left to remove.
 *
 * @param s The string to strip.
 * @return The string without tags.
 */
fun stripAllTags(s: String): String {
    var current = s
    while (true) {
        val stripped = MiniMessage.miniMessage().stripTags(current)
        if (stripped == current) return current
        current = stripped
    }
}

/**
 * Serialize a [Component] into a string using MiniMessage.
 *
 * @param c The [Component] to serialize.
 * @return The serialized string.
 */
fun mms(c: Component): String {
    return MiniMessage.miniMessage().serialize(c)
}

/**
 * Get a player's display name if they are online, otherwise their last known name.
 *
 * @param uuid The player's UUID.
 * @return The player's name as a [Component].
 */
fun displayNameOf(uuid: UUID): Component {
    return Bukkit.getPlayer(uuid)?.displayName()
        ?: Component.text(Bukkit.getOfflinePlayer(uuid).name ?: "Unknown Player")
}

/**
 * Format a timestamp into a human-readable date string.
 *
 * @param format The format to use.
 * @param timestamp The timestamp to format.
 * @return The formatted date string.
 * @throws IllegalArgumentException If the format is invalid.
 */
fun formatDate(format: String, timestamp: Long): String {
    val dateFormat = SimpleDateFormat(format)
    dateFormat.timeZone = TimeZone.getDefault()
    return dateFormat.format(Date(timestamp))
}

/**
 * Format a duration into a human-readable string.
 *
 * @param milliseconds The duration in milliseconds.
 * @param maxUnits The maximum number of units to display.
 * @param useFullWords Whether to use full words for units.
 * @return The formatted duration string.
 */
fun formatDuration(milliseconds: Long, maxUnits: Int = Int.MAX_VALUE, useFullWords: Boolean = false): String {
    val duration = Duration.ofMillis(milliseconds)
    val days = duration.toDays()
    val hours = duration.toHours() % 24
    val minutes = duration.toMinutes() % 60
    val secs = duration.seconds % 60

    val parts = mutableListOf<String>()
    val pluralize = { value: Long, singular: String, plural: String -> if (value == 1L) singular else plural }

    if (days > 0) {
        parts.add(if (useFullWords) "$days ${pluralize(days, "day", "days")}" else "${days}d")
    }
    if (hours > 0) {
        parts.add(if (useFullWords) "$hours ${pluralize(hours, "hour", "hours")}" else "${hours}h")
    }
    if (minutes > 0) {
        parts.add(if (useFullWords) "$minutes ${pluralize(minutes, "minute", "minutes")}" else "${minutes}m")
    }
    if (secs > 0 || parts.isEmpty()) {
        parts.add(if (useFullWords) "$secs ${pluralize(secs, "second", "seconds")}" else "${secs}s")
    }

    return parts.take(maxUnits.coerceAtLeast(1)).joinToString(" ")
}

/**
 * Run a task asynchronously.
 *
 * @param plugin The plugin instance.
 * @param task The task to run.
 */
fun runTaskAsync(plugin: PixelEssentials, task: () -> Unit) {
    Bukkit.getScheduler().runTaskAsynchronously(plugin, Runnable(task))
}

/**
 * Run a task on the database thread. Tasks run one at a time, in the order they were submitted.
 * All database access after startup must go through here, except reads that a
 * repository serves from memory (spawn and warps). Don't do other slow work in the task, since it delays saves.
 *
 * @param plugin The plugin instance.
 * @param task The task to run.
 */
fun runDbTask(plugin: PixelEssentials, task: () -> Unit) {
    plugin.databaseManager.executor.execute(task)
}

/**
 * Look up a player by name, then run a task on the database thread.
 * The lookup may wait on a request to Mojang, so it is kept off both the main and database threads.
 *
 * @param plugin The plugin instance.
 * @param name The player's name.
 * @param task The task to run with the player.
 */
fun runDbTaskForPlayer(plugin: PixelEssentials, name: String, task: (OfflinePlayer) -> Unit) {
    runTaskAsync(plugin) {
        val offlinePlayer = Bukkit.getOfflinePlayer(name)
        runDbTask(plugin) { task(offlinePlayer) }
    }
}

/**
 * Run a task synchronously. Does nothing if the plugin is disabled, e.g. for database tasks finishing during shutdown.
 *
 * @param plugin The plugin instance.
 * @param task The task to run.
 */
fun runTask(plugin: PixelEssentials, task: () -> Unit) {
    if (!plugin.isEnabled) return
    Bukkit.getScheduler().runTask(plugin, Runnable(task))
}