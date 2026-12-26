package net.mx1d.bedwars.gui

import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.arena.TeamColor
import net.mx1d.bedwars.setup.SetupSession
import net.mx1d.bedwars.utils.ItemBuilder
import org.bukkit.entity.Player

class SetupTeamMenu(plugin: Bedwars, private val session: SetupSession) : Menu(plugin.messages.get("setup.tools.team"), 1) {
    private val messages = plugin.messages

    override fun draw(player: Player) {
        val problems = session.draft.problems()
        TeamColor.entries.forEachIndexed { slot, color ->
            val missing = problems.filter { it.team == color }
            val lore = when {
                session.draft.bases[color]?.isEmpty != false -> listOf(messages.get("setup.unused"))
                missing.isEmpty() -> listOf(messages.get("setup.complete"))
                else -> missing.map { messages.get("setup.missing.${it.key}") }
            }
            val item = ItemBuilder(color.material("WOOL")).name(messages.team(color)).lore(lore).glow(color == session.team)
            button(slot, item.build()) {
                session.select(player, color)
                player.closeInventory()
            }
        }
    }
}
