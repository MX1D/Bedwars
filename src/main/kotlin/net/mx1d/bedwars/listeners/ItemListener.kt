package net.mx1d.bedwars.listeners

import net.mx1d.bedwars.Bedwars
import net.mx1d.bedwars.game.Game
import net.mx1d.bedwars.game.Keeper
import net.mx1d.bedwars.gui.SetupMenu
import net.mx1d.bedwars.gui.SetupTeamMenu
import net.mx1d.bedwars.gui.ShopMenu
import net.mx1d.bedwars.gui.TeamMenu
import net.mx1d.bedwars.gui.UpgradeMenu
import net.mx1d.bedwars.setup.SetupTool
import net.mx1d.bedwars.shop.Special
import net.mx1d.bedwars.utils.Keys
import net.mx1d.bedwars.utils.tag
import org.bukkit.Material
import org.bukkit.Tag
import org.bukkit.block.Block
import org.bukkit.block.Container
import org.bukkit.entity.Egg
import org.bukkit.entity.Fireball
import org.bukkit.entity.Player
import org.bukkit.event.Event
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.Action
import org.bukkit.event.player.PlayerEggThrowEvent
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.inventory.EquipmentSlot

// everything that happens on a click with an item, on a block or on a shopkeeper
class ItemListener(private val plugin: Bedwars) : Listener {

    @EventHandler(priority = EventPriority.HIGH)
    fun onInteract(event: PlayerInteractEvent) {
        val player = event.player
        if (plugin.setups.of(player) != null) return onSetupTool(event)
        val game = plugin.games.of(player)
        if (!plugin.games.canUseItems(player)) {
            event.isCancelled = true
            if (game != null && event.action != Action.PHYSICAL && event.hand == EquipmentSlot.HAND) onLobbyItem(event, game)
            return
        }
        if (game == null) return
        event.clickedBlock?.let { if (event.action == Action.RIGHT_CLICK_BLOCK) onBlock(event, game, it) }
        if (event.action.isRightClick) onSpecial(event, game)
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    fun onKeeper(event: PlayerInteractEntityEvent) {
        val player = event.player
        val game = plugin.games.at(player.world) ?: return
        // no trading and no looting of armor stands or item frames that are part of the map
        event.isCancelled = true
        if (!game.isAlive(player) || event.hand != EquipmentSlot.HAND) return
        val self = game.players[player.uniqueId] ?: return
        when (game.scene.keeper(event.rightClicked.uniqueId) ?: return) {
            Keeper.SHOP -> ShopMenu(plugin, game, self).open(player)
            Keeper.UPGRADES -> UpgradeMenu(plugin, game, self).open(player)
        }
    }

    @EventHandler
    fun onHatch(event: PlayerEggThrowEvent) {
        if (plugin.games.of(event.player) != null) event.isHatching = false
    }

    private fun onSetupTool(event: PlayerInteractEvent) {
        val session = plugin.setups.of(event.player) ?: return
        val tool = SetupTool.entries.find { it.name == event.item?.tag(Keys.tool) } ?: return
        event.isCancelled = true
        if (!event.action.isRightClick || event.hand != EquipmentSlot.HAND) return
        when (tool) {
            SetupTool.TEAM -> SetupTeamMenu(plugin, session).open(event.player)
            SetupTool.MENU -> SetupMenu(plugin, session).open(event.player)
            else -> session.use(event.player, tool, event.clickedBlock)
        }
    }

    private fun onLobbyItem(event: PlayerInteractEvent, game: Game) {
        when (event.item?.tag(Keys.lobby)) {
            "team" -> TeamMenu(plugin, game).open(event.player)
            "leave" -> plugin.games.leave(event.player)
        }
    }

    // the list behind isInteractable is not exact, but doors, beds, buttons and tables are all on it
    @Suppress("DEPRECATION")
    private fun onBlock(event: PlayerInteractEvent, game: Game, block: Block) {
        val player = event.player
        // sneaking with a block in hand builds, like everywhere else
        if (player.isSneaking && event.item != null) return
        if (block.type == Material.ENDER_CHEST) {
            event.isCancelled = true
            game.players[player.uniqueId]?.let { player.openInventory(it.enderChest) }
            return
        }
        if (block.state is Container) {
            val owner = game.baseAt(block.location)
            if (owner == null || owner.standing == 0 || player.uniqueId in owner.members) return
            plugin.messages.send(player, "game.locked-chest")
        } else if (!block.type.isInteractable || Tag.FENCES.isTagged(block.type)) {
            // nothing would happen, and a denied click could not place the block in hand either
            return
        }
        event.setUseInteractedBlock(Event.Result.DENY)
    }

    private fun onSpecial(event: PlayerInteractEvent, game: Game) {
        val player = event.player
        val item = event.item ?: return
        when (item.tag(Keys.special)) {
            Special.FIREBALL.name -> {
                event.isCancelled = true
                if (!use(event, player, game.settings.fireballCooldown)) return
                player.launchProjectile(Fireball::class.java, player.eyeLocation.direction).apply {
                    yield = game.settings.fireballPower
                    setIsIncendiary(false)
                }
            }
            Special.BRIDGE_EGG.name -> {
                event.isCancelled = true
                val team = game.match.teamOf(player.uniqueId) ?: return
                if (use(event, player, 20)) game.throwBridge(player.launchProjectile(Egg::class.java), team)
            }
        }
    }

    private fun use(event: PlayerInteractEvent, player: Player, cooldown: Int): Boolean {
        val item = event.item ?: return false
        if (player.hasCooldown(item)) return false
        player.setCooldown(item, cooldown)
        item.subtract()
        return true
    }
}
