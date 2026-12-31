package com.wakr.app.data

// Stable preference keys survive a later reordering of the appearance menu.
enum class GlassPart(val key: String, val title: String) {
    DOCK("dock", "Navigation dock"),
    ADD("add", "Floating add button"),
    CONTROLS("controls", "Buttons and controls"),
    DIALOG("dialog", "Dialogs"),
    SHEET("sheet", "Bottom sheets"),
    ACTIVE("active", "Active alarm cards"),
    INACTIVE("inactive", "Inactive alarm cards"),
    NEXT("next", "Next alarm"),
    LABEL("label", "Bell and name pills"),
    FACE("face", "Clock faces and dials"),
    WORLD("world", "World clock cards"),
}

data class GlassSettings(
    val enabled: Boolean = false,
    val tint: Int = 32,
    val frost: Int = 55,
    val disabled: Set<String> = emptySet(),
) {
    fun applies(part: GlassPart) = enabled && part.key !in disabled

    fun withPart(part: GlassPart, on: Boolean) =
        copy(disabled = if (on) disabled - part.key else disabled + part.key)
}
