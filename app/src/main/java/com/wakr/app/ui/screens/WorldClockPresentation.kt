package com.wakr.app.ui.screens

import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.staticCompositionLocalOf

/** Hoisted above responsive layout branches so fold/unfold preserves the same viewport. */
internal class WorldClockPresentation(val grid: LazyGridState, val collapse: MutableFloatState) {
    // Shared by both layouts. Keep previews out of the clock store and all alarm calculations.
    var expanded by mutableStateOf(false)
    var steps by mutableIntStateOf(0)
        private set

    fun move(value: Int) { steps = value.coerceIn(-96, 96) }

    fun closePreview() {
        steps = 0
        expanded = false
    }

    val deletionSelection = androidx.compose.runtime.mutableStateOf(emptySet<String>())
    val deletionConfirmation = androidx.compose.runtime.mutableStateOf(false)
}
internal val LocalWorldClockPresentation = staticCompositionLocalOf<WorldClockPresentation> {
    error("World clock presentation must be provided by ClockApp")
}
