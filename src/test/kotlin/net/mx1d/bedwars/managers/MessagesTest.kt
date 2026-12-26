package net.mx1d.bedwars.managers

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import net.mx1d.bedwars.shop.Price
import net.mx1d.bedwars.shop.Resource
import org.bukkit.configuration.file.YamlConfiguration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.InputStreamReader

// runs against the messages.yml that ships with the plugin
class MessagesTest {
    private val config = YamlConfiguration.loadConfiguration(InputStreamReader(checkNotNull(javaClass.getResourceAsStream("/messages.yml"))))
    private val messages = Messages(config)

    private fun plain(text: Component) = PlainTextComponentSerializer.plainText().serialize(text)

    private fun price(amount: Int, resource: Resource) = plain(messages.price(Price(amount, resource)))

    private fun counted(key: String, name: String, count: Int) = plain(messages.get(messages.counted(key, count), name to count))

    @Test
    fun `prices use the plural where there is one`() {
        assertEquals("1 diamond", price(1, Resource.DIAMOND))
        assertEquals("2 diamonds", price(2, Resource.DIAMOND))
        assertEquals("1 emerald", price(1, Resource.EMERALD))
        assertEquals("4 emeralds", price(4, Resource.EMERALD))
        assertEquals("4 iron", price(4, Resource.IRON))
        assertEquals("12 gold", price(12, Resource.GOLD))
    }

    @Test
    fun `counted messages have their own line for one`() {
        assertTrue(counted("game.best", "kills", 1).endsWith("with 1 kill"))
        assertTrue(counted("game.best", "kills", 2).endsWith("with 2 kills"))
        assertTrue(counted("lobby.countdown", "seconds", 1).endsWith("in 1 second."))
        assertTrue(counted("lobby.countdown", "seconds", 5).endsWith("in 5 seconds."))
        assertTrue("1 arena is ready" in counted("admin.reloaded", "arenas", 1))
        assertTrue("0 arenas are ready" in counted("admin.reloaded", "arenas", 0))
        assertTrue(counted("setup.saved-unfinished", "count", 1).endsWith("1 thing is still missing."))
        assertTrue(counted("setup.saved-unfinished", "count", 3).endsWith("3 things are still missing."))

        val places = { max: Int -> plain(messages.lines(messages.counted("lobby.team-lore", max), "players" to 1, "max" to max).single()) }
        assertEquals("1 of 1 place taken", places(1))
        assertEquals("1 of 2 places taken", places(2))
    }

    @Test
    fun `a message that is turned off stays off for one`() {
        config.set("lobby.countdown", "")
        assertEquals("lobby.countdown", messages.counted("lobby.countdown", 1))
    }
}
