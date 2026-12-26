package net.mx1d.bedwars.listeners

import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.game.GameState
import org.bukkit.entity.Entity
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.entity.TNTPrimed
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.PlayerDeathEvent

class FightListener(private val plugin: Bedwars) : Listener {

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onDamage(event: EntityDamageEvent) {
        val victim = event.entity
        val game = plugin.games.at(victim.world) ?: return
        if (victim !is Player) {
            // shopkeepers and decoration, projectiles can still be hit back
            if (victim !is Projectile) event.isCancelled = true
            return
        }

        if (game.match.state != GameState.PLAYING || !game.isAlive(victim) || game.isProtected(victim)) {
            event.isCancelled = true
            return
        }

        val attacker = (event as? EntityDamageByEntityEvent)?.let { source(it.damager) }
        if (attacker != null) {
            if (attacker == victim) {
                event.damage *= game.settings.ownExplosionDamage
            } else {
                if (!game.isAlive(attacker) || game.match.teamOf(attacker.uniqueId) == game.match.teamOf(victim.uniqueId)) {
                    event.isCancelled = true
                    return
                }
                game.players[attacker.uniqueId]?.protectedUntil = 0
                game.fights.hit(victim, attacker)
            }
        }

        // players never really die, that would show them the respawn screen
        if (event.finalDamage >= victim.health) {
            event.isCancelled = true
            game.fights.die(victim, event.cause == EntityDamageEvent.DamageCause.VOID)
        }
    }

    // only reached when something kills without damage
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onDeath(event: PlayerDeathEvent) {
        // dying on the way in or out would lose the snapshot together with the inventory
        if (!plugin.snapshots.has(event.player)) return
        event.isCancelled = true
        plugin.games.of(event.player)?.fights?.die(event.player, false)
    }

    private fun source(damager: Entity): Player? = when (damager) {
        is Player -> damager
        is Projectile -> damager.shooter as? Player
        is TNTPrimed -> damager.source as? Player
        else -> null
    }
}
