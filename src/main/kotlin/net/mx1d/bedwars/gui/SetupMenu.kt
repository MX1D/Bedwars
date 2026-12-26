package net.mx1d.bedwars.gui

import net.kyori.adventure.text.Component
import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.arena.ArenaDraft
import net.mx1d.bedwars.arena.Problem
import net.mx1d.bedwars.setup.SetupSession
import net.mx1d.bedwars.utils.ItemBuilder
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

class SetupMenu(private val plugin: Bedwars, private val session: SetupSession) :
    Menu(plugin.messages.get("setup.menu.title", "arena" to session.draft.name), 4) {
    private val messages = plugin.messages
    private val draft = session.draft

    override fun draw(player: Player) {
        button(10, icon(Material.OAK_SIGN, "lobby", draft.lobby != null)) {
            session.setLobby(player)
            redraw(player)
        }
        button(11, icon(Material.ENDER_EYE, "spectator", draft.spectator != null)) {
            session.setSpectator(player)
            redraw(player)
        }
        button(12, icon(Material.PLAYER_HEAD, "min-players", false, "count" to draft.minPlayers)) { click ->
            draft.minPlayers = (draft.minPlayers + if (click.isRightClick) -1 else 1).coerceIn(2, 32)
            redraw(player)
        }
        for (size in 1..ArenaDraft.MAX_TEAM_SIZE) {
            val isOn = size in draft.teamSizes
            button(12 + size, icon(if (isOn) Material.LIME_DYE else Material.GRAY_DYE, "size", isOn, "mode" to messages.mode(size))) {
                session.toggleSize(size)
                redraw(player)
            }
        }

        button(20, checklist())
        button(21, icon(Material.CLOCK, "time", false, "time" to draft.time)) {
            session.nextTime(player)
            redraw(player)
        }
        button(22, icon(Material.SHEARS, "clear-team", false, "team" to messages.team(session.team))) {
            session.clearTeam()
            redraw(player)
        }
        button(23, if (draft.enabled) icon(Material.LIME_CONCRETE, "enabled", false) else icon(Material.RED_CONCRETE, "disabled", false)) {
            draft.enabled = !draft.enabled
            redraw(player)
        }
        button(24, icon(Material.EMERALD_BLOCK, "save", false)) { plugin.setups.finish(player, save = true) }
        button(25, icon(Material.BARRIER, "discard", false)) { click ->
            if (click.isShiftClick) plugin.setups.finish(player, save = false) else messages.send(player, "setup.confirm-discard")
        }
    }

    private fun checklist(): ItemStack {
        val problems = draft.problems()
        val lore = if (problems.isEmpty()) listOf(messages.get("setup.complete")) else problems.map { line(it) }
        return ItemBuilder(Material.WRITABLE_BOOK).name(messages.get("setup.menu.checklist")).lore(lore).glow(problems.isEmpty()).build()
    }

    private fun line(problem: Problem): Component {
        val missing = messages.get("setup.missing.${problem.key}")
        val team = problem.team ?: return missing
        return messages.get("setup.missing-for-team", "team" to messages.team(team), "missing" to missing)
    }

    private fun icon(material: Material, key: String, glow: Boolean, vararg values: Pair<String, Any>) =
        ItemBuilder(material).name(messages.get("setup.menu.$key", *values)).lore(messages.lines("setup.menu.$key-lore")).glow(glow).build()
}
