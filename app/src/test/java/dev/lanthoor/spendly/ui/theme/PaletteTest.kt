package dev.lanthoor.spendly.ui.theme

import androidx.compose.ui.graphics.Color
import dev.lanthoor.spendly.core.model.preferences.AppColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    private fun assertColors(vararg expected: Pair<Color, Long>) = expected.forEachIndexed { index, (actual, value) ->
        assertEquals("Colour $index", Color(value), actual)
    }

    @Test
    fun `light indigo is the approved design`() {
        val (material, spendly) = AppColorScheme.INDIGO.colors(isDark = false).run { material to spendly }
        assertColors(
            material.primary to 0xFF2E3A87,
            material.onPrimary to 0xFFFFFFFF,
            material.primaryContainer to 0xFFE2E3EE,
            material.onPrimaryContainer to 0xFF1B2145,
            material.inversePrimary to 0xFFAAB6FF,
            material.secondary to 0xFF2E3A87,
            material.onSecondary to 0xFFFFFFFF,
            material.secondaryContainer to 0xFFE2E3EE,
            material.onSecondaryContainer to 0xFF1B2145,
            material.tertiary to 0xFFFF9A6B,
            material.onTertiary to 0xFF3A1505,
            material.tertiaryContainer to 0xFFFF9A6B,
            material.onTertiaryContainer to 0xFF3A1505,
            material.background to 0xFFF2F3FB,
            material.onBackground to 0xFF1B2145,
            material.surface to 0xFFFFFFFF,
            material.onSurface to 0xFF1B2145,
            material.surfaceVariant to 0xFFE6E7EB,
            material.onSurfaceVariant to 0xFF565C7E,
            material.surfaceTint to 0x00000000,
            material.surfaceBright to 0xFFFFFFFF,
            material.surfaceDim to 0xFFDCDEE9,
            material.surfaceContainerLowest to 0xFFFFFFFF,
            material.surfaceContainerLow to 0xFFFFFFFF,
            material.surfaceContainer to 0xFFFFFFFF,
            material.surfaceContainerHigh to 0xFFFFFFFF,
            material.surfaceContainerHighest to 0xFFF2F3FB,
            material.inverseSurface to 0xFF1B2145,
            material.inverseOnSurface to 0xFFFFFFFF,
            material.error to 0xFFB3261E,
            material.onError to 0xFFFFFFFF,
            material.errorContainer to 0xFFFBE6E0,
            material.onErrorContainer to 0xFFB3261E,
            material.outline to 0xFF828599,
            material.outlineVariant to 0xFFBBBCC7,
            spendly.hero to 0xFF2E3A87,
            spendly.onHero to 0xFFFFFFFF,
            spendly.heroSecondary to 0xFFD1D4E5,
            spendly.heroTertiary to 0xFFEAEBF3,
            spendly.track to 0xFFE6E7EB,
            spendly.segmentTrack to 0xFFDCDEE9,
            spendly.segmentTrackInSheet to 0xFFDCDEE9,
            spendly.segmentSelected to 0xFFFFFFFF,
            spendly.positive to 0xFF1F6B3A,
            spendly.warning to 0xFF8A6208,
            spendly.over to 0xFFA8471F,
            spendly.toast to 0xFF1B2145,
            spendly.onToast to 0xFFFFFFFF,
            spendly.toastAction to 0xFFAAB6FF,
            spendly.notice to 0xFFFBF0D3,
            spendly.noticeTitle to 0xFF6B4C05,
            spendly.noticeBody to 0xFF5C4A1D,
            spendly.noticeButton to 0xFF4A3808,
            spendly.noticeOutline to 0xFF9C7F36,
            spendly.dangerTile to 0xFFFBE6E0,
            spendly.successTile to 0xFFDFF1E4,
            spendly.previousLine to 0xFF898CA0,
            spendly.budgetLine to 0xFFA9823A,
            spendly.budgetLabel to 0xFF7A5A14,
            spendly.inactiveDot to 0xFF7D81A0,
            spendly.scrim to 0x800A0D20
        )
    }

    @Test
    fun `dark indigo is the approved design`() {
        val (material, spendly) = AppColorScheme.INDIGO.colors(isDark = true).run { material to spendly }
        assertColors(
            material.primary to 0xFFAAB6FF,
            material.onPrimary to 0xFF0F1122,
            material.primaryContainer to 0xFF383D60,
            material.onPrimaryContainer to 0xFFE9EBFA,
            material.inversePrimary to 0xFF2E3A87,
            material.secondary to 0xFFAAB6FF,
            material.onSecondary to 0xFF0F1122,
            material.secondaryContainer to 0xFF383D60,
            material.onSecondaryContainer to 0xFFE9EBFA,
            material.tertiary to 0xFFFF9A6B,
            material.onTertiary to 0xFF3A1505,
            material.tertiaryContainer to 0xFFFF9A6B,
            material.onTertiaryContainer to 0xFF3A1505,
            material.background to 0xFF0F1122,
            material.onBackground to 0xFFE9EBFA,
            material.surface to 0xFF1B1F38,
            material.onSurface to 0xFFE9EBFA,
            material.surfaceVariant to 0xFF383C53,
            material.onSurfaceVariant to 0xFFA5AACB,
            material.surfaceTint to 0x00000000,
            material.surfaceBright to 0xFF383C53,
            material.surfaceDim to 0xFF0F1122,
            material.surfaceContainerLowest to 0xFF0F1122,
            material.surfaceContainerLow to 0xFF1B1F38,
            material.surfaceContainer to 0xFF1B1F38,
            material.surfaceContainerHigh to 0xFF1B1F38,
            material.surfaceContainerHighest to 0xFF0F1122,
            material.inverseSurface to 0xFFE9EBFA,
            material.inverseOnSurface to 0xFF0F1122,
            material.error to 0xFFFF6B6B,
            material.onError to 0xFF0F1122,
            material.errorContainer to 0xFF463949,
            material.onErrorContainer to 0xFFFF6B6B,
            material.outline to 0xFF8C8FA3,
            material.outlineVariant to 0xFF595C72,
            spendly.hero to 0xFF2E3A87,
            spendly.onHero to 0xFFFFFFFF,
            spendly.heroSecondary to 0xFFD1D4E5,
            spendly.heroTertiary to 0xFFEAEBF3,
            spendly.track to 0xFF383C53,
            spendly.segmentTrack to 0xFF1B1F38,
            spendly.segmentTrackInSheet to 0xFF0F1122,
            spendly.segmentSelected to 0xFF55586E,
            spendly.positive to 0xFF84D29F,
            spendly.warning to 0xFFE6BE58,
            spendly.over to 0xFFF3A07A,
            spendly.toast to 0xFFE9EBFA,
            spendly.onToast to 0xFF0F1122,
            spendly.toastAction to 0xFF2E3A87,
            spendly.notice to 0xFF37301A,
            spendly.noticeTitle to 0xFFEFCF7C,
            spendly.noticeBody to 0xFFDCCB9A,
            spendly.noticeButton to 0xFFF6E7BD,
            spendly.noticeOutline to 0xFFA98A3B,
            spendly.dangerTile to 0xFF463949,
            spendly.successTile to 0xFF30434D,
            spendly.previousLine to 0xFF7A7D92,
            spendly.budgetLine to 0xFFC9A24E,
            spendly.budgetLabel to 0xFFE3C376,
            spendly.inactiveDot to 0xFF878AA0,
            spendly.scrim to 0x99050713
        )
    }

    @Test
    fun `the other schemes are mixed the way the design was`() {
        val teal = AppColorScheme.TEAL.colors(isDark = true)
        val plum = AppColorScheme.PLUM.colors(isDark = false)
        val lime = AppColorScheme.LIME.colors(isDark = true)
        assertColors(
            teal.material.primaryContainer to 0xFF2E4D46,
            teal.material.outline to 0xFF889895,
            teal.spendly.track to 0xFF334744,
            teal.spendly.segmentSelected to 0xFF50635F,
            plum.material.primaryContainer to 0xFFE8E1E6,
            plum.material.outlineVariant to 0xFFC2B9C0,
            plum.spendly.segmentTrack to 0xFFE6DDE2,
            plum.spendly.heroSecondary to 0xFFDCCFD8,
            lime.spendly.hero to 0xFF33382F,
            lime.spendly.dangerTile to 0xFF483A31
        )
    }

    @Test
    fun `text can be read in every scheme`() {
        AppColorScheme.entries.forEach { scheme ->
            listOf(false, true).forEach { isDark ->
                val material = scheme.colors(isDark).material
                val extra = scheme.colors(isDark).spendly
                listOf(
                    material.onBackground to material.background,
                    material.onSurface to material.surface,
                    material.onSurfaceVariant to material.background,
                    material.onSurfaceVariant to material.surface,
                    material.onSurfaceVariant to material.surfaceVariant,
                    material.primary to material.background,
                    material.primary to material.surface,
                    material.onPrimary to material.primary,
                    material.onPrimaryContainer to material.primaryContainer,
                    material.primary to material.primaryContainer,
                    material.onTertiary to material.tertiary,
                    material.error to material.surface,
                    material.error to material.background,
                    material.onError to material.error,
                    extra.onHero to extra.hero,
                    extra.heroSecondary to extra.hero,
                    extra.onToast to extra.toast,
                    extra.toastAction to extra.toast,
                    extra.positive to material.surface,
                    extra.over to material.surface,
                    extra.warning to material.surface,
                    material.onSurface to extra.segmentSelected
                ).forEachIndexed { index, (text, background) ->
                    val ratio = contrastRatio(text, background)
                    assertTrue("$scheme dark=$isDark pair $index is $ratio", ratio >= 4.5f)
                }
            }
        }
    }

    @Test
    fun `outlines and lines that carry meaning can be seen in every scheme`() {
        val faint = AppColorScheme.entries.flatMap { scheme ->
            listOf(false, true).flatMap { isDark ->
                val material = scheme.colors(isDark).material
                val extra = scheme.colors(isDark).spendly
                listOf(
                    "outline on background" to (material.outline to material.background),
                    "outline on surface" to (material.outline to material.surface),
                    "previous line" to (extra.previousLine to material.surface),
                    "budget line" to (extra.budgetLine to material.surface),
                    "inactive dot" to (extra.inactiveDot to material.background),
                    "notice outline" to (extra.noticeOutline to extra.notice)
                ).mapNotNull { (name, pair) ->
                    val ratio = contrastRatio(pair.first, pair.second)
                    "$scheme dark=$isDark $name is $ratio".takeIf { ratio < 3f }
                }
            }
        }
        assertEquals(emptyList<String>(), faint)
    }
}
