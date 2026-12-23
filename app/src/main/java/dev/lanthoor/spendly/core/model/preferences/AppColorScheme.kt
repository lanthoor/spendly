package dev.lanthoor.spendly.core.model.preferences

/** The colour pairs people can choose from, in the order they are shown. The names are stored. */
enum class AppColorScheme {
    INDIGO,
    TEAL,
    PLUM,
    LIME;

    companion object {
        val DEFAULT = INDIGO

        fun fromStringOrDefault(value: String?): AppColorScheme = entries.find { it.name == value } ?: DEFAULT
    }
}
