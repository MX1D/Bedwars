package net.mx1d.bedwars.listeners

import io.papermc.paper.chat.ChatRenderer
import io.papermc.paper.event.player.AsyncChatEvent
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.TextReplacementConfig
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import net.mx1d.bedwars.Bedwars
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import java.util.UUID

// messages stay inside a game. with more than one player per team they only reach the own team, unless they start with "!"
class ChatListener(private val plugin: Bedwars) : Listener {
    private class Channel(val readers: Set<UUID>, val format: String, val name: Component)

    @EventHandler(ignoreCancelled = true)
    fun onChat(event: AsyncChatEvent) {
        val isShout = PlainTextComponentSerializer.plainText().serialize(event.message()).startsWith("!")
        // chat runs on its own thread and games are not made for that, so the main thread has to look it up
        val channel = if (event.isAsynchronous) {
            plugin.server.scheduler.callSyncMethod(plugin) { channel(event.player, isShout) }.get()
        } else {
            channel(event.player, isShout)
        }

        event.viewers().removeIf { it is Player && it.uniqueId !in channel.readers }
        if (channel.format.isEmpty()) return
        if (isShout) {
            event.message(event.message().replaceText(TextReplacementConfig.builder().matchLiteral("!").replacement("").once().build()))
        }
        event.renderer(ChatRenderer.viewerUnaware { _, _, message ->
            plugin.messages.get(channel.format, "player" to channel.name, "message" to message)
        })
    }

    private fun channel(player: Player, isShout: Boolean): Channel {
        val game = plugin.games.of(player)
        if (game == null) {
            val outside = plugin.server.onlinePlayers.filter { plugin.games.of(it) == null }
            return Channel(outside.map { it.uniqueId }.toSet(), "", player.displayName())
        }

        val self = game.players[player.uniqueId]
        val isTeamChat = self != null && game.teamSize > 1 && !isShout && self.team.standing > 0
        val readers = if (isTeamChat) game.online(self.team) else game.world.players
        val format = when {
            self == null -> "chat.lobby"
            isTeamChat -> "chat.team"
            else -> "chat.all"
        }
        return Channel(readers.map { it.uniqueId }.toSet(), format, self?.let { game.nameOf(it) } ?: Component.text(player.name))
    }
}
