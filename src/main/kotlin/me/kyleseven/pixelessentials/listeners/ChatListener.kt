package me.kyleseven.pixelessentials.listeners

import io.papermc.paper.chat.ChatRenderer
import io.papermc.paper.event.player.AsyncChatEvent
import me.kyleseven.pixelessentials.PixelEssentials
import me.kyleseven.pixelessentials.utils.mmd
import me.kyleseven.pixelessentials.utils.stripAllTags
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextReplacementConfig
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.event.HoverEvent
import net.kyori.adventure.text.format.TextDecoration
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import java.util.regex.Pattern

class ChatListener(private val plugin: PixelEssentials) : Listener, ChatRenderer.ViewerUnaware {
    private val urlPattern = Pattern.compile(
        "(?i)\\b((?:https?|ftp)://[-a-zA-Z0-9+&@#/%?=~_|!:,.;]*[-a-zA-Z0-9+&@#/%=~_|])",
        Pattern.CASE_INSENSITIVE
    )
    private val urlReplacement = TextReplacementConfig.builder()
        .match(urlPattern)
        .replacement { match, builder ->
            builder.clickEvent(ClickEvent.openUrl(match.group()))
                .hoverEvent(HoverEvent.showText(Component.text("Click to open URL")))
                .decorate(TextDecoration.UNDERLINED)
        }
        .build()

    @EventHandler
    fun onChat(event: AsyncChatEvent) {
        if (!plugin.configProvider.customChatEnabled) return

        event.renderer(ChatRenderer.viewerUnaware(this))
    }

    override fun render(source: Player, sourceDisplayName: Component, message: Component): Component {
        val format = plugin.configProvider.customChatFormat

        val prefix = plugin.vaultChat.getPlayerPrefix(source)
        val suffix = plugin.vaultChat.getPlayerSuffix(source)
        val username = source.name
        val rawMessage = LegacyComponentSerializer.legacySection().serialize(message)

        // Insert the message as a component, so it is never parsed as part of the format
        val formattedMessage = format.replace("{prefix}", prefix)
            .replace("{suffix}", suffix)
            .replace("{username}", username)
            .replace("{message}", "<message>")

        return mmd(formattedMessage, Placeholder.component("message", processMessage(source, rawMessage)))
    }

    private fun processMessage(player: Player, rawMessage: String): Component {
        val message = if (player.hasPermission("pixelessentials.chat.minimessage")) {
            mmd(rawMessage)
        } else {
            Component.text(stripAllTags(rawMessage))
        }

        // Add links after parsing, so their markup can't complete a tag in the message
        return if (player.hasPermission("pixelessentials.chat.url")) {
            message.replaceText(urlReplacement)
        } else {
            message
        }
    }
}
