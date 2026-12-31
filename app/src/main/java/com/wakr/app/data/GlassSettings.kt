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

// Old installations had a single, lighter glass renderer. Classic keeps the last preset.
enum class GlassPreset(val key: String) { LIGHT("light"), LIQUID("liquid") }

data class GlassSettings(
    val enabled: Boolean = false,
    val tint: Int = 32,
    val frost: Int = 55,
    val disabled: Set<String> = emptySet(),
    val preset: GlassPreset = GlassPreset.LIGHT,
) {
    fun applies(part: GlassPart) = enabled && part.key !in disabled

    fun full(part: GlassPart) = preset == GlassPreset.LIQUID && applies(part)

    fun choose(value: GlassPreset?) = copy(enabled = value != null, preset = value ?: preset)

    fun withPart(part: GlassPart, on: Boolean) =
        copy(disabled = if (on) disabled - part.key else disabled + part.key)
}
