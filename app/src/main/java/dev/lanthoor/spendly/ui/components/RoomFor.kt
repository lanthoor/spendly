package dev.lanthoor.spendly.ui.components

/** The share of a row that its words keep, however long the amount beside them. */
private const val WORDS_SHARE = 0.45f

/**
 * Whether an amount [amount] wide fits beside its words in a row [row] wide, rather than under them.
 * The words are also left room for their longest one, [longestWord] wide.
 */
internal fun fitsBeside(amount: Int, row: Int, gap: Int, longestWord: Int = 0): Boolean =
    row - amount - gap >= maxOf(row * WORDS_SHARE, longestWord.toFloat())

/** Whether two cards, the wider one [widest] wide, fit side by side in [row], rather than one over the other. */
internal fun fitSideBySide(widest: Int, row: Int, gap: Int): Boolean = widest <= (row - gap) / 2
