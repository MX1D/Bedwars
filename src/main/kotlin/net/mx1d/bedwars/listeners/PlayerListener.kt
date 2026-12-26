package net.mx1d.bedwars.listeners

import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.utils.Keys
import net.mx1d.bedwars.utils.tag
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityPickupItemEvent
import org.bukkit.event.entity.FoodLevelChangeEvent
import org.bukkit.event.player.PlayerDropItemEvent
import org.bukkit.event.player.PlayerItemConsumeEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerPickupArrowEvent
import org.bukkit.event.player.PlayerPortalEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.event.player.PlayerTeleportEvent
import org.bukkit.inventory.ItemStack

class PlayerListener(private val plugin: Bedwars) : Listener {

    // also brings back players whose server crashed while they were in a game
    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        val player = event.player
        plugin.visits.sendHome(player)
        if (plugin.games.rejoinable(player) != null) plugin.messages.send(player, "game.rejoin-hint")
    }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) {
        plugin.setups.quit(event.player)
        plugin.games.quit(event.player)
    }

    // a game is only left through the plugin, otherwise the player would keep their game items
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    fun onTeleport(event: PlayerTeleportEvent) {
        if (event.to.world == event.from.world) return
        val isPlaying = plugin.games.of(event.player)?.world == event.from.world
        if (!isPlaying && plugin.setups.of(event.player)?.world != event.from.world) return
        event.isCancelled = true
        plugin.messages.send(event.player, "errors.leave-first")
    }

    @EventHandler
    fun onPortal(event: PlayerPortalEvent) {
        if (plugin.games.of(event.player) != null) event.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onDrop(event: PlayerDropItemEvent) {
        if (!plugin.games.canUseItems(event.player) || event.itemDrop.itemStack.tag(Keys.bound) != null) event.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onPickup(event: EntityPickupItemEvent) {
        val player = event.entity as? Player ?: return
        if (!plugin.games.canUseItems(player)) event.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onPickupArrow(event: PlayerPickupArrowEvent) {
        if (!plugin.games.canUseItems(event.player)) event.isCancelled = true
    }

    @EventHandler
    fun onSwap(event: PlayerSwapHandItemsEvent) {
        if (plugin.games.of(event.player)?.match?.state?.isLobby == true) event.isCancelled = true
    }

    @EventHandler
    fun onHunger(event: FoodLevelChangeEvent) {
        val player = event.entity as? Player ?: return
        if (plugin.games.of(player) != null) event.foodLevel = 20
    }

    @EventHandler(ignoreCancelled = true)
    fun onConsume(event: PlayerItemConsumeEvent) {
        // nobody needs the empty bottle
        if (event.item.type == Material.POTION && plugin.games.of(event.player) != null) event.replacement = ItemStack.empty()
    }
}
