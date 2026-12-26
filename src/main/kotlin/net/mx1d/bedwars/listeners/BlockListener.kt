package net.mx1d.bedwars.listeners

import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.game.Game
import net.mx1d.bedwars.shop.Special
import net.mx1d.bedwars.utils.Keys
import net.mx1d.bedwars.utils.tag
import org.bukkit.Material
import org.bukkit.Tag
import org.bukkit.block.Block
import org.bukkit.entity.TNTPrimed
import org.bukkit.event.Cancellable
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.block.BlockBurnEvent
import org.bukkit.event.block.BlockExplodeEvent
import org.bukkit.event.block.BlockFromToEvent
import org.bukkit.event.block.BlockPistonExtendEvent
import org.bukkit.event.block.BlockPlaceEvent
import org.bukkit.event.entity.EntityChangeBlockEvent
import org.bukkit.event.entity.EntityExplodeEvent
import org.bukkit.event.hanging.HangingBreakEvent
import org.bukkit.event.player.PlayerBucketEmptyEvent
import org.bukkit.event.player.PlayerBucketFillEvent
import org.bukkit.inventory.ItemStack

// the map itself never changes, only what players put into it
class BlockListener(private val plugin: Bedwars) : Listener {

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onPlace(event: BlockPlaceEvent) {
        val player = event.player
        val game = plugin.games.of(player) ?: return protect(event.block, event)
        if (!game.isAlive(player)) {
            event.isCancelled = true
            return
        }
        if (!game.canBuild(event.block)) {
            event.isCancelled = true
            plugin.messages.send(player, "game.cannot-build")
            return
        }

        if (event.itemInHand.tag(Keys.special) == Special.TNT.name) {
            event.isCancelled = true
            player.inventory.getItem(event.hand).subtract()
            game.world.spawn(event.block.location.add(0.5, 0.0, 0.5), TNTPrimed::class.java) {
                it.fuseTicks = game.settings.tntFuse
                it.source = player
            }
            return
        }
        game.placed.add(event.block)
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onBreak(event: BlockBreakEvent) {
        val player = event.player
        val block = event.block
        val game = plugin.games.of(player) ?: return protect(block, event)
        val self = game.players[player.uniqueId]
        if (self == null || !game.isAlive(player)) {
            event.isCancelled = true
            return
        }

        val bed = if (Tag.BEDS.isTagged(block.type)) game.bedAt(block) else null
        if (bed != null) {
            // the bed is taken away by the game, never by the block break
            event.isCancelled = true
            if (bed == self.team.color) plugin.messages.send(player, "game.own-bed") else game.breakBed(bed, self)
            return
        }

        if (!game.placed.remove(block)) {
            event.isCancelled = true
            plugin.messages.send(player, "game.cannot-break")
        }
    }

    @EventHandler(ignoreCancelled = true)
    fun onExplode(event: EntityExplodeEvent) {
        val game = plugin.games.at(event.location.world) ?: return
        keepMap(game, event.blockList())
        event.yield = 0f
    }

    @EventHandler(ignoreCancelled = true)
    fun onExplode(event: BlockExplodeEvent) {
        keepMap(plugin.games.at(event.block.world) ?: return, event.blockList())
    }

    @EventHandler(ignoreCancelled = true)
    fun onBucketEmpty(event: PlayerBucketEmptyEvent) {
        val game = plugin.games.of(event.player) ?: return protect(event.block, event)
        if (!game.isAlive(event.player) || !event.block.isEmpty || !game.canBuild(event.block)) {
            event.isCancelled = true
            return
        }
        game.placed.add(event.block)
        event.itemStack = ItemStack.empty()
    }

    @EventHandler(ignoreCancelled = true)
    fun onBucketFill(event: PlayerBucketFillEvent) = protect(event.block, event)

    // water may fill the air but not wash away anything
    @EventHandler(ignoreCancelled = true)
    fun onFlow(event: BlockFromToEvent) {
        val game = plugin.games.at(event.block.world) ?: return
        val target = event.toBlock
        val isFree = target.isEmpty || target.type == Material.WATER
        if (!isFree || !game.area.contains(target.x, target.y, target.z)) event.isCancelled = true
    }

    @EventHandler(ignoreCancelled = true)
    fun onPiston(event: BlockPistonExtendEvent) = protect(event.block, event)

    @EventHandler(ignoreCancelled = true)
    fun onBurn(event: BlockBurnEvent) = protect(event.block, event)

    // trampled farmland and the like
    @EventHandler(ignoreCancelled = true)
    fun onChange(event: EntityChangeBlockEvent) = protect(event.block, event)

    @EventHandler(ignoreCancelled = true)
    fun onHangingBreak(event: HangingBreakEvent) = protect(event.entity.location.block, event)

    private fun protect(block: Block, event: Cancellable) {
        if (plugin.games.at(block.world) != null) event.isCancelled = true
    }

    private fun keepMap(game: Game, blocks: MutableList<Block>) {
        blocks.removeIf { it !in game.placed || Tag.IMPERMEABLE.isTagged(it.type) }
        blocks.forEach { game.placed.remove(it) }
    }
}
