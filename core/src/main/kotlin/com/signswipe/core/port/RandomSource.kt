package com.signswipe.core.port

import com.signswipe.core.domain.learning.Shuffler

/** Randomness behind a port so sessions are reproducible in tests (DESIGN §8.4). */
interface RandomSource : Shuffler
