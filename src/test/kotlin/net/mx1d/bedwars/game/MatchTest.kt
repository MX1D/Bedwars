package net.mx1d.bedwars.game

import net.mx1d.bedwars.arena.TeamColor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

class MatchTest {
    private val red = UUID.randomUUID()
    private val red2 = UUID.randomUUID()
    private val blue = UUID.randomUUID()

    private fun running(vararg players: Pair<UUID, TeamColor>) = Match(listOf(TeamColor.RED, TeamColor.BLUE, TeamColor.GREEN)).apply {
        moveTo(GameState.STARTING)
        assertTrue(start(mapOf(*players)))
    }

    @Test
    fun `only follows allowed transitions`() {
        val match = Match(listOf(TeamColor.RED, TeamColor.BLUE))
        assertFalse(match.moveTo(GameState.PLAYING))
        assertTrue(match.moveTo(GameState.STARTING))
        assertTrue(match.moveTo(GameState.WAITING))
        assertFalse(match.start(mapOf(red to TeamColor.RED)))
        assertTrue(match.moveTo(GameState.CLOSED))
        for (state in GameState.entries) assertFalse(match.moveTo(state))
    }

    @Test
    fun `players come back as long as the bed stands`() {
        val match = running(red to TeamColor.RED, blue to TeamColor.BLUE)
        assertEquals(Death.RESPAWN, match.die(red))
        assertNull(match.die(red), "cannot die twice")
        assertTrue(match.respawn(red))
        match.breakBed(TeamColor.RED)
        assertEquals(Death.FINAL, match.die(red))
        assertFalse(match.respawn(red))
        assertEquals(TeamColor.BLUE, match.result()?.winner?.color)
    }

    @Test
    fun `losing the bed while respawning still gives that respawn`() {
        val match = running(red to TeamColor.RED, blue to TeamColor.BLUE)
        match.die(red)
        match.breakBed(TeamColor.RED)
        assertNull(match.result())
        assertTrue(match.respawn(red))
    }

    @Test
    fun `beds break once and only while playing`() {
        val match = running(red to TeamColor.RED, blue to TeamColor.BLUE)
        assertTrue(match.breakBed(TeamColor.RED))
        assertFalse(match.breakBed(TeamColor.RED))
        assertFalse(match.breakBed(TeamColor.PINK))
        match.moveTo(GameState.ENDING)
        assertFalse(match.breakBed(TeamColor.BLUE))
    }

    @Test
    fun `a team stays in while one member is left`() {
        val match = running(red to TeamColor.RED, red2 to TeamColor.RED, blue to TeamColor.BLUE)
        match.breakBed(TeamColor.RED)
        match.die(red)
        assertNull(match.result())
        match.die(red2)
        assertEquals(TeamColor.BLUE, match.result()?.winner?.color)
    }

    @Test
    fun `disconnected players can return until their bed breaks`() {
        val match = running(red to TeamColor.RED, blue to TeamColor.BLUE)
        match.disconnect(red)
        assertNull(match.result(), "the team is not out yet")
        assertTrue(match.reconnect(red))
        assertEquals(Life.RESPAWNING, match.life(red))
        match.respawn(red)

        match.disconnect(red)
        match.breakBed(TeamColor.RED)
        assertFalse(match.reconnect(red))
        assertEquals(TeamColor.BLUE, match.result()?.winner?.color)
    }

    @Test
    fun `disconnecting without a bed is final`() {
        val match = running(red to TeamColor.RED, blue to TeamColor.BLUE)
        match.breakBed(TeamColor.RED)
        match.disconnect(red)
        assertEquals(Life.OUT, match.life(red))
    }

    @Test
    fun `nobody can break the bed of a team that already left`() {
        val match = running(red to TeamColor.RED, blue to TeamColor.BLUE)
        match.eliminate(red)
        assertFalse(match.breakBed(TeamColor.RED))
    }

    @Test
    fun `teams without players start without a bed`() {
        val match = running(red to TeamColor.RED, blue to TeamColor.BLUE)
        assertFalse(match.teams.getValue(TeamColor.GREEN).hasBed)
        assertFalse(match.isPractice)
    }

    @Test
    fun `practice keeps all beds and only ends when nobody is left`() {
        val match = running(red to TeamColor.RED)
        assertTrue(match.isPractice)
        assertTrue(match.breakBed(TeamColor.GREEN))
        assertNull(match.result())
        match.eliminate(red)
        assertEquals(Result(null), match.result())
    }
}
