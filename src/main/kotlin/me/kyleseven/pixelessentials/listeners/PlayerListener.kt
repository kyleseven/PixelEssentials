package me.kyleseven.pixelessentials.listeners

import me.kyleseven.pixelessentials.PixelEssentials
import me.kyleseven.pixelessentials.database.models.Player
import me.kyleseven.pixelessentials.database.models.toStoredLocation
import me.kyleseven.pixelessentials.utils.mmd
import me.kyleseven.pixelessentials.utils.runDbTask
import me.kyleseven.pixelessentials.utils.runTask
import net.kyori.adventure.text.Component
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.PlayerDeathEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerRespawnEvent

class PlayerListener(private val plugin: PixelEssentials) : Listener {
    @EventHandler(priority = EventPriority.HIGHEST)
    fun onPlayerJoin(event: PlayerJoinEvent) {
        val player = event.player
        val uuid = player.uniqueId
        val ipAddress = player.address?.address?.hostAddress ?: "UNKNOWN"

        // Get custom join message (if enabled) and suppress default join message
        val joinMessage: Component? = if (plugin.configProvider.customJoinMessageEnabled) {
            mmd(plugin.configProvider.customJoinMessage.replace("{username}", player.name))
        } else {
            event.joinMessage()
        }
        event.joinMessage(null)

        plugin.playtimeTracker.startSession(uuid)
        plugin.afkManager.handlePlayerJoin(uuid)

        runDbTask(plugin) {
            val isNewPlayer = plugin.playerRepository.getPlayer(uuid) == null

            // Teleport them to spawn if they are a new player
            if (isNewPlayer) {
                plugin.spawnRepository.getSpawn()?.let { spawn ->
                    runTask(plugin) {
                        spawn.toLocation()?.let { player.teleport(it) }
                    }
                }
            }

            val currentTimestamp = (System.currentTimeMillis() / 1000)

            plugin.playerRepository.upsertPlayer(
                Player(
                    lastAccountName = player.name,
                    uuid = uuid.toString(),
                    ipAddress = ipAddress,
                    firstJoin = currentTimestamp,
                    lastSeen = currentTimestamp,
                    totalPlaytime = 0
                )
            )

            // Broadcast welcome message
            runTask(plugin) {
                if (isNewPlayer && plugin.configProvider.welcomeMessageEnabled) {
                    val welcomeMessage = plugin.configProvider.welcomeMessage.replace("{username}", player.name)
                    plugin.server.broadcast(mmd(welcomeMessage))
                }

                if (joinMessage != null) {
                    plugin.server.broadcast(joinMessage)
                }

                if (plugin.configProvider.motdShowOnJoin) {
                    player.sendMessage(plugin.motdBuilder.build(player))
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    fun onPlayerQuit(event: PlayerQuitEvent) {
        if (plugin.configProvider.customLeaveMessageEnabled) {
            event.quitMessage(mmd(plugin.configProvider.customLeaveMessage.replace("{username}", event.player.name)))
        }

        val uuid = event.player.uniqueId
        // End the session and read the location on the main thread
        val sessionTime = plugin.playtimeTracker.endSession(uuid)
        val lastLocation = event.player.location.toStoredLocation()

        runDbTask(plugin) {
            plugin.playerRepository.updateLastSeenAndPlaytime(uuid, sessionTime)

            plugin.playerRepository.upsertPlayerLastLocation(uuid, lastLocation)
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onPlayerDeath(event: PlayerDeathEvent) {
        if (event.isCancelled) return

        if (event.player.hasPermission("pixelessentials.back.ondeath")) {
            plugin.teleportManager.recordBackLocation(event.player, event.entity.location)
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    fun onPlayerRespawn(event: PlayerRespawnEvent) {
        // Leaving the End is also a respawn
        val died = event.respawnReason == PlayerRespawnEvent.RespawnReason.DEATH
        if (died && plugin.configProvider.backOnDeathNotificationEnabled && event.player.hasPermission("pixelessentials.back.ondeath")) {
            event.player.sendMessage(mmd("<gray>You can use <white>/back</white> to return to your death location.</gray>"))
        }

        if (!event.isBedSpawn && !event.isAnchorSpawn) {
            plugin.spawnRepository.getSpawn()?.toLocation()?.let { event.respawnLocation = it }
        }
    }
}