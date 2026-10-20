package com.signswipe.core.fakes

import com.signswipe.core.port.RandomSource
import kotlin.random.Random

/** Deterministic shuffle for tests. */
class SeededRandom(seed: Int) : RandomSource {
    private val random = Random(seed)
    override fun <T> shuffle(list: List<T>): List<T> = list.shuffled(random)
}

/** "Shuffle" that keeps the order — makes queue assertions exact. */
object IdentityShuffle : RandomSource {
    override fun <T> shuffle(list: List<T>): List<T> = list.toList()
}
