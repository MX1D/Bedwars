package net.mx1d.bedwars.gui

import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.game.Game
import net.mx1d.bedwars.utils.ItemBuilder
import org.bukkit.entity.Player

class TeamMenu(private val plugin: Bedwars, private val game: Game) : Menu(plugin.messages.get("lobby.team-title"), 1) {
    private val messages = plugin.messages

    override fun draw(player: Player) {
        game.arena.bases.keys.forEachIndexed { slot, color ->
            val picked = game.picks.filterValues { it == color }.keys
            val names = picked.mapNotNull { plugin.server.getPlayer(it)?.name }.map { messages.get("lobby.team-player", "player" to it) }
            val item = ItemBuilder(color.material("WOOL"))
                .name(messages.team(color))
                .lore(messages.lines(messages.counted("lobby.team-lore", game.teamSize), "players" to picked.size, "max" to game.teamSize) + names)
                .glow(player.uniqueId in picked)
            button(slot, item.build()) {
                if (!game.match.state.isLobby) return@button player.closeInventory()
                if (game.pick(player, color)) {
                    messages.send(player, "lobby.team-picked", "team" to messages.team(color))
                } else {
                    messages.send(player, "lobby.team-full")
                }
                redraw(player)
            }
        }
    }
}
