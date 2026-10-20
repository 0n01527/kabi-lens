package com.signswipe.core

/**
 * Pure-Kotlin core of Sign Swipe (domain + ports + use cases).
 * This module must never depend on Android (enforced by ArchitectureTest). See DESIGN.md §2.
 */
object CoreModule {
    const val NAME = "sign-swipe-core"
}
