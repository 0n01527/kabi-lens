package com.signswipe.core

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Guards the hexagonal boundaries described in DESIGN.md §2.3. */
class ArchitectureTest {
    private val sources = File("src/main/kotlin").walkTopDown().filter { it.extension == "kt" }.toList()

    @Test fun `core sources exist`() {
        assertTrue(sources.isNotEmpty(), "run from the :core module directory")
    }

    @Test fun `core never imports Android`() {
        val offenders = sources.filter { f -> f.readLines().any { it.startsWith("import android.") || it.startsWith("import androidx.") } }
        assertTrue(offenders.isEmpty(), "Android imports in core: $offenders")
    }

    @Test fun `domain does not depend on ports or application layer`() {
        val offenders = sources.filter { "/domain/" in it.invariantSeparatorsPath }
            .filter { f -> f.readLines().any { it.startsWith("import com.signswipe.core.port") || it.startsWith("import com.signswipe.core.application") } }
        assertTrue(offenders.isEmpty(), "domain must stay pure: $offenders")
    }

    @Test fun `core does not read the system clock or global random directly`() {
        val banned = listOf("System.currentTimeMillis", "Instant.now()", "LocalDate.now()", "Random.Default", "Math.random")
        val offenders = sources.filter { f -> val t = f.readText(); banned.any { it in t } }
        assertTrue(offenders.isEmpty(), "use the Clock / RandomSource ports instead: $offenders")
    }
}
