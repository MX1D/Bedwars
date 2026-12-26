package net.mx1d.bedwars.game

import org.bukkit.Sound
import org.bukkit.entity.Projectile

// the path a bridge egg leaves behind while it flies
class Bridge(private val game: Game, private val egg: Projectile, private val team: Team, private val length: Int) {
    private val start = egg.location

    fun tick(): Boolean {
        val location = egg.location
        val distance = location.distance(start)
        if (!egg.isValid || distance > length) {
            egg.remove()
            return false
        }
        // the first blocks would end up inside the player who threw it
        if (distance < 2.5) return true

        val below = location.block.getRelative(0, -2, 0)
        for (block in listOf(below, below.getRelative(1, 0, 0), below.getRelative(0, 0, 1))) {
            if (!block.isEmpty || !game.canBuild(block)) continue
            block.type = team.color.material("WOOL")
            game.placed.add(block)
            game.world.playSound(block.location, Sound.ENTITY_CHICKEN_EGG, 0.4f, 1.4f)
        }
        return true
    }
}
