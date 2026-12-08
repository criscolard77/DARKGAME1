package com.example.airpg

import kotlin.random.Random

data class RollResult(val d20: Int, val mod: Int, val total: Int, val dc: Int, val success: Boolean, val crit: Boolean)

object Dice {
    fun roll(mod: Int, dc: Int): RollResult {
        val d = Random.nextInt(1, 21)
        val total = d + mod
        return RollResult(d, mod, total, dc, success = d == 20 || (d != 1 && total >= dc), crit = d == 20 || d == 1)
    }
}
