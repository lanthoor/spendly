package dev.lanthoor.spendly.ui.screens.editor

/** How Add arranges itself in the room it has. */
internal enum class AddLayout {
    /** The keypad and Save stay at the bottom, with the rest above them. */
    KEYPAD_AT_BOTTOM,

    /** Too short for that, as with very large text: the keypad scrolls with the rest, under the amount. */
    KEYPAD_SCROLLS,

    /** About as wide as tall or wider, with room for both: the keypad and Save go beside the rest. */
    SIDE_BY_SIDE
}

/** Under this, a half is too narrow for the header, which then goes across both. */
internal const val NARROW_HALVES_DP = 560f

private const val KEYPAD_AND_HEADER_DP = 350f

/** What the amount and a look at the categories need at normal text size. */
private const val SMALLEST_FORM_DP = 100f

/** Sizes are in dp, without the system bars and the phone's keyboard. */
internal fun addLayout(width: Float, height: Float, fontScale: Float): AddLayout = when {
    width > height || (width >= NARROW_HALVES_DP && width > height * 0.8f) -> AddLayout.SIDE_BY_SIDE
    height - KEYPAD_AND_HEADER_DP < SMALLEST_FORM_DP * fontScale -> AddLayout.KEYPAD_SCROLLS
    else -> AddLayout.KEYPAD_AT_BOTTOM
}
