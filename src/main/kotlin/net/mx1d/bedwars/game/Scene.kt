package net.mx1d.bedwars.game

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.JoinConfiguration
import net.mx1d.bedwars.arena.BedPoint
import net.mx1d.bedwars.arena.Point
import net.mx1d.bedwars.managers.Messages
import net.mx1d.bedwars.managers.Settings
import net.mx1d.bedwars.shop.Resource
import net.mx1d.bedwars.shop.Upgrade
import org.bukkit.Material
import org.bukkit.Tag
import org.bukkit.block.data.type.Bed
import org.bukkit.entity.Villager
import java.util.UUID

enum class Keeper { SHOP, UPGRADES }

// everything in the world that belongs to a running game: beds, shopkeepers and generators
class Scene(private val game: Game, private val settings: Settings, private val messages: Messages) {
    private class Forge(val team: Team, val iron: Generator, val gold: Generator, val emerald: Generator)
    private class PublicGenerator(val resource: Resource, val generator: Generator, val hologram: Hologram)

    private val world = game.world
    private val forges = mutableListOf<Forge>()
    private val generators = mutableListOf<PublicGenerator>()
    private val keepers = mutableMapOf<UUID, Keeper>()
    private val levels = mutableMapOf(Resource.DIAMOND to 1, Resource.EMERALD to 1)

    fun build() {
        for (base in game.arena.bases.values) {
            val team = game.match.teams.getValue(base.color)
            if (team.hasBed) placeBed(base.bed, team) else removeBed(base.bed)
            if (team.members.isEmpty() && !game.match.isPractice) continue

            keeper(base.shop, Keeper.SHOP, "keepers.shop")
            keeper(base.upgrades, Keeper.UPGRADES, "keepers.upgrades")
            if (team.members.isEmpty()) continue
            val forge = base.forge.location(world)
            forges += Forge(
                team,
                Generator(forge, Resource.IRON, 0.0, settings.ironLimit),
                Generator(forge, Resource.GOLD, 0.0, settings.goldLimit),
                Generator(forge, Resource.EMERALD, 0.0, settings.emeraldLimit)
            )
            updateForge(team)
        }
        for (point in game.arena.diamonds) {
            generator(point, Resource.DIAMOND, Material.DIAMOND_BLOCK, settings.diamondSeconds, settings.diamondLimit)
        }
        for (point in game.arena.emeralds) {
            generator(point, Resource.EMERALD, Material.EMERALD_BLOCK, settings.emeraldSeconds, settings.emeraldLimit)
        }
    }

    fun tick() {
        forges.forEach {
            it.iron.tick()
            it.gold.tick()
            it.emerald.tick()
        }
        generators.forEach { it.generator.tick() }
    }

    fun second() {
        for (generator in generators) {
            val key = "generators.${generator.resource.id}"
            val lines = messages.lines(key, "level" to roman(levels.getValue(generator.resource)), "seconds" to generator.generator.secondsLeft)
            generator.hologram.text(join(lines))
            generator.hologram.turn()
        }
    }

    fun updateForge(team: Team) {
        val speed = settings.forgeLevels.getOrElse(team.level(Upgrade.FORGE)) { settings.forgeLevels.last() }
        forges.filter { it.team == team }.forEach {
            it.iron.speed(speed.iron)
            it.gold.speed(speed.gold)
            it.emerald.speed(speed.emerald)
        }
    }

    fun raise(resource: Resource, level: Int) {
        levels[resource] = level
        val seconds = if (resource == Resource.DIAMOND) settings.diamondSeconds else settings.emeraldSeconds
        generators.filter { it.resource == resource }.forEach { it.generator.speed(seconds[level - 1].toDouble()) }
    }

    fun keeper(id: UUID) = keepers[id]

    fun removeBed(bed: BedPoint) {
        val foot = world.getBlockAt(bed.x, bed.y, bed.z)
        // somebody may have built where a broken bed stood
        listOf(foot, foot.getRelative(bed.facing)).filter { Tag.BEDS.isTagged(it.type) }.forEach { it.setType(Material.AIR, false) }
    }

    // the bed is always placed again so it has the color of its team no matter what the map uses
    private fun placeBed(bed: BedPoint, team: Team) {
        val data = team.color.material("BED").createBlockData() as Bed
        data.facing = bed.facing
        data.part = Bed.Part.FOOT
        world.getBlockAt(bed.x, bed.y, bed.z).setBlockData(data, false)
        data.part = Bed.Part.HEAD
        world.getBlockAt(bed.x + bed.facing.modX, bed.y, bed.z + bed.facing.modZ).setBlockData(data, false)
    }

    private fun keeper(point: Point, keeper: Keeper, name: String) {
        val villager = world.spawn(point.location(world), Villager::class.java) {
            it.setAI(false)
            it.isInvulnerable = true
            it.isSilent = true
            it.isPersistent = false
            it.isCollidable = false
            it.customName(messages.get(name))
            it.isCustomNameVisible = true
            it.profession = if (keeper == Keeper.SHOP) Villager.Profession.ARMORER else Villager.Profession.LIBRARIAN
        }
        keepers[villager.uniqueId] = keeper
    }

    private fun generator(point: Point, resource: Resource, block: Material, seconds: List<Int>, limit: Int) {
        val location = point.location(world)
        generators += PublicGenerator(resource, Generator(location, resource, seconds.first().toDouble(), limit), Hologram(location, block))
    }

    private fun join(lines: List<Component>) = Component.join(JoinConfiguration.newlines(), lines)

    private fun roman(level: Int) = "I".repeat(level)
}
