package dev.lanthoor.spendly.ui.screens.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.finance.RecentTransaction
import dev.lanthoor.spendly.core.model.preferences.AiEnrichmentSettings
import dev.lanthoor.spendly.core.model.preferences.isOffered
import dev.lanthoor.spendly.core.model.preferences.isRateLimited
import dev.lanthoor.spendly.core.model.preferences.AiModelAvailability
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.core.ui.format.toLocalDate
import dev.lanthoor.spendly.domain.model.Category
import dev.lanthoor.spendly.ui.components.ChoiceChip
import dev.lanthoor.spendly.ui.components.ClearOfFloatingBar
import dev.lanthoor.spendly.ui.components.EmptyState
import dev.lanthoor.spendly.ui.components.LoadFailedState
import dev.lanthoor.spendly.ui.components.LoadingIndicator
import dev.lanthoor.spendly.ui.components.LocalToaster
import dev.lanthoor.spendly.ui.components.MainTitleBar
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SecondaryButton
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpokenRecovery
import dev.lanthoor.spendly.ui.components.TransactionRow
import dev.lanthoor.spendly.ui.components.WithoutFloatingBar
import dev.lanthoor.spendly.ui.components.dayHeading
import dev.lanthoor.spendly.ui.components.fieldName
import dev.lanthoor.spendly.ui.components.floatingBarPadding
import dev.lanthoor.spendly.ui.components.rememberFieldState
import dev.lanthoor.spendly.ui.components.shortDay
import dev.lanthoor.spendly.ui.screens.transactions.components.CategoryFilterSheet
import dev.lanthoor.spendly.ui.screens.transactions.components.FilterSheet
import dev.lanthoor.spendly.ui.screens.transactions.components.SmsReviewFinishedCard
import dev.lanthoor.spendly.ui.screens.transactions.components.SmsReviewHeader
import dev.lanthoor.spendly.ui.screens.transactions.components.SmsReviewRow
import dev.lanthoor.spendly.ui.screens.transactions.components.label
import dev.lanthoor.spendly.ui.screens.transactions.components.rememberTapGuard
import kotlinx.coroutines.delay

private const val FOUND_PAUSE_MILLIS = 1_000L

/** A window lower than this, such as a phone on its side, has little room left for the list. */
private val SHORT_WINDOW = 480.dp

private enum class OpenSheet { FILTERS, CATEGORIES }

/** Every expense and income by day, with search and filters. */
@Composable
fun TransactionListScreen(
    onAddTransaction: () -> Unit,
    onOpenTransaction: (RecentTransaction) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TransactionListViewModel = hiltViewModel()
) {
    val state by viewModel.transactionListState.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val aiSettings by viewModel.aiSettings.collectAsStateWithLifecycle()
    val isEnriching by viewModel.isEnrichmentRunning.collectAsStateWithLifecycle()
    var openSheet by rememberSaveable { mutableStateOf<OpenSheet?>(null) }
    val success = state as? TransactionListUiState.Success

    EnrichmentToasts(viewModel)

    BoxWithConstraints(modifier) {
        val isShort = maxHeight < SHORT_WINDOW
        // The keyboard leaves a short window room for little but the search field and what it finds
        val isTyping = isShort && WindowInsets.ime.getBottom(LocalDensity.current) > 0
        // A short window has no row to spare for the title, so the search field shares it
        val isSearchInTitleRow = isShort && success?.allTransactions?.isNotEmpty() == true

        val title = stringResource(R.string.nav_transactions)
        val actions: @Composable () -> Unit = {
            if (aiSettings.isOffered() && aiSettings.enabled) {
                AiDetailsButton(
                    settings = aiSettings,
                    isRunning = isEnriching,
                    onRun = { success?.let { viewModel.enrichTransactions(it.transactions) } }
                )
            }
            FilterButton(filters.hasSheetFilters, onClick = { openSheet = OpenSheet.FILTERS })
        }

        Column(Modifier.fillMaxSize()) {
            if (!isSearchInTitleRow) MainTitleBar(title) { actions() }
            val current = state
            SpokenRecovery(hasFailed = current is TransactionListUiState.Error, hasLoaded = current is TransactionListUiState.Success)
            when (current) {
                is TransactionListUiState.Loading ->
                    LoadingIndicator(message = stringResource(R.string.msg_loading_transactions))

                is TransactionListUiState.Error ->
                    LoadFailedState(stringResource(R.string.error_loading_transactions), viewModel::refresh)

                is TransactionListUiState.Success -> if (current.allTransactions.isEmpty()) {
                    EmptyState(
                        title = stringResource(R.string.empty_no_transactions_title),
                        description = stringResource(R.string.empty_no_transactions_desc)
                    ) {
                        PrimaryButton(stringResource(R.string.button_add_a_transaction), onAddTransaction)
                    }
                } else {
                    Row(
                        modifier = if (isShort) Modifier.statusBarsPadding().heightIn(min = 52.dp) else Modifier,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isShort && !isTyping) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                modifier = Modifier.padding(start = 16.dp).semantics { heading() }
                            )
                        }
                        SearchField(filters.query, viewModel::setQuery, Modifier.weight(1f))
                        if (isShort && !isTyping) actions()
                    }
                    val chips: @Composable () -> Unit = {
                        FilterChips(
                            filters = filters,
                            categories = current.allCategories,
                            onTypeSelected = viewModel::setTransactionType,
                            onCategoryClick = { openSheet = OpenSheet.CATEGORIES }
                        )
                    }
                    if (!isShort) chips()
                    ClearOfFloatingBar {
                        TransactionList(
                            state = current,
                            filters = filters,
                            viewModel = viewModel,
                            onOpenTransaction = onOpenTransaction,
                            // In a short window they scroll away with the list, and make way for the keyboard
                            chips = if (isShort && !isTyping) chips else null
                        )
                    }
                }
            }
        }
    }

    if (success != null) {
        when (openSheet) {
            OpenSheet.FILTERS -> FilterSheet(
                filters = filters,
                categories = success.allCategories,
                countMatching = { draft ->
                    TransactionFiltering.filter(
                        transactions = success.allTransactions,
                        filters = draft,
                        titleOf = { success.titles[it.key] ?: it.note },
                        namesOf = TransactionFiltering.categoryAndAccount(success.allCategories, success.allAccounts)
                    ).size
                },
                onApply = {
                    viewModel.applyFilters(it)
                    openSheet = null
                },
                onClear = {
                    viewModel.applyFilters(TransactionFilters())
                    openSheet = null
                },
                onDismiss = { openSheet = null }
            )

            OpenSheet.CATEGORIES -> CategoryFilterSheet(
                selected = filters.categories,
                categories = success.allCategories,
                onApply = {
                    viewModel.setCategories(it)
                    openSheet = null
                },
                onDismiss = { openSheet = null }
            )

            null -> Unit
        }
    }
}

@Composable
private fun TransactionList(
    state: TransactionListUiState.Success,
    filters: TransactionFilters,
    viewModel: TransactionListViewModel,
    onOpenTransaction: (RecentTransaction) -> Unit,
    chips: (@Composable () -> Unit)?
) {
    if (state.transactions.isEmpty() && filters.isActive) {
        chips?.let { WithoutFloatingBar(it) }
        NoMatches(filters, onClearSearch = { viewModel.setQuery("") }, onClearAll = viewModel::clearAllFilters)
        return
    }
    val categories = remember(state.allCategories) { state.allCategories.associateBy { it.id } }
    val accounts = remember(state.allAccounts) { state.allAccounts.associateBy { it.id } }

    fun titleOf(transaction: RecentTransaction) = state.titles[transaction.key] ?: transaction.note

    @Composable
    fun details(transaction: RecentTransaction): String {
        val category = categories[transaction.categoryId]?.name
            ?: stringResource(R.string.label_unknown_category)
        val account = accounts[transaction.accountId]?.name ?: return category
        // A row with no note of its own is titled by its category, which then needn't be said twice
        if (titleOf(transaction).equals(category, ignoreCase = true)) return account
        return stringResource(R.string.two_details, category, account)
    }

    val review = state.review.takeUnless { filters.isActive }
    val waiting = (review as? SmsReviewState.Waiting)?.transactions.orEmpty()
    val skippedSoFar = (review as? SmsReviewState.Waiting)?.skipped ?: 0
    val mayTap = rememberTapGuard(waiting.map { it.key })
    // What TalkBack says after a choice: the row that had its attention is gone by then
    var spoken by remember { mutableStateOf("") }
    val resources = LocalResources.current

    fun nextWords(next: RecentTransaction, left: Int): String {
        val amount = formatRupees(next.amount)
        return resources.getString(
            R.string.sms_next_to_check,
            titleOf(next),
            if (next.isIncome) resources.getString(R.string.amount_received, amount) else amount,
            resources.getQuantityString(R.plurals.sms_to_check, left, left)
        )
    }

    // Undo and Check skipped bring rows back, which are only known once they are here
    var sayFirst by remember { mutableStateOf(false) }
    LaunchedEffect(waiting) {
        if (sayFirst && waiting.isNotEmpty()) {
            spoken = nextWords(waiting.first(), waiting.size)
            sayFirst = false
        }
    }

    fun sayWhatFollows(chosen: RecentTransaction, skippedNow: Int) {
        val index = waiting.indexOfFirst { it.key == chosen.key }
        val rest = waiting.filterNot { it.key == chosen.key }
        val next = rest.getOrNull(index) ?: rest.lastOrNull()
        val skipped = skippedSoFar + skippedNow
        spoken = when {
            next != null -> nextWords(next, rest.size)

            skipped > 0 -> resources.getQuantityString(R.plurals.sms_skipped, skipped, skipped)
            else -> resources.getString(R.string.msg_all_sms_checked)
        }
    }

    // Outside the list, so that it is there however far down the choice was made
    Box(
        Modifier.size(1.dp).semantics {
            contentDescription = spoken
            liveRegion = LiveRegionMode.Polite
        }
    )

    LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = floatingBarPadding()) {
        // One item whatever it holds, so that the list never keeps what is new at its top out of sight
        item(key = "top") {
            // Not without height, or the list would hold its place by the item below
            Spacer(Modifier.height(1.dp))
            chips?.invoke()
            if (filters.isActive) {
                FoundCount(state.transactions.size)
            } else {
                val cardModifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp)
                when (review) {
                    is SmsReviewState.Waiting -> SmsReviewHeader(
                        count = waiting.size,
                        onConfirmAll = {
                            if (mayTap()) {
                                spoken = if (skippedSoFar > 0) {
                                    resources.getQuantityString(R.plurals.sms_skipped, skippedSoFar, skippedSoFar)
                                } else {
                                    resources.getString(R.string.msg_all_sms_checked)
                                }
                                viewModel.confirmReviews(waiting)
                            }
                        },
                        modifier = cardModifier
                    )

                    is SmsReviewState.Finished -> SmsReviewFinishedCard(
                        skipped = review.skipped,
                        onUndo = {
                            sayFirst = true
                            viewModel.undoLastReview()
                        },
                        onReviewSkipped = {
                            sayFirst = true
                            viewModel.reviewSkipped()
                        },
                        modifier = cardModifier
                    )

                    else -> Unit
                }
            }
        }
        items(waiting, key = { "review:${it.key}" }, contentType = { "review" }) { transaction ->
            SmsReviewRow(
                title = titleOf(transaction),
                amount = transaction.amount,
                isIncome = transaction.isIncome,
                details = stringResource(
                    R.string.two_details,
                    shortDay(transaction.date.toLocalDate()),
                    details(transaction)
                ),
                onConfirm = {
                    if (mayTap()) {
                        sayWhatFollows(transaction, skippedNow = 0)
                        viewModel.confirmReviews(listOf(transaction))
                    }
                },
                onChange = { if (mayTap()) onOpenTransaction(transaction) },
                onSkip = {
                    if (mayTap()) {
                        sayWhatFollows(transaction, skippedNow = 1)
                        viewModel.skipReview(transaction)
                    }
                },
                modifier = Modifier.animateItem().padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
        }
        state.days.forEach { day ->
            item(key = day.date.toString(), contentType = "day") { DayHeader(day) }
            items(day.transactions, key = { it.key }, contentType = { "transaction" }) { transaction ->
                TransactionRow(
                    title = state.titles[transaction.key] ?: transaction.note,
                    subtitle = details(transaction),
                    amount = transaction.amount,
                    isIncome = transaction.isIncome,
                    category = categories[transaction.categoryId],
                    isFromSms = transaction.isFromSms,
                    horizontalPadding = 16.dp,
                    onClick = { onOpenTransaction(transaction) },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }
}

/** Says what to change, which depends on whether search words, filters or both are hiding everything. */
@Composable
private fun NoMatches(filters: TransactionFilters, onClearSearch: () -> Unit, onClearAll: () -> Unit) {
    val hasQuery = filters.query.isNotBlank()
    val isSearchOnly = hasQuery && !filters.hasSheetFilters
    EmptyState(
        title = stringResource(R.string.empty_no_matching_transactions_title),
        description = stringResource(
            when {
                isSearchOnly -> R.string.empty_no_matching_search_desc
                hasQuery -> R.string.empty_no_matching_search_and_filters_desc
                else -> R.string.empty_no_matching_transactions_desc
            }
        ),
        // Stays above the keyboard, where its button can be reached while still typing
        modifier = Modifier.imePadding(),
        isAnnounced = true
    ) {
        if (isSearchOnly) {
            SecondaryButton(stringResource(R.string.cd_clear_search), onClearSearch)
        } else {
            SecondaryButton(stringResource(R.string.button_clear_filters), onClearAll)
        }
    }
}

/** How many transactions the search and filters leave. */
@Composable
private fun FoundCount(count: Int) {
    val found = pluralStringResource(R.plurals.transactions_found, count, count)
    // Said once typing pauses, rather than after every letter
    var spoken by remember { mutableStateOf("") }
    LaunchedEffect(found) {
        delay(FOUND_PAUSE_MILLIS)
        spoken = found
    }
    Text(
        text = found,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 10.dp)
            .clearAndSetSemantics {
                contentDescription = spoken
                liveRegion = LiveRegionMode.Polite
            }
    )
}

@Composable
private fun DayHeader(day: TransactionDay) {
    // With large text the total drops below, so neither is broken apart
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp)
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = dayHeading(day.date),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = if (day.spent > 0 || day.received == 0L) {
                stringResource(R.string.day_spent, formatRupees(day.spent))
            } else {
                stringResource(R.string.day_received, formatRupees(day.received))
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    val label = stringResource(R.string.cd_search_transactions)
    val state = rememberFieldState(query, onQueryChange)
    BasicTextField(
        state = state,
        lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { focus.clearFocus() },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        decorator = { innerField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.surface, RoundedCornerShape(16.dp))
                    .heightIn(min = 48.dp)
                    .padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    SpendlyIcons.Search,
                    null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp).fieldName(label)
                )
                Box(Modifier.weight(1f)) {
                    if (state.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.hint_search_transactions),
                            style = MaterialTheme.typography.bodyLarge,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    innerField()
                }
                if (state.text.isNotEmpty()) {
                    SpendlyIconButton(
                        icon = SpendlyIcons.Close,
                        contentDescription = stringResource(R.string.cd_clear_search),
                        onClick = { state.clearText() },
                        tint = scheme.onSurfaceVariant
                    )
                }
            }
        }
    )
}

@Composable
private fun FilterChips(
    filters: TransactionFilters,
    categories: List<Category>,
    onTypeSelected: (TransactionType) -> Unit,
    onCategoryClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // One choice out of three, unlike the category chip beside them
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TransactionType.entries.forEach { type ->
                ChoiceChip(
                    text = type.label(),
                    isSelected = filters.type == type,
                    onClick = { onTypeSelected(type) },
                    role = Role.RadioButton
                )
            }
        }
        val chosen = categories.filter { it.id in filters.categories }.joinToString { it.name }
            .ifEmpty { stringResource(R.string.state_all_categories) }
        ChoiceChip(
            text = if (filters.categories.isEmpty()) {
                stringResource(R.string.label_category)
            } else {
                stringResource(R.string.label_categories_count, filters.categories.size)
            },
            isSelected = filters.categories.isNotEmpty(),
            onClick = onCategoryClick,
            modifier = Modifier.semantics { stateDescription = chosen },
            showArrow = true,
            role = Role.Button,
            onClickLabel = stringResource(R.string.action_open_list)
        )
    }
}

/** Opens the filters, with a dot while any of them is on. */
@Composable
private fun FilterButton(isOn: Boolean, onClick: () -> Unit) {
    Box {
        SpendlyIconButton(
            icon = SpendlyIcons.Filter,
            contentDescription = stringResource(if (isOn) R.string.cd_filter_on else R.string.label_filter),
            onClick = onClick,
            tint = MaterialTheme.colorScheme.primary
        )
        if (isOn) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = (-10).dp, y = 10.dp)
                    .size(8.dp)
                    .background(MaterialTheme.colorScheme.tertiary, CircleShape)
            )
        }
    }
}

/** Fills in SMS details with the phone's own AI, or says why it can't right now. */
@Composable
private fun AiDetailsButton(settings: AiEnrichmentSettings, isRunning: Boolean, onRun: () -> Unit) {
    val toaster = LocalToaster.current
    val downloadable = stringResource(R.string.msg_ai_enrichment_model_downloadable)
    val downloading = stringResource(R.string.msg_ai_enrichment_model_downloading)
    val busy = stringResource(R.string.msg_ai_enrichment_rate_limited)
    val problem: Pair<String, ImageVector>? = when {
        settings.availability == AiModelAvailability.DOWNLOADABLE -> downloadable to SpendlyIcons.Import
        settings.availability == AiModelAvailability.DOWNLOADING -> downloading to SpendlyIcons.Clock
        settings.isRateLimited() -> busy to SpendlyIcons.Clock
        else -> null
    }
    SpendlyIconButton(
        icon = SpendlyIcons.AiDetails,
        contentDescription = stringResource(R.string.cd_ai_enrich_transactions),
        enabled = !isRunning,
        onClick = { if (problem == null) onRun() else toaster.info(problem.first, problem.second) },
        tint = if (isRunning) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.primary
        }
    )
}

@Composable
private fun EnrichmentToasts(viewModel: TransactionListViewModel) {
    val toaster = LocalToaster.current
    val resources = LocalResources.current
    LaunchedEffect(viewModel, resources) {
        viewModel.enrichmentResultEvents.collect { result ->
            if (result.attempted == 0) {
                toaster.info(resources.getString(R.string.msg_ai_enrichment_no_eligible_rows))
            } else {
                toaster.info(
                    resources.getString(
                        R.string.msg_ai_enrichment_result, result.enriched, result.failed, result.skipped
                    ),
                    SpendlyIcons.AiDetails
                )
            }
        }
    }
}
