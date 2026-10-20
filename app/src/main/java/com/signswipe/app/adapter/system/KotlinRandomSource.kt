package com.signswipe.app.adapter.system

import com.signswipe.core.port.RandomSource
import kotlin.random.Random

class KotlinRandomSource(private val random: Random = Random(System.nanoTime())) : RandomSource {
    override fun <T> shuffle(list: List<T>): List<T> = list.shuffled(random)
}
