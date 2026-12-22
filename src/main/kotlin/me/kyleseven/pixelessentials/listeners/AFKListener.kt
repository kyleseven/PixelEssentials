package me.kyleseven.pixelessentials.listeners

import io.papermc.paper.event.player.AsyncChatEvent
import me.kyleseven.pixelessentials.PixelEssentials
import me.kyleseven.pixelessentials.utils.runTask
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.player.PlayerCommandPreprocessEvent
import org.bukkit.event.player.PlayerInputEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerMoveEvent
import org.bukkit.event.player.PlayerQuitEvent

class AFKListener(private val plugin: PixelEssentials) : Listener {
    @EventHandler
    fun onPlayerMove(event: PlayerMoveEvent) {
        // Ignore being pushed, e.g. by water or pistons
        val walked = event.hasChangedBlock() && isPressingMovementKey(event.player)
        // Don't let a small mouse movement cancel /afk right away
        val turned = event.hasChangedOrientation() && !plugin.afkManager.isNewlyAfk(event.player)
        if (walked || turned) {
            plugin.afkManager.updateActivity(event.player)
        }
    }

    // Covers steering vehicles
    @EventHandler
    fun onPlayerInput(event: PlayerInputEvent) {
        plugin.afkManager.updateActivity(event.player)
    }

    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        val player = event.whoClicked as? Player ?: return
        plugin.afkManager.updateActivity(player)
    }

    @EventHandler
    fun onPlayerInteract(event: PlayerInteractEvent) {
        // Ignore pressure plates
        if (event.action == Action.PHYSICAL) return

        plugin.afkManager.updateActivity(event.player)
    }

    @EventHandler
    fun onPlayerCommand(event: PlayerCommandPreprocessEvent) {
        if (!event.message.startsWith("/afk")) {
            plugin.afkManager.updateActivity(event.player)
        }
    }

    @EventHandler
    fun onPlayerChat(event: AsyncChatEvent) {
        // Chat is async, update AFK status on the main thread
        runTask(plugin) {
            if (event.player.isOnline) {
                plugin.afkManager.updateActivity(event.player)
            }
        }
    }

    @EventHandler
    fun onPlayerQuit(event: PlayerQuitEvent) {
        plugin.afkManager.removePlayer(event.player.uniqueId)
    }

    private fun isPressingMovementKey(player: Player): Boolean {
        val input = player.currentInput
        return input.isForward || input.isBackward || input.isLeft || input.isRight || input.isJump
    }
}