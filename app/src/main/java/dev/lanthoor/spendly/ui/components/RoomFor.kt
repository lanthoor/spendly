package dev.lanthoor.spendly.ui.components

/** The share of a row that its words keep, however long the amount beside them. */
private const val WORDS_SHARE = 0.45f

/** Whether an amount [amount] wide fits beside its words in a row [row] wide, rather than under them. */
internal fun fitsBeside(amount: Int, row: Int, gap: Int): Boolean = row - amount - gap >= row * WORDS_SHARE

/** Whether two cards, the wider one [widest] wide, fit side by side in [row], rather than one over the other. */
internal fun fitSideBySide(widest: Int, row: Int, gap: Int): Boolean = widest <= (row - gap) / 2
