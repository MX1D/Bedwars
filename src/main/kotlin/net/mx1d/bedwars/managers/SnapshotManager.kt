package net.mx1d.bedwars.managers

import net.mx1d.bedwars.utils.Keys
import net.mx1d.bedwars.utils.isTemporary
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.NamespacedKey
import org.bukkit.attribute.Attribute
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.Plugin
import org.bukkit.potion.PotionEffect
import java.util.Base64

// what a player had before joining. it is kept in their own player data, so it is always saved together with
// the inventory it belongs to and survives a crash
class SnapshotManager(private val plugin: Plugin) {

    fun take(player: Player) {
        // the first snapshot is the one with the real items
        if (has(player)) return
        player.closeInventory()
        player.leaveVehicle()
        val data = YamlConfiguration().apply {
            set("items", Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(player.inventory.contents)))
            set("slot", player.inventory.heldItemSlot)
            set("mode", player.gameMode.name)
            set("health", player.health)
            set("absorption", player.absorptionAmount)
            set("food", player.foodLevel)
            set("saturation", player.saturation.toDouble())
            set("level", player.level)
            set("exp", player.exp.toDouble())
            set("fire", player.fireTicks)
            set("can-fly", player.allowFlight)
            set("flying", player.isFlying)
            set("effects", player.activePotionEffects.toList())
        }
        player.persistentDataContainer.apply {
            // not a string, those are cut off at 64 KB
            set(Keys.snapshot, PersistentDataType.BYTE_ARRAY, data.saveToString().toByteArray())
            set(Keys.home, PersistentDataType.STRING, format(player.location))
        }
        clear(player)
    }

    fun has(player: Player) = player.persistentDataContainer.has(Keys.snapshot)

    // everything except the position, which cannot be changed while somebody is disconnecting
    fun restore(player: Player) {
        val bytes = player.persistentDataContainer.get(Keys.snapshot, PersistentDataType.BYTE_ARRAY) ?: return
        val data = YamlConfiguration().apply { loadFromString(String(bytes)) }
        val items = ItemStack.deserializeItemsFromBytes(Base64.getDecoder().decode(data.getString("items").orEmpty()))
        clear(player)

        player.inventory.contents = items.map { it.takeUnless(ItemStack::isEmpty) }.toTypedArray()
        player.inventory.heldItemSlot = data.getInt("slot")
        player.gameMode = GameMode.valueOf(data.getString("mode") ?: GameMode.SURVIVAL.name)
        player.health = data.getDouble("health").coerceIn(1.0, player.getAttribute(Attribute.MAX_HEALTH)?.value ?: 20.0)
        player.foodLevel = data.getInt("food")
        player.saturation = data.getDouble("saturation").toFloat()
        player.level = data.getInt("level")
        player.exp = data.getDouble("exp").toFloat()
        player.fireTicks = data.getInt("fire")
        player.allowFlight = data.getBoolean("can-fly")
        player.isFlying = player.allowFlight && data.getBoolean("flying")
        data.getList("effects")?.filterIsInstance<PotionEffect>()?.forEach { player.addPotionEffect(it) }
        // after the effects, an absorption effect fills up the hearts again
        player.absorptionAmount = data.getDouble("absorption")

        player.persistentDataContainer.remove(Keys.snapshot)
    }

    fun hasHome(player: Player) = player.persistentDataContainer.has(Keys.home)

    // the lobby, the place they joined from or the main world, whichever exists
    fun home(player: Player): Location {
        val places = listOf(plugin.config.getString("lobby.spawn"), player.persistentDataContainer.get(Keys.home, PersistentDataType.STRING))
        return places.firstNotNullOfOrNull { place -> place?.let { parse(it) }?.takeUnless { it.world.isTemporary } }
            ?: plugin.server.respawnWorld.spawnLocation
    }

    fun forgetHome(player: Player) = player.persistentDataContainer.remove(Keys.home)

    // back to an empty survival player, used between all stages of a game
    fun clear(player: Player) {
        player.closeInventory()
        player.setItemOnCursor(null)
        player.inventory.clear()
        player.activePotionEffects.forEach { player.removePotionEffect(it.type) }
        player.gameMode = GameMode.SURVIVAL
        player.allowFlight = false
        player.health = player.getAttribute(Attribute.MAX_HEALTH)?.value ?: 20.0
        player.absorptionAmount = 0.0
        player.foodLevel = 20
        player.saturation = 5f
        player.level = 0
        player.exp = 0f
        player.fireTicks = 0
        player.freezeTicks = 0
        player.arrowsInBody = 0
        player.fallDistance = 0f
    }

    private fun parse(text: String): Location? {
        val parts = text.split(" ")
        if (parts.size != 6) return null
        val world = NamespacedKey.fromString(parts[0])?.let { plugin.server.getWorld(it) } ?: return null
        val numbers = parts.drop(1).map { it.toDoubleOrNull() ?: return null }
        return Location(world, numbers[0], numbers[1], numbers[2], numbers[3].toFloat(), numbers[4].toFloat())
    }

    companion object {
        fun format(location: Location) = "${location.world.key} ${location.x} ${location.y} ${location.z} ${location.yaw} ${location.pitch}"
    }
}
