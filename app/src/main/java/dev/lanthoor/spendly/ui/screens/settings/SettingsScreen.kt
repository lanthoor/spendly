package dev.lanthoor.spendly.ui.screens.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.core.model.preferences.YearType
import dev.lanthoor.spendly.core.model.preferences.AppTheme
import dev.lanthoor.spendly.core.model.preferences.LockTimeout
import dev.lanthoor.spendly.core.ui.format.formatRupees
import dev.lanthoor.spendly.ui.components.ClearOfFloatingBar
import dev.lanthoor.spendly.ui.components.GroupCard
import dev.lanthoor.spendly.ui.components.IconTile
import dev.lanthoor.spendly.ui.components.ListRow
import dev.lanthoor.spendly.ui.components.LocalToaster
import dev.lanthoor.spendly.ui.components.MainTitleBar
import dev.lanthoor.spendly.ui.components.OptionRow
import dev.lanthoor.spendly.ui.components.QuietButton
import dev.lanthoor.spendly.ui.components.SectionLabel
import dev.lanthoor.spendly.ui.components.SegmentedControl
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlySheet
import dev.lanthoor.spendly.ui.components.SwitchRow
import dev.lanthoor.spendly.ui.components.floatingBarPadding
import dev.lanthoor.spendly.ui.components.label
import dev.lanthoor.spendly.ui.screens.settings.components.ColorSchemePicker

private val smsPermissions = arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS)

private enum class SettingsPopup { SMS_ACCESS, SCREEN_LOCK, LOCK_AFTER, FINANCIAL_YEAR }

/** Where the rows of the Settings screen lead. */
data class SettingsLinks(
    val onAccounts: () -> Unit,
    val onCategories: () -> Unit,
    val onBudgets: () -> Unit,
    val onRecurring: () -> Unit,
    val onImportExport: () -> Unit,
    val onAbout: () -> Unit
)

@Composable
fun SettingsScreen(links: SettingsLinks, viewModel: SettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val colorScheme by viewModel.colorScheme.collectAsStateWithLifecycle()
    var popup by rememberSaveable { mutableStateOf<SettingsPopup?>(null) }

    Column(Modifier.fillMaxSize()) {
        MainTitleBar(stringResource(R.string.title_settings))
        ClearOfFloatingBar {
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(floatingBarPadding())
            ) {
                MoneyLinks(viewModel, links, onYear = { popup = SettingsPopup.FINANCIAL_YEAR })
                SmsSettings(viewModel, onDenied = { popup = SettingsPopup.SMS_ACCESS })
                LockSettings(viewModel, onOpen = { popup = it })
                SectionLabel(stringResource(R.string.label_theme))
                SegmentedControl(
                    options = listOf(AppTheme.SYSTEM, AppTheme.LIGHT, AppTheme.DARK),
                    selected = theme,
                    onSelect = viewModel::setTheme,
                    label = { it.label() }
                )
                ColorSchemePicker(selected = colorScheme, onSelect = viewModel::setColorScheme)
                SectionLabel(stringResource(R.string.label_more))
                GroupCard {
                    LinkRow(
                        SpendlyIcons.Export,
                        stringResource(R.string.screen_data_management_title),
                        stringResource(R.string.settings_data_management_desc),
                        links.onImportExport
                    )
                    LinkRow(
                        SpendlyIcons.Info,
                        stringResource(R.string.settings_about_spendly),
                        stringResource(R.string.settings_about_desc),
                        links.onAbout
                    )
                }
            }
        }
    }

    val close = { popup = null }
    when (popup) {
        SettingsPopup.SMS_ACCESS -> OpenSettingsDialog(
            icon = SpendlyIcons.Sms,
            title = stringResource(R.string.title_sms_permission_required),
            message = stringResource(R.string.msg_sms_permission_required_desc),
            onOpen = {
                context.openSettings(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                )
            },
            onDismiss = close
        )

        SettingsPopup.SCREEN_LOCK -> OpenSettingsDialog(
            icon = SpendlyIcons.Lock,
            title = stringResource(R.string.title_device_security_required),
            message = stringResource(R.string.msg_device_security_required_desc),
            onOpen = { context.openSettings(Intent(Settings.ACTION_SECURITY_SETTINGS)) },
            onDismiss = close
        )

        SettingsPopup.LOCK_AFTER -> LockAfterSheet(viewModel, close)
        SettingsPopup.FINANCIAL_YEAR -> FinancialYearSheet(viewModel, close)
        null -> Unit
    }
}

@Composable
private fun LinkRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    ListRow(title = title, subtitle = subtitle, leading = { IconTile(icon) }, onClick = onClick)
}

@Composable
private fun MoneyLinks(viewModel: SettingsViewModel, links: SettingsLinks, onYear: () -> Unit) {
    val money by viewModel.money.collectAsStateWithLifecycle()
    val yearType by viewModel.yearType.collectAsStateWithLifecycle()
    SectionLabel(stringResource(R.string.section_money), topPadding = 4.dp)
    GroupCard {
        LinkRow(
            SpendlyIcons.Bank,
            stringResource(R.string.title_accounts),
            money?.accountCount?.let { pluralStringResource(R.plurals.account_count, it, it) },
            links.onAccounts
        )
        LinkRow(
            SpendlyIcons.Categories,
            stringResource(R.string.title_categories),
            money?.categoryCount?.let { pluralStringResource(R.plurals.category_count, it, it) },
            links.onCategories
        )
        LinkRow(
            SpendlyIcons.Budgets,
            stringResource(R.string.title_budgets),
            money?.let { budgetSummary(it) },
            links.onBudgets
        )
        LinkRow(
            SpendlyIcons.Recurring,
            stringResource(R.string.settings_recurring_transactions),
            money?.recurringCount?.let {
                if (it == 0) stringResource(R.string.none_yet) else stringResource(R.string.active_count, it)
            },
            links.onRecurring
        )
        LinkRow(SpendlyIcons.Calendar, stringResource(R.string.label_financial_year), yearType.months(), onYear)
    }
}

@Composable
private fun budgetSummary(money: MoneySummary): String {
    val left = money.budgetLeft
    return when {
        left != null && left >= 0 -> stringResource(R.string.budget_left_this_month, formatRupees(left))
        left != null -> stringResource(R.string.budget_over_this_month, formatRupees(-left))
        money.budgetCount == 0 -> stringResource(R.string.none_yet)
        else -> pluralStringResource(R.plurals.category_budget_count, money.budgetCount, money.budgetCount)
    }
}

@Composable
private fun SmsSettings(viewModel: SettingsViewModel, onDenied: () -> Unit) {
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val scanStarted = stringResource(R.string.msg_scan_started)
    val readsSms by viewModel.readsSms.collectAsStateWithLifecycle()

    val turnOn = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.all { it }) viewModel.setReadsSms(true) else onDenied()
    }
    val scan = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.all { it }) {
            viewModel.startScan()
            toaster.info(scanStarted, SpendlyIcons.Scan)
        } else {
            onDenied()
        }
    }

    var hasAccess by remember { mutableStateOf(context.canReadSms()) }
    // The access can be given or taken away while someone is in the phone's settings
    LifecycleResumeEffect(context) {
        hasAccess = context.canReadSms()
        onPauseOrDispose {}
    }
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val scanRow = ScanRow.of(readsSms, hasAccess, isScanning)
    val aiDetails by viewModel.aiDetails.collectAsStateWithLifecycle()

    SectionLabel(stringResource(R.string.section_sms_auto_detection))
    GroupCard {
        SwitchRow(
            icon = SpendlyIcons.Sms,
            title = stringResource(R.string.settings_enable_sms_auto_detection),
            subtitle = stringResource(R.string.settings_enable_sms_auto_detection_desc),
            isOn = readsSms,
            onChange = { isOn -> if (isOn) turnOn.launch(smsPermissions) else viewModel.setReadsSms(false) }
        )
        aiDetails?.let {
            SwitchRow(
                icon = SpendlyIcons.AiDetails,
                title = stringResource(R.string.settings_ai_details),
                subtitle = stringResource(R.string.settings_ai_details_desc),
                isOn = it,
                onChange = viewModel::setAiDetails
            )
        }
        ListRow(
            title = stringResource(R.string.settings_scan_historical_sms),
            subtitle = stringResource(scanRow.note),
            // Read as one, so TalkBack says why next to what, and again when that changes
            modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            leading = { IconTile(SpendlyIcons.Scan) },
            trailing = {
                QuietButton(
                    stringResource(R.string.button_scan),
                    onClick = { scan.launch(smsPermissions) },
                    enabled = scanRow.canScan
                )
            }
        )
    }
}

@Composable
private fun LockSettings(viewModel: SettingsViewModel, onOpen: (SettingsPopup) -> Unit) {
    LifecycleResumeEffect(viewModel) {
        viewModel.checkScreenLock()
        onPauseOrDispose {}
    }
    val hasScreenLock by viewModel.hasScreenLock.collectAsStateWithLifecycle()
    val isLockOn by viewModel.isLockOn.collectAsStateWithLifecycle()
    val timeout by viewModel.lockTimeout.collectAsStateWithLifecycle()
    val areWidgetsLocked by viewModel.areWidgetsLocked.collectAsStateWithLifecycle()

    SectionLabel(stringResource(R.string.section_security))
    GroupCard {
        SwitchRow(
            icon = SpendlyIcons.Lock,
            title = stringResource(R.string.settings_app_lock),
            subtitle = stringResource(
                if (hasScreenLock) R.string.settings_app_lock_desc else R.string.settings_app_lock_unavailable
            ),
            isOn = isLockOn,
            onChange = { isOn ->
                if (hasScreenLock) viewModel.setLockOn(isOn) else onOpen(SettingsPopup.SCREEN_LOCK)
            }
        )
        if (isLockOn) {
            LinkRow(SpendlyIcons.Clock, stringResource(R.string.label_lock_timeout), timeout.label()) {
                onOpen(SettingsPopup.LOCK_AFTER)
            }
        }
        SwitchRow(
            icon = SpendlyIcons.Hide,
            title = stringResource(R.string.settings_lock_widgets),
            subtitle = stringResource(R.string.settings_lock_widgets_desc),
            isOn = areWidgetsLocked,
            onChange = viewModel::setWidgetsLocked
        )
    }
}

@Composable
private fun LockAfterSheet(viewModel: SettingsViewModel, onDismiss: () -> Unit) {
    val selected by viewModel.lockTimeout.collectAsStateWithLifecycle()
    SpendlySheet(title = stringResource(R.string.label_lock_timeout), onDismiss = onDismiss) {
        SheetNote(stringResource(R.string.msg_app_lock_timeout_desc))
        LockTimeout.entries.forEach { timeout ->
            OptionRow(
                title = timeout.label(),
                isSelected = timeout == selected,
                onClick = {
                    viewModel.setLockTimeout(timeout)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
private fun FinancialYearSheet(viewModel: SettingsViewModel, onDismiss: () -> Unit) {
    val selected by viewModel.yearType.collectAsStateWithLifecycle()
    SpendlySheet(title = stringResource(R.string.label_financial_year), onDismiss = onDismiss) {
        listOf(YearType.FINANCIAL, YearType.CALENDAR).forEach { yearType ->
            OptionRow(
                title = yearType.months(),
                isSelected = yearType == selected,
                onClick = {
                    viewModel.setYearType(yearType)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
private fun YearType.months(): String = stringResource(
    if (this == YearType.FINANCIAL) R.string.year_april_to_march else R.string.year_january_to_december
)

private fun Context.canReadSms(): Boolean = smsPermissions.all {
    ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
}

private fun Context.openSettings(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}
