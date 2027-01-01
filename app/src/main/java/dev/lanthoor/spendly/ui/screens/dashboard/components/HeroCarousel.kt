package dev.lanthoor.spendly.ui.screens.dashboard.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.time.AppClock
import dev.lanthoor.spendly.core.ui.format.formatMonthYear
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.domain.usecase.dashboard.DashboardOverview
import dev.lanthoor.spendly.domain.usecase.dashboard.PeriodTotals
import dev.lanthoor.spendly.ui.components.FittedText
import dev.lanthoor.spendly.ui.screens.dashboard.race.RaceScene
import dev.lanthoor.spendly.ui.theme.spendlyColors
import java.time.YearMonth
import kotlinx.coroutines.launch

private const val YEARS_IN_CENTURY = 100

/** The race grows with the card up to here, which is wider than a phone held upright gives it. */
private val RACE_MAX_WIDTH = 420.dp

/** [subtitle] says what the card covers, where [title] doesn't already. */
private data class HeroCard(val title: String, val subtitle: String?, val totals: PeriodTotals)

/** Month, calendar year and, where it differs, financial year as full-width cards, with a dash and dots underneath. */
@Composable
fun HeroCarousel(overview: DashboardOverview, month: YearMonth, modifier: Modifier = Modifier) {
    val financialYear = stringResource(
        R.string.financial_year_span,
        overview.financialYearStart,
        (overview.financialYearStart + 1) % YEARS_IN_CENTURY
    )
    val cards = listOfNotNull(
        HeroCard(
            title = formatMonthYear(month),
            // Any other month is already named by the title
            subtitle = if (month == AppClock.thisMonth()) stringResource(R.string.label_this_month) else null,
            totals = overview.month
        ),
        HeroCard(month.year.toString(), stringResource(R.string.label_calendar_year), overview.calendarYear),
        overview.financialYear?.let { HeroCard(financialYear, stringResource(R.string.label_financial_year), it) }
    )
    val pagerState = rememberPagerState { cards.size }
    val scope = rememberCoroutineScope()

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 32.dp,
            beyondViewportPageCount = 1
        ) { page ->
            HeroCardView(cards[page], isActive = page == pagerState.currentPage)
        }
        Row {
            cards.forEachIndexed { index, card ->
                PageDot(
                    isCurrent = index == pagerState.currentPage,
                    label = stringResource(R.string.cd_show_card, listOfNotNull(card.title, card.subtitle).joinToString()),
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } }
                )
            }
        }
    }
}

@Composable
private fun PageDot(isCurrent: Boolean, label: String, onClick: () -> Unit) {
    val width by animateDpAsState(if (isCurrent) 24.dp else 8.dp, label = "page dot")
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = label
                selected = isCurrent
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .width(width)
                .height(8.dp)
                .background(
                    if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.spendlyColors.inactiveDot,
                    RoundedCornerShape(4.dp)
                )
        )
    }
}

@Composable
private fun HeroCardView(card: HeroCard, isActive: Boolean) {
    val colors = MaterialTheme.spendlyColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.hero, RoundedCornerShape(24.dp))
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onHero,
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .padding(end = 8.dp)
                    .semantics { heading() }
            )
            card.subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.heroSecondary,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }
        }
        Column(Modifier.semantics(mergeDescendants = true) { }) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.label_balance),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.heroSecondary,
                    modifier = Modifier
                        .align(Alignment.CenterVertically)
                        .padding(end = 8.dp)
                )
                val note = if (card.totals.isEmpty) {
                    stringResource(R.string.empty_no_transactions_title)
                } else {
                    card.totals.keptPercent?.let { stringResource(R.string.percent_kept, it) }
                }
                if (note != null) {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.heroTertiary,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                }
            }
            FittedText(
                text = formatRupees(card.totals.balance),
                style = MaterialTheme.typography.displaySmall,
                color = colors.onHero
            )
        }
        RaceScene(
            income = card.totals.income,
            expenses = card.totals.expenses,
            isActive = isActive,
            modifier = Modifier
                .padding(top = 10.dp)
                .widthIn(max = RACE_MAX_WIDTH)
                .align(Alignment.CenterHorizontally)
        )
    }
}
