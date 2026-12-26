package net.mx1d.bedwars.game

import net.mx1d.bedwars.shop.Trap
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.UUID

// everything that depends on time
class ClockTest {

    @Test
    fun `timeline runs in order and can be skipped`() {
        val timeline = Timeline(mapOf(TimedEvent.END to 10, TimedEvent.DIAMOND_2 to 3, TimedEvent.EMERALD_2 to 3))
        assertEquals(TimedEvent.DIAMOND_2, timeline.next)
        assertEquals(3, timeline.secondsLeft)
        repeat(2) { assertTrue(timeline.advance().isEmpty()) }
        assertEquals(listOf(TimedEvent.DIAMOND_2, TimedEvent.EMERALD_2), timeline.advance())

        assertEquals(TimedEvent.END, timeline.skip())
        assertEquals(listOf(TimedEvent.END), timeline.advance())
        assertNull(timeline.next)
        assertNull(timeline.skip())
    }

    @Test
    fun `spawn timer keeps its pace`() {
        val timer = SpawnTimer(30)
        assertEquals(3, (1..90).count { timer.tick() })
    }

    @Test
    fun `a faster generator does not finish the old wait first`() {
        val timer = SpawnTimer(1000)
        timer.interval = 20
        assertEquals(1, timer.secondsLeft)
        assertEquals(1, (1..20).count { timer.tick() })
    }

    @Test
    fun `a generator without an interval is off until it gets one`() {
        val timer = SpawnTimer(0)
        repeat(100) { assertFalse(timer.tick()) }
        timer.interval = 20
        assertEquals(2, (1..40).count { timer.tick() })
    }

    @Test
    fun `kills are credited for a while and only once`() {
        val log = CombatLog(100)
        val victim = UUID.randomUUID()
        val attacker = UUID.randomUUID()
        log.hit(victim, attacker, 10)
        assertEquals(attacker, log.takeKiller(victim, 110))
        assertNull(log.takeKiller(victim, 110))

        log.hit(victim, attacker, 10)
        assertNull(log.takeKiller(victim, 111))
        log.hit(victim, victim, 10)
        assertNull(log.takeKiller(victim, 10))
    }

    @Test
    fun `traps go off one after the other with a break between them`() {
        val traps = TrapQueue()
        assertTrue(traps.add(Trap.ALARM))
        assertTrue(traps.add(Trap.SLOWNESS))
        assertTrue(traps.add(Trap.COUNTER))
        assertFalse(traps.add(Trap.FATIGUE))
        assertEquals(Trap.ALARM, traps.trigger(5, 20))
        assertNull(traps.trigger(24, 20))
        assertEquals(Trap.SLOWNESS, traps.trigger(25, 20))
        assertEquals(listOf(Trap.COUNTER), traps.list)
    }
}
