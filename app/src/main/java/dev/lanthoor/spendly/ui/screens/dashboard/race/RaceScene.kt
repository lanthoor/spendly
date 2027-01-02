package dev.lanthoor.spendly.ui.screens.dashboard.race

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.ui.components.FittedText
import dev.lanthoor.spendly.ui.components.fitSideBySide
import dev.lanthoor.spendly.ui.theme.spendlyColors
import kotlin.math.roundToInt

private const val LANE_TOP = 48f
internal const val LANE_HEIGHT = 78f
private const val TORTOISE_HEAD = 34f
private const val HARE_HEAD = 28f
private const val HARE_HEAD_TURNED = 18f
private const val MILLIS = 1000f

/** A callout's room at each side, and what its arrow takes of the amount's line. */
private val CALLOUT_SIDES = 11.dp
private val ARROW_AND_GAP = 15.dp
private val CalloutIncome = Color(0xFF1F6B3A)
private val CalloutExpense = Color(0xFFB3261E)
private val CalloutLabel = Color(0xFF4B5070)
private val BubbleColor = Color(0xFFF6CF74)
private val BubbleText = Color(0xFF3B2A04)

/** True when the phone's "Remove animations" setting (or animator duration off) is on. */
private fun areAnimationsOff(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** Seconds since the scene started moving, or null while it should stand still. */
@Composable
private fun rememberRaceClock(isActive: Boolean): State<Float?> {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    return produceState<Float?>(initialValue = null, isActive, context, lifecycle) {
        if (!isActive) return@produceState
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (areAnimationsOff(context)) {
                value = null
                return@repeatOnLifecycle
            }
            val offset = (value ?: 0f) * MILLIS
            var start = -1L
            while (true) {
                withInfiniteAnimationFrameMillis { now ->
                    if (start < 0) start = now
                    value = (now - start + offset) / MILLIS
                }
            }
        }
    }
}

/** Income as a tortoise and expenses as a hare, racing in one lane with their amounts above them. */
@Composable
fun RaceScene(
    income: Long,
    expenses: Long,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val mood = raceMood(income, expenses)
    val positions = remember(income, expenses) { racePositions(income, expenses) }
    val clock = rememberRaceClock(isActive)
    val hero = MaterialTheme.spendlyColors.hero
    val sceneColors = remember(hero) { sceneColors(hero) }
    val description = when (mood) {
        RaceMood.FRIENDS -> stringResource(R.string.cd_race_friends)
        RaceMood.COMFORTABLE ->
            stringResource(R.string.cd_race_comfortable, formatRupees(income), formatRupees(expenses))

        RaceMood.CLOSE ->
            stringResource(R.string.cd_race_close, formatRupees(income), formatRupees(expenses))

        RaceMood.EXPENSES_AHEAD ->
            stringResource(R.string.cd_race_expenses_ahead, formatRupees(income), formatRupees(expenses))
    }
    val hareHead = positions.hare + if (mood == RaceMood.EXPENSES_AHEAD) HARE_HEAD_TURNED else HARE_HEAD

    Column(modifier.clearAndSetSemantics { contentDescription = description }) {
        Callouts(
            income = income,
            expenses = expenses,
            tortoiseTarget = positions.tortoise + TORTOISE_HEAD,
            hareTarget = hareHead,
            // Friends have no amounts to show, but the card keeps the height of the others
            modifier = Modifier.alpha(if (mood == RaceMood.FRIENDS) 0f else 1f)
        )
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val unit = maxWidth / LANE_WIDTH
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(unit * LANE_HEIGHT)
            ) {
                drawScene(mood, positions, sceneColors, clock.value)
            }
            if (mood == RaceMood.EXPENSES_AHEAD) {
                TeaseBubble(
                    clock = clock,
                    modifier = Modifier.offset(x = unit * (positions.hare - 76f), y = unit * 5f)
                )
            }
        }
    }
}

/** The colours of the scene on a card of the colour [hero]. */
internal fun sceneColors(hero: Color) = SceneColors(
    background = hero,
    hills = lerp(hero, Color.White, 0.11f),
    ground = lerp(hero, Color.White, 0.3f),
    grass = lerp(hero, Color.White, 0.36f),
    pebbles = lerp(hero, Color.White, 0.24f),
    dust = lerp(hero, Color.White, 0.7f)
)

/** The lane across the whole width, at [seconds] into the race or standing still. */
internal fun DrawScope.drawScene(mood: RaceMood, positions: RacePositions, colors: SceneColors, seconds: Float?) {
    val scale = size.width / LANE_WIDTH
    withTransform({
        // The hills are wider than the lane, so cut them off at the sides
        clipRect(0f, -size.height, size.width, size.height * 2)
        scale(scale, scale, Offset.Zero)
        translate(0f, -LANE_TOP)
    }) {
        if (mood == RaceMood.FRIENDS) {
            drawFriends(colors, seconds)
        } else {
            drawRace(mood, positions, colors, seconds)
        }
    }
}

@Composable
private fun TeaseBubble(clock: State<Float?>, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.race_too_slow),
        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
        color = BubbleText,
        maxLines = 1,
        modifier = modifier
            .graphicsLayer {
                val scale = bubbleScale(clock.value)
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(1f, 1f)
            }
            .drawBehind {
                val tail = Path().apply {
                    moveTo(size.width - 18.dp.toPx(), size.height - 6.dp.toPx())
                    lineTo(size.width + 1.dp.toPx(), size.height + 7.dp.toPx())
                    lineTo(size.width - 4.dp.toPx(), size.height - 9.dp.toPx())
                    close()
                }
                drawPath(tail, BubbleColor)
            }
            .background(BubbleColor, RoundedCornerShape(12.dp))
            .padding(horizontal = 9.dp, vertical = 3.dp)
    )
}

/** Both amounts, each pointing at its animal. They move apart when the animals are close together. */
@Composable
private fun Callouts(
    income: Long,
    expenses: Long,
    tortoiseTarget: Float,
    hareTarget: Float,
    modifier: Modifier = Modifier
) {
    var tortoisePointer by remember { mutableFloatStateOf(0f) }
    var harePointer by remember { mutableFloatStateOf(0f) }
    val measurer = rememberTextMeasurer()
    val amountStyle = calloutAmountStyle()
    val labelStyle = calloutLabelStyle()
    val labels = listOf(stringResource(R.string.label_income), stringResource(R.string.label_expenses))
    Layout(
        content = {
            Callout(stringResource(R.string.label_income), income, isIncome = true) { tortoisePointer }
            Callout(stringResource(R.string.label_expenses), expenses, isIncome = false) { harePointer }
        },
        modifier = modifier.fillMaxWidth()
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val gap = 6.dp.roundToPx()
        fun wide(text: String, style: TextStyle) = measurer.measure(text, style, maxLines = 1).size.width
        val widest = maxOf(
            listOf(income, expenses).maxOf { wide(formatRupees(it), amountStyle) + ARROW_AND_GAP.roundToPx() },
            labels.maxOf { wide(it, labelStyle) }
        ) + CALLOUT_SIDES.roundToPx() * 2
        if (!fitSideBySide(widest, width, gap)) {
            // Long amounts or large text: one over the other, each across the whole card
            val full = Constraints.fixedWidth(width)
            val (first, second) = measurables.map { it.measure(full) }
            tortoisePointer = Float.NaN
            harePointer = Float.NaN
            return@Layout layout(width, first.height + second.height) {
                first.placeRelative(0, 0)
                second.placeRelative(0, first.height)
            }
        }
        val child = constraints.copy(minWidth = 0, minHeight = 0, maxWidth = (width - gap) / 2)
        val (tortoise, hare) = measurables.map { it.measure(child) }
        val unit = width / LANE_WIDTH
        val places = placeCallouts(
            width = width,
            gap = gap,
            tortoiseTarget = tortoiseTarget * unit,
            hareTarget = hareTarget * unit,
            tortoiseWidth = tortoise.width,
            hareWidth = hare.width
        )
        tortoisePointer = tortoiseTarget * unit - places.tortoise
        harePointer = hareTarget * unit - places.hare
        layout(width, maxOf(tortoise.height, hare.height)) {
            tortoise.placeRelative(places.tortoise.roundToInt(), 0)
            hare.placeRelative(places.hare.roundToInt(), 0)
        }
    }
}

@Composable
private fun Callout(label: String, amount: Long, isIncome: Boolean, pointer: () -> Float) {
    val color = if (isIncome) CalloutIncome else CalloutExpense
    Column(
        modifier = Modifier
            .padding(bottom = 7.dp)
            .drawBehind {
                val half = 6.dp.toPx()
                val edge = 16.dp.toPx()
                val target = pointer()
                if (target.isNaN()) return@drawBehind
                val base = target.coerceIn(edge, (size.width - edge).coerceAtLeast(edge))
                val tip = target.coerceIn(base - edge, base + edge)
                val arrow = Path().apply {
                    moveTo(base - half, size.height - 3.dp.toPx())
                    lineTo(tip, size.height + 7.dp.toPx())
                    lineTo(base + half, size.height - 3.dp.toPx())
                    close()
                }
                drawPath(arrow, Color.White)
            }
            .background(Color.White, RoundedCornerShape(11.dp))
            .padding(horizontal = CALLOUT_SIDES, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = calloutLabelStyle(),
            color = CalloutLabel,
            maxLines = 1
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            DirectionArrow(isUp = isIncome, color = color)
            FittedText(text = formatRupees(amount), style = calloutAmountStyle(), color = color)
        }
    }
}

@Composable
private fun calloutLabelStyle() = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, lineHeight = 14.sp)

@Composable
private fun calloutAmountStyle() =
    MaterialTheme.typography.labelLarge.copy(fontSize = 15.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.Bold)

@Composable
private fun DirectionArrow(isUp: Boolean, color: Color) {
    Box(
        Modifier
            .height(13.dp)
            .padding(horizontal = 5.dp)
            .drawBehind {
                val head = 4.dp.toPx()
                val stroke = 2.2.dp.toPx()
                val tipY = if (isUp) stroke / 2 else size.height - stroke / 2
                val backY = if (isUp) tipY + head else tipY - head
                val cap = StrokeCap.Round
                drawLine(color, Offset(0f, stroke / 2), Offset(0f, size.height - stroke / 2), stroke, cap)
                drawLine(color, Offset(-head, backY), Offset(0f, tipY), stroke, cap)
                drawLine(color, Offset(head, backY), Offset(0f, tipY), stroke, cap)
            }
    )
}
