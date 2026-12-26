package net.mx1d.bedwars.gui

import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.arena.Arena
import net.mx1d.bedwars.arena.ArenaDraft
import net.mx1d.bedwars.arena.TeamColor
import net.mx1d.bedwars.game.Game
import net.mx1d.bedwars.utils.ItemBuilder
import org.bukkit.Material
import org.bukkit.entity.Player

class PlayMenu(private val plugin: Bedwars) : Menu(plugin.messages.get("play.title"), 5) {
    private val messages = plugin.messages
    private var teamSize = 1

    override fun draw(player: Player) {
        val arenas = plugin.arenas.arenas.values
        for (size in 1..ArenaDraft.MAX_TEAM_SIZE) {
            val item = ItemBuilder(TeamColor.entries[size - 1].material("BED"))
                .amount(size)
                .name(messages.mode(size))
                .lore(messages.lines("play.mode-lore", "players" to playing { it.teamSize == size }, "arenas" to arenas.count { size in it.teamSizes }))
                .glow(size == teamSize)
            button(8 + size * 2, item.build()) {
                teamSize = size
                redraw(player)
            }
        }

        val choices = arenas.filter { teamSize in it.teamSizes }.sortedBy { it.name }
        choices.take(8).forEachIndexed { index, arena ->
            val item = ItemBuilder(Material.FILLED_MAP).hideStats()
                .name(messages.get("play.arena", "arena" to arena.name))
                .lore(messages.lines("play.arena-lore", "players" to playing { it.arena.id == arena.id }, "teams" to arena.bases.size, "mode" to messages.mode(teamSize)))
            button(27 + index, item.build()) { join(player, arena) }
        }
        val random = ItemBuilder(Material.ENDER_PEARL).name(messages.get("play.random")).lore(messages.lines("play.random-lore"))
        button(35, random.build()) { join(player, null) }
    }

    private fun join(player: Player, arena: Arena?) {
        player.closeInventory()
        plugin.games.join(player, teamSize, arena)
    }

    private fun playing(filter: (Game) -> Boolean) = plugin.games.games.filter(filter).sumOf { it.world.playerCount }
}
