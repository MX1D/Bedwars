package net.mx1d.bedwars.arena

import org.bukkit.block.BlockFace
import org.bukkit.configuration.file.YamlConfiguration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path

class ArenaDraftTest {
    private val map = Path.of("map")

    private fun finished() = ArenaDraft("test").apply {
        lobby = Point(0.0, 100.0, 0.0)
        spectator = Point(0.0, 80.0, 0.0, 90f, 45f)
        teamSizes = listOf(1, 4)
        for ((index, color) in listOf(TeamColor.RED, TeamColor.BLUE).withIndex()) {
            val x = index * 40.0
            base(color).apply {
                spawn = Point(x, 64.0, 0.0)
                bed = BedPoint(x.toInt() + 5, 64, 0, BlockFace.EAST)
                forge = Point(x - 5, 64.0, 0.0)
                shop = Point(x, 64.0, 4.0)
                upgrades = Point(x, 64.0, -4.0)
            }
        }
        diamonds += Point(20.0, 64.0, 20.0)
    }

    @Test
    fun `lists everything that is missing`() {
        val draft = ArenaDraft("new")
        assertEquals(listOf("teams", "lobby", "spectator"), draft.problems().map { it.key })
        assertNull(draft.build(map))

        val almost = finished().apply { base(TeamColor.BLUE).forge = null }
        assertEquals(listOf(Problem("forge", TeamColor.BLUE)), almost.problems())
        assertNull(almost.build(map))
    }

    @Test
    fun `a team that was only looked at does not count`() {
        val draft = finished().apply { base(TeamColor.GREEN) }
        assertTrue(draft.problems().isEmpty())
        assertEquals(setOf(TeamColor.RED, TeamColor.BLUE), draft.build(map)?.bases?.keys)
    }

    @Test
    fun `survives being saved and loaded`() {
        val text = finished().apply { name = "Two Islands" }.toYaml().saveToString()
        val loaded = ArenaDraft.fromYaml("test", YamlConfiguration().apply { loadFromString(text) }) { throw AssertionError(it) }
        assertEquals("Two Islands", loaded.name)
        assertEquals(text, loaded.toYaml().saveToString())
        assertTrue(loaded.problems().isEmpty())
    }

    @Test
    fun `bad values are reported and skipped`() {
        val yaml = finished().toYaml().apply {
            set("teams.purple.spawn", "1 2 3")
            set("teams.red.bed", "1 2 3 up")
            set("diamonds", listOf("1 2", "1 2 3"))
        }
        val warnings = mutableListOf<String>()
        val draft = ArenaDraft.fromYaml("test", yaml) { warnings += it }
        assertEquals(3, warnings.size)
        assertEquals(1, draft.diamonds.size)
        assertEquals(listOf(Problem("bed", TeamColor.RED)), draft.problems())
    }

    @Test
    fun `build area ends around the arena and guards spawns`() {
        val arena = finished().build(map) ?: throw AssertionError("not finished")
        val area = BuildArea(arena, 10, 20, 15, 2.0)
        assertTrue(area.contains(20, 64, 0))
        assertTrue(area.contains(56, 84, 0))
        assertFalse(area.contains(57, 64, 0))
        assertFalse(area.contains(20, 85, 0))
        assertEquals(49, area.voidY)
        assertTrue(area.isGuarded(0, 64, 0))
        assertFalse(area.isGuarded(3, 64, 0))
    }

    @Test
    fun `beds cover both of their blocks`() {
        val bed = BedPoint(5, 64, 0, BlockFace.EAST)
        assertTrue(bed.covers(5, 64, 0))
        assertTrue(bed.covers(6, 64, 0))
        assertFalse(bed.covers(4, 64, 0))
    }
}
