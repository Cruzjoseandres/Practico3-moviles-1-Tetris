package com.example.practicaanimacion

import com.example.practicaanimacion.models.GameRules
import com.example.practicaanimacion.models.LockDelay
import com.example.practicaanimacion.models.SemanticVersion
import com.example.practicaanimacion.models.SevenBag
import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class GameRulesTest {
    @Test fun speedCurveIsPlayable() {
        assertEquals(1000L, GameRules.fallSpeed(1))
        assertEquals(860L, GameRules.fallSpeed(2))
        assertEquals(470L, GameRules.fallSpeed(6))
        assertEquals(140L, GameRules.fallSpeed(100))
    }
    @Test fun lockingHasGraceAndFiniteResets() {
        val lock = LockDelay()
        assertFalse(lock.advance(499, true))
        lock.move(true, true)
        assertFalse(lock.advance(499, true))
        repeat(11) { lock.move(true, true) }
        assertEquals(12, lock.resets)
        assertFalse(lock.advance(499, true))
        lock.move(true, true)
        assertTrue(lock.advance(1, true))
        lock.reset()
        assertFalse(lock.advance(10000, false))
        assertEquals(0, lock.resets)
    }
    @Test fun everyBagIsFair() {
        val bag = SevenBag(Random(42))
        repeat(100) { assertEquals((0..6).toSet(), List(7) { bag.next() }.toSet()) }
    }
    @Test fun semanticVersionOrdersNumbersAndPrereleases() {
        assertTrue(SemanticVersion.parse("v1.10.0")!! > SemanticVersion.parse("1.2.0")!!)
        assertEquals(SemanticVersion.parse("1.1.0"), SemanticVersion.parse("1.1"))
        assertTrue(SemanticVersion.parse("1.2.0")!! > SemanticVersion.parse("1.2.0-rc.2")!!)
        assertTrue(SemanticVersion.parse("1.2.0-rc.10")!! > SemanticVersion.parse("1.2.0-rc.2")!!)
        assertNull(SemanticVersion.parse("invalid"))
    }
    @Test fun xpIncludesAllSessionMetrics() {
        assertEquals(1295, GameRules.sessionXp(10000, 40, 5, 5, 10))
    }
}
