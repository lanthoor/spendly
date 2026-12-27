package dev.lanthoor.spendly.ui.screens.analytics.components.canvas

/** What the chart says as a whole, then the chosen month if there is one. */
internal fun lineChartDescription(intro: String, hint: String, chosen: String?): String =
    listOf(intro, chosen ?: hint).joinToString(" ")
