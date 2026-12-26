package net.mx1d.bedwars.game

import net.mx1d.bedwars.arena.TeamColor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class TeamBalancerTest {
    private val colors = listOf(TeamColor.RED, TeamColor.BLUE, TeamColor.GREEN, TeamColor.YELLOW)

    private fun players(count: Int) = List(count) { UUID.randomUUID() }

    private fun sizes(result: Map<UUID, TeamColor>) = result.values.groupingBy { it }.eachCount()

    @Test
    fun `every lobby size gives full and even teams`() {
        for (teamSize in 1..4) {
            for (count in 2..colors.size * teamSize) {
                val sizes = sizes(TeamBalancer.assign(players(count), emptyMap(), colors, teamSize))
                assertEquals(count, sizes.values.sum())
                assertTrue(sizes.size >= 2, "$count players need somebody to fight")
                assertTrue(sizes.values.max() <= teamSize)
                assertTrue(sizes.values.max() - sizes.values.min() <= 1, "$count players in teams of $teamSize: $sizes")
            }
        }
    }

    @Test
    fun `friends who picked the same team stay together`() {
        val ids = players(4)
        val result = TeamBalancer.assign(ids, mapOf(ids[0] to TeamColor.GREEN, ids[3] to TeamColor.GREEN), colors, 4)
        assertEquals(TeamColor.GREEN, result[ids[0]])
        assertEquals(TeamColor.GREEN, result[ids[3]])
        assertEquals(result[ids[1]], result[ids[2]])
    }

    @Test
    fun `not everybody can be in one team`() {
        val ids = players(4)
        val result = TeamBalancer.assign(ids, ids.associateWith { TeamColor.RED }, colors, 4)
        assertEquals(2, sizes(result)[TeamColor.RED])
        assertEquals(2, sizes(result).size)
    }

    @Test
    fun `a single player gets the picked team`() {
        val id = UUID.randomUUID()
        assertEquals(mapOf(id to TeamColor.BLUE), TeamBalancer.assign(listOf(id), mapOf(id to TeamColor.BLUE), colors, 1))
    }
}
