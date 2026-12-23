package com.example.practicaanimacion.models

import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.random.Random

object GameRules {
    fun fallSpeed(level: Int): Long = maxOf(140L, (1000 * 0.86.pow(level - 1)).roundToLong())
    fun sessionXp(score: Int, lines: Int, level: Int, combo: Int, tetrises: Int): Int =
        score / 100 + lines * 10 + (level - 1) * 30 + combo * 15 + tetrises * 60
}

class LockDelay {
    var elapsed = 0L
        private set
    var resets = 0
        private set
    private var started = false
    fun reset() { elapsed = 0; resets = 0; started = false }
    fun contact() { started = true }
    fun move(wasGrounded: Boolean, grounded: Boolean) {
        if (wasGrounded && started && resets < 12) { elapsed = 0; resets++ }
        if (grounded) contact()
    }
    fun advance(ms: Long, grounded: Boolean): Boolean {
        if (!grounded) return false
        contact()
        elapsed += ms
        return elapsed >= 500
    }
}

/** Fisher-Yates: cada bloque de siete extracciones contiene los siete tipos. */
class SevenBag(private val random: Random = Random.Default) {
    private val bag = mutableListOf<Int>()
    fun reset() = bag.clear()
    fun next(): Int {
        if (bag.isEmpty()) {
            bag.addAll(0..6)
            for (i in bag.lastIndex downTo 1) {
                val j = random.nextInt(i + 1)
                val value = bag[i]; bag[i] = bag[j]; bag[j] = value
            }
        }
        return bag.removeAt(bag.lastIndex)
    }
}
