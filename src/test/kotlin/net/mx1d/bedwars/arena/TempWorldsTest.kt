package net.mx1d.bedwars.arena

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createSymbolicLinkPointingTo
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

class TempWorldsTest {
    @TempDir
    lateinit var folder: Path

    private val root get() = folder.resolve("server/dimensions/bedwars")
    private val worlds get() = TempWorlds(root)

    private fun map() = folder.resolve("map").also {
        it.resolve("region").createDirectories()
        it.resolve("region/r.0.-1.mca").writeText("blocks")
        it.resolve("region/notes.txt").writeText("not a region")
        it.resolve("level.dat").writeText("not needed")
    }

    @Test
    fun `copies only the map and deletes the whole world`() {
        val world = worlds.create("game_test_1", map())
        assertEquals("blocks", world.resolve("region/r.0.-1.mca").readText())
        assertFalse(world.resolve("region/notes.txt").exists())
        assertFalse(world.resolve("level.dat").exists())

        world.resolve("data").createDirectories().resolve("extra.dat").writeText("written by the server")
        assertEquals(listOf("game_test_1"), worlds.leftovers())
        assertTrue(worlds.delete("game_test_1"))
        assertFalse(world.exists())
        assertTrue(map().resolve("region/r.0.-1.mca").exists())
    }

    @Test
    fun `refuses names that are not temporary worlds`() {
        for (id in listOf("overworld", "..", "", "game_", "game_a/../../minecraft", "/etc", "game_../x", "GAME_A")) {
            assertThrows(IllegalArgumentException::class.java, { worlds.delete(id) }, id)
        }
    }

    @Test
    fun `does not delete folders it did not create`() {
        val foreign = root.resolve("game_foreign").createDirectories()
        foreign.resolve("important").writeText("keep")
        assertFalse(worlds.delete("game_foreign"))
        assertTrue(worlds.leftovers().isEmpty())
        assertTrue(foreign.resolve("important").exists())
    }

    @Test
    fun `a world that is kept stays for good`() {
        val world = worlds.create("setup_test_1", map())
        worlds.keep("setup_test_1")
        assertTrue(worlds.leftovers().isEmpty())
        assertFalse(worlds.delete("setup_test_1"))
        assertEquals("blocks", world.resolve("region/r.0.-1.mca").readText())
    }

    @Test
    fun `links never lead a delete somewhere else`() {
        val outside = folder.resolve("outside").createDirectories()
        outside.resolve("bedwars-temp").writeText("")
        outside.resolve("important").writeText("keep")

        root.createDirectories()
        root.resolve("game_link").createSymbolicLinkPointingTo(outside)
        assertFalse(worlds.delete("game_link"))

        val world = worlds.create("game_test_2", null)
        world.resolve("link").createSymbolicLinkPointingTo(outside)
        assertTrue(worlds.delete("game_test_2"))
        assertTrue(outside.resolve("important").exists())
    }

    @Test
    fun `never copies over a world that is still there`() {
        worlds.create("game_test_3", null)
        assertThrows(IOException::class.java) { worlds.create("game_test_3", map()) }
    }

    @Test
    fun `saving a map replaces regions and leaves no parts behind`() {
        val target = folder.resolve("saved")
        target.resolve("region").createDirectories().resolve("r.0.-1.mca").writeText("old")
        TempWorlds.copyMap(map(), target)
        assertEquals("blocks", target.resolve("region/r.0.-1.mca").readText())
        assertEquals(1, Files.list(target.resolve("region")).use { it.count() })
    }
}
