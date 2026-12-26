package net.mx1d.bedwars.game

import net.kyori.adventure.text.Component
import net.mx1d.bedwars.managers.Messages
import net.mx1d.bedwars.managers.Settings
import net.mx1d.bedwars.shop.Price
import net.mx1d.bedwars.shop.Resource
import net.mx1d.bedwars.utils.fits
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack

// deaths, who gets them and what the killer earns
class Fights(private val game: Game, private val settings: Settings, private val messages: Messages) {
    private val log = CombatLog(settings.killCreditSeconds * 20)

    fun hit(victim: Player, attacker: Player) = log.hit(victim.uniqueId, attacker.uniqueId, game.ticks)

    fun die(player: Player, fell: Boolean) {
        val victim = game.players[player.uniqueId] ?: return
        val death = game.match.die(victim.id) ?: return
        settle(player, victim, killerOf(victim), death == Death.FINAL, fell)
        game.afterDeath(player, victim, death)
    }

    // leaving in the middle of a fight counts as dying in it
    fun quit(player: Player) {
        val victim = game.players[player.uniqueId] ?: return
        if (game.match.life(victim.id) != Life.ALIVE) return
        settle(player, victim, killerOf(victim) ?: return, !victim.team.hasBed, false)
    }

    private fun killerOf(victim: GamePlayer) =
        log.takeKiller(victim.id, game.ticks)?.let { game.players[it] }?.takeIf { it.team != victim.team }

    private fun settle(player: Player, victim: GamePlayer, killer: GamePlayer?, final: Boolean, fell: Boolean) {
        // whatever is on the cursor or in the crafting slots is loot as well
        player.closeInventory()
        victim.deaths++
        if (killer != null) {
            killer.kills++
            if (final) killer.finalKills++
        }

        val key = when {
            killer != null -> if (fell) "deaths.pushed" else "deaths.killed"
            else -> if (fell) "deaths.fell" else "deaths.died"
        }
        messages.send(
            game.world, key,
            "player" to game.nameOf(victim),
            "killer" to (killer?.let { game.nameOf(it) } ?: Component.empty()),
            "final" to if (final) messages.get("deaths.final") else Component.empty()
        )

        val winner = killer?.player?.takeIf { game.match.life(killer.id) == Life.ALIVE }
        if (winner != null) reward(winner, player) else if (!fell) drop(player)
        Loadout.loseLevels(victim)
    }

    private fun reward(killer: Player, victim: Player) {
        killer.playSound(killer.location, Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.8f, 1.2f)
        for ((resource, stacks) in loot(victim)) {
            messages.send(killer, "deaths.loot", "price" to messages.price(Price(stacks.sumOf { it.amount }, resource)))
            for (stack in stacks) {
                if (killer.inventory.fits(stack)) killer.inventory.addItem(stack) else killer.world.dropItem(killer.location, stack)
            }
        }
    }

    private fun drop(victim: Player) {
        loot(victim).values.flatten().forEach { victim.world.dropItemNaturally(victim.location, it) }
    }

    private fun loot(victim: Player): Map<Resource, List<ItemStack>> {
        val stacks = victim.inventory.contents.filterNotNull().map { it.clone() }
        val loot = Resource.entries.associateWith { resource -> stacks.filter { it.type == resource.material } }.filterValues { it.isNotEmpty() }
        loot.keys.forEach { victim.inventory.remove(it.material) }
        return loot
    }
}
