package net.mx1d.bedwars.shop

import net.mx1d.bedwars.arena.TeamColor
import net.mx1d.bedwars.game.GamePlayer
import net.mx1d.bedwars.game.Loadout
import net.mx1d.bedwars.game.Team
import org.bukkit.Material
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.ItemStack
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockbukkit.mockbukkit.MockBukkit
import org.mockbukkit.mockbukkit.entity.PlayerMock
import java.io.InputStreamReader

// runs against the shop.yml and upgrades.yml that ship with the plugin
class ShopTest {
    private lateinit var shop: Shop
    private lateinit var player: PlayerMock
    private lateinit var self: GamePlayer
    private val warnings = mutableListOf<String>()

    private fun yaml(name: String) = YamlConfiguration.loadConfiguration(InputStreamReader(checkNotNull(javaClass.getResourceAsStream("/$name"))))

    private fun item(id: String) = shop.items.categories.flatMap { it.items }.first { it.id == id }

    private fun upgrade(upgrade: Upgrade) = shop.upgrades.upgrades.first { it.upgrade == upgrade }

    private fun give(resource: Resource, amount: Int) {
        player.inventory.addItem(ItemStack(resource.material, amount))
    }

    private fun held(resource: Resource) = Price.count(player.inventory, resource)

    @BeforeEach
    fun start() {
        player = MockBukkit.mock().addPlayer()
        shop = Shop(ShopConfig(yaml("shop.yml")) { warnings += it }, UpgradeConfig(yaml("upgrades.yml")) { warnings += it })
        self = GamePlayer(player.uniqueId, player.name, Team(TeamColor.RED))
        Loadout.equip(player, self)
    }

    @AfterEach
    fun stop() = MockBukkit.unmock()

    @Test
    fun `the shipped files load without warnings`() {
        assertEquals(emptyList<String>(), warnings)
        assertEquals(28, shop.items.quickBuy.size)
        assertEquals(Upgrade.entries, shop.upgrades.upgrades.map { it.upgrade })
        assertEquals(Trap.entries, shop.upgrades.traps.map { it.trap })
    }

    @Test
    fun `blocks come in the team color and cost what they say`() {
        give(Resource.IRON, 5)
        assertEquals(Purchase.DONE, shop.buy(player, self, item("wool")))
        assertTrue(player.inventory.contains(Material.RED_WOOL, 16))
        assertEquals(1, held(Resource.IRON))
        assertEquals(Purchase.TOO_POOR, shop.buy(player, self, item("wool")))
        assertEquals(1, held(Resource.IRON))
    }

    @Test
    fun `payment is taken from several stacks`() {
        player.inventory.setItem(10, ItemStack(Material.IRON_INGOT, 6))
        player.inventory.setItem(20, ItemStack(Material.IRON_INGOT, 6))
        assertEquals(Purchase.DONE, shop.buy(player, self, item("stone-sword")))
        assertEquals(2, held(Resource.IRON))
    }

    @Test
    fun `a full inventory costs nothing`() {
        for (slot in 0 until 36) player.inventory.setItem(slot, ItemStack(Material.DIRT, 64))
        player.inventory.setItem(0, ItemStack(Material.GOLD_INGOT, 64))
        assertEquals(Purchase.NO_ROOM, shop.buy(player, self, item("golden-apple")))
        assertEquals(64, held(Resource.GOLD))
    }

    @Test
    fun `the first sword replaces the wooden one`() {
        give(Resource.GOLD, 7)
        shop.buy(player, self, item("iron-sword"))
        assertFalse(player.inventory.contains(Material.WOODEN_SWORD))
        assertTrue(player.inventory.contains(Material.IRON_SWORD))
    }

    @Test
    fun `tools go up with every purchase and down with every death`() {
        give(Resource.IRON, 20)
        give(Resource.GOLD, 11)
        val pickaxe = item("pickaxe")
        repeat(3) { assertEquals(Purchase.DONE, shop.buy(player, self, pickaxe)) }
        assertTrue(player.inventory.contains(Material.IRON_PICKAXE))
        assertFalse(player.inventory.contains(Material.STONE_PICKAXE), "the old one has to go")
        assertEquals(Purchase.DONE, shop.buy(player, self, pickaxe))
        assertEquals(Purchase.OWNED, shop.buy(player, self, pickaxe))

        repeat(6) { Loadout.loseLevels(self) }
        Loadout.equip(player, self)
        assertTrue(player.inventory.contains(Material.WOODEN_PICKAXE), "the first level is never lost")
    }

    @Test
    fun `armor stays and cannot be bought downwards`() {
        give(Resource.IRON, 30)
        give(Resource.GOLD, 12)
        assertEquals(Purchase.DONE, shop.buy(player, self, item("iron-armor")))
        assertEquals(Material.IRON_BOOTS, player.inventory.boots.type)
        assertEquals(Material.IRON_LEGGINGS, player.inventory.leggings.type)
        assertEquals(Purchase.OWNED, shop.buy(player, self, item("chain-armor")))
        assertEquals(30, held(Resource.IRON))

        Loadout.loseLevels(self)
        Loadout.equip(player, self)
        assertEquals(Material.IRON_BOOTS, player.inventory.boots.type)
    }

    @Test
    fun `team upgrades reach the gear and run out`() {
        give(Resource.DIAMOND, 10)
        assertEquals(Purchase.DONE, shop.buyUpgrade(player, self, upgrade(Upgrade.SHARPNESS)))
        assertEquals(Purchase.OWNED, shop.buyUpgrade(player, self, upgrade(Upgrade.SHARPNESS)))
        assertEquals(Purchase.DONE, shop.buyUpgrade(player, self, upgrade(Upgrade.PROTECTION)))
        assertEquals(4, held(Resource.DIAMOND))

        Loadout.refresh(player, self)
        val sword = player.inventory.contents.first { it?.type == Material.WOODEN_SWORD }
        assertEquals(1, sword?.getEnchantmentLevel(Enchantment.SHARPNESS))
        assertEquals(1, player.inventory.boots.getEnchantmentLevel(Enchantment.PROTECTION))
    }

    @Test
    fun `every waiting trap makes the next one more expensive`() {
        give(Resource.DIAMOND, 8)
        val alarm = shop.upgrades.traps.first()
        repeat(3) { assertEquals(Purchase.DONE, shop.buyTrap(player, self, alarm)) }
        assertEquals(1, held(Resource.DIAMOND))
        assertEquals(Purchase.OWNED, shop.buyTrap(player, self, alarm))
    }

    @Test
    fun `mistakes in the config skip the item`() {
        val config = YamlConfiguration().apply {
            loadFromString(
                """
                quick-buy: [good, missing]
                categories:
                  test:
                    icon: STONE
                    items:
                      good: { material: STONE, price: 1 iron }
                      no-material: { material: STONEE, price: 1 iron }
                      no-price: { material: STONE, price: iron }
                      half-armor: { material: IRON_HELMET, kind: armor, price: 1 iron }
                """.trimIndent()
            )
        }
        val items = ShopConfig(config) { warnings += it }
        assertEquals(listOf("good"), items.categories.single().items.map { it.id })
        assertNull(items.quickBuy[1])
        assertEquals(4, warnings.size)
    }
}
