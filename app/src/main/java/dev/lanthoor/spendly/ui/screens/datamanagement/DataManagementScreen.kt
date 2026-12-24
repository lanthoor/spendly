package dev.lanthoor.spendly.ui.screens.datamanagement

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.components.IconTile
import dev.lanthoor.spendly.ui.components.NoticeCard
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.SecondaryButton
import dev.lanthoor.spendly.ui.components.SpendlyCard
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlyTopAppBar
import dev.lanthoor.spendly.ui.theme.spendlyColors

private const val JSON = "application/json"

@Composable
fun DataManagementScreen(onBack: () -> Unit, viewModel: DataManagementViewModel = hiltViewModel()) {
    val resolver = LocalContext.current.applicationContext.contentResolver
    val exporting by viewModel.exportProgress.collectAsStateWithLifecycle()
    val importing by viewModel.importProgress.collectAsStateWithLifecycle()

    val chooseTarget = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(JSON)) { uri ->
        if (uri != null) viewModel.exportData { resolver.openOutputStream(uri) }
    }
    val chooseBackup = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.importData { resolver.openInputStream(uri) }
    }
    val export = { chooseTarget.launch("spendly_backup_${System.currentTimeMillis()}.json") }
    val import = { chooseBackup.launch(JSON) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SpendlyTopAppBar(stringResource(R.string.screen_data_management_title), onBack)
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActionCard(
                icon = SpendlyIcons.Export,
                title = stringResource(R.string.label_export_data),
                text = stringResource(R.string.desc_export_data)
            ) {
                PrimaryButton(stringResource(R.string.button_export_json), export, Modifier.fillMaxWidth())
            }
            ActionCard(
                icon = SpendlyIcons.Import,
                title = stringResource(R.string.label_import_data),
                text = stringResource(R.string.desc_import_data)
            ) {
                SecondaryButton(stringResource(R.string.button_import_json), import, Modifier.fillMaxWidth())
            }
            ImportNotice()
        }
    }
    ExportDialogs(exporting, onRetry = export, onCancel = viewModel::cancel, onClose = viewModel::close)
    ImportDialogs(importing, onRetry = import, onCancel = viewModel::cancel, onClose = viewModel::close)
}

@Composable
private fun ActionCard(icon: ImageVector, title: String, text: String, button: @Composable () -> Unit) {
    SpendlyCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            IconTile(icon)
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp, bottom = 14.dp)
        )
        button()
    }
}

@Composable
private fun ImportNotice() {
    val color = MaterialTheme.spendlyColors.noticeTitle
    NoticeCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(SpendlyIcons.Warning, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.title_import_warning), style = MaterialTheme.typography.titleSmall, color = color)
                Text(stringResource(R.string.desc_import_warning), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.spendlyColors.noticeBody)
            }
        }
    }
}
