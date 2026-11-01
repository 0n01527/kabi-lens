package com.signswipe.core.domain.model

/** Topic of a sign. Order = topic tile order in the prototype. */
enum class Category(val key: String, val emoji: String) {
    FOOD("food", "🍜"),
    TRANSPORT("transport", "🚇"),
    SHOPPING("shopping", "🛍️"),
    HEALTH("health", "💊"),
    SERVICE("service", "✂️"),
    PUBLIC("public", "🚻"),
    SIGHTS("sights", "🏯"),

    /** v1.14: real chain-store signs (Paik's Coffee, E-mart …) as tourists see them. */
    BRANDS("brands", "🏷️"),

    /** v1.3: regional specialties met on a local food course (FR-130). */
    LOCAL("local", "🗺️"),
    ;

    companion object {
        fun fromKey(key: String): Category =
            entries.firstOrNull { it.key == key.lowercase() } ?: throw IllegalArgumentException("Unknown category '$key'")
    }
}
