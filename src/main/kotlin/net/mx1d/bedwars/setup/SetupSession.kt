package net.mx1d.bedwars.setup

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.JoinConfiguration
import net.mx1d.bedwars.arena.ArenaDraft
import net.mx1d.bedwars.arena.BedPoint
import net.mx1d.bedwars.arena.Point
import net.mx1d.bedwars.arena.TeamColor
import net.mx1d.bedwars.managers.Messages
import net.mx1d.bedwars.utils.ItemBuilder
import net.mx1d.bedwars.utils.Keys
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.block.Block
import org.bukkit.block.data.type.Bed
import org.bukkit.entity.Display
import org.bukkit.entity.Player
import org.bukkit.entity.TextDisplay
import kotlin.math.roundToInt

enum class SetupTool(val icon: Material) {
    TEAM(Material.WHITE_WOOL),
    SPAWN(Material.ENDER_EYE),
    BED(Material.STICK),
    FORGE(Material.IRON_INGOT),
    SHOP(Material.WHEAT),
    UPGRADES(Material.BOOK),
    DIAMOND(Material.DIAMOND),
    EMERALD(Material.EMERALD),
    MENU(Material.NETHER_STAR);

    val id = name.lowercase()
}

// one admin working on one arena inside a copy of its map
class SetupSession(val draft: ArenaDraft, val world: World, private val messages: Messages) {
    var team = TeamColor.RED
        private set

    private val labels = mutableListOf<TextDisplay>()

    fun begin(player: Player) {
        player.gameMode = GameMode.CREATIVE
        player.allowFlight = true
        player.isFlying = true
        player.setPlayerTime(draft.time, false)
        giveTools(player)
        showLabels()
        messages.lines("setup.intro", "arena" to draft.name).forEach { player.sendMessage(it) }
    }

    fun select(player: Player, color: TeamColor) {
        team = color
        giveTools(player)
        messages.send(player, "setup.team", "team" to messages.team(color))
    }

    fun use(player: Player, tool: SetupTool, block: Block?) {
        val here = snapped(player.location)
        val base = draft.base(team)
        when (tool) {
            SetupTool.SPAWN -> {
                if (world.getHighestBlockAt(player.location).isEmpty) return messages.send(player, "setup.no-ground")
                base.spawn = here
            }
            SetupTool.FORGE -> base.forge = here
            SetupTool.SHOP -> base.shop = here
            SetupTool.UPGRADES -> base.upgrades = here
            SetupTool.BED -> base.bed = block?.let { bed(it) } ?: return messages.send(player, "setup.click-bed")
            SetupTool.DIAMOND -> toggle(draft.diamonds, here)
            SetupTool.EMERALD -> toggle(draft.emeralds, here)
            SetupTool.TEAM, SetupTool.MENU -> return
        }
        showLabels()
        messages.send(player, "setup.placed", "tool" to messages.get("setup.tools.${tool.id}"), "team" to messages.team(team))
    }

    fun setLobby(player: Player) {
        draft.lobby = snapped(player.location)
        showLabels()
    }

    fun setSpectator(player: Player) {
        draft.spectator = Point.of(player.location)
        showLabels()
    }

    fun nextTime(player: Player) {
        draft.time = TIMES.firstOrNull { it > draft.time } ?: TIMES.first()
        player.setPlayerTime(draft.time, false)
    }

    fun toggleSize(size: Int) {
        draft.teamSizes = if (size in draft.teamSizes) draft.teamSizes - size else (draft.teamSizes + size).sorted()
    }

    fun clearTeam() {
        draft.bases.remove(team)
        showLabels()
    }

    private fun giveTools(player: Player) {
        SetupTool.entries.forEachIndexed { slot, tool ->
            val icon = if (tool == SetupTool.TEAM) team.material("WOOL") else tool.icon
            player.inventory.setItem(
                slot,
                ItemBuilder(icon)
                    .name(messages.get("setup.tools.${tool.id}"))
                    .lore(messages.lines("setup.lore.${tool.id}"))
                    .tag(Keys.tool, tool.name)
                    .build()
            )
        }
    }

    // a second click at the same place takes the generator away again
    private fun toggle(points: MutableList<Point>, here: Point) {
        val near = points.find { it.distanceSquared(here.x, here.y, here.z) < 4 }
        if (near != null) points -= near else points += here
    }

    // middle of the block and a yaw in steps of 45, nobody stands perfectly straight
    private fun snapped(location: Location) = Point(
        location.blockX + 0.5,
        location.blockY.toDouble(),
        location.blockZ + 0.5,
        (location.yaw / 45f).roundToInt() * 45f
    )

    private fun bed(block: Block): BedPoint? {
        val data = block.blockData as? Bed ?: return null
        val foot = if (data.part == Bed.Part.FOOT) block else block.getRelative(data.facing.oppositeFace)
        return BedPoint(foot.x, foot.y, foot.z, data.facing)
    }

    private fun showLabels() {
        labels.forEach { it.remove() }
        labels.clear()
        for ((color, base) in draft.bases) {
            val name = messages.team(color)
            label(base.spawn, name, SetupTool.SPAWN)
            label(base.bed?.center, name, SetupTool.BED)
            label(base.forge, name, SetupTool.FORGE)
            label(base.shop, name, SetupTool.SHOP)
            label(base.upgrades, name, SetupTool.UPGRADES)
        }
        draft.diamonds.forEach { label(it, messages.get("setup.tools.diamond")) }
        draft.emeralds.forEach { label(it, messages.get("setup.tools.emerald")) }
        label(draft.lobby, messages.get("setup.menu.lobby"))
        label(draft.spectator, messages.get("setup.menu.spectator"))
    }

    private fun label(point: Point?, team: Component, tool: SetupTool) =
        label(point, Component.join(JoinConfiguration.newlines(), team, messages.get("setup.tools.${tool.id}")))

    private fun label(point: Point?, text: Component) {
        val location = point?.copy(y = point.y + 1.5, pitch = 0f)?.location(world) ?: return
        labels += world.spawn(location, TextDisplay::class.java) {
            it.text(text)
            it.billboard = Display.Billboard.CENTER
            it.isSeeThrough = true
            // labels must not end up in the saved map
            it.isPersistent = false
        }
    }

    companion object {
        // morning, noon, sunset and night
        private val TIMES = listOf(1000L, 6000L, 12600L, 18000L)
    }
}
