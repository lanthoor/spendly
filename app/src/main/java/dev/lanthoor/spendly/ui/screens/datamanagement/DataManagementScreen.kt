package dev.lanthoor.spendly.ui.screens.datamanagement

import android.net.Uri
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
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.components.IconTile
import dev.lanthoor.spendly.ui.components.NoticeCard
import dev.lanthoor.spendly.ui.components.PasswordField
import dev.lanthoor.spendly.ui.components.PrimaryButton
import dev.lanthoor.spendly.ui.components.QuietButton
import dev.lanthoor.spendly.ui.components.SpendlyDialog
import dev.lanthoor.spendly.ui.components.SecondaryButton
import dev.lanthoor.spendly.ui.components.SpendlyCard
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlyTopAppBar
import dev.lanthoor.spendly.ui.theme.spendlyColors

private const val JSON = "application/json"
private const val PROTECTED = "application/octet-stream"
private const val ANY = "*/*"

/** Chooses the file to back up to or restore from, and hands it to the view model. */
internal class BackupPickers(val export: () -> Unit, val import: () -> Unit)

@Composable
internal fun rememberBackupPickers(viewModel: DataManagementViewModel): BackupPickers {
    var isAsking by rememberSaveable { mutableStateOf(false) }
    // Saved, unlike the password itself: it says that one was asked for
    var isProtected by rememberSaveable { mutableStateOf(false) }
    val onTarget: (Uri?) -> Unit = { uri ->
        if (uri == null) {
            viewModel.forgetExportPassword()
        } else if (!viewModel.exportData(uri.toString(), isProtected)) {
            isAsking = true
        }
    }
    val chooseTarget = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(JSON), onTarget)
    val chooseProtectedTarget =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(PROTECTED), onTarget)
    val chooseBackup = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.askToImport(uri.toString())
    }

    if (isAsking) {
        ExportOptionsDialog(
            password = viewModel.exportPassword,
            repeated = viewModel.repeatedPassword,
            onChoose = {
                isAsking = false
                isProtected = viewModel.exportPassword.text.isNotEmpty()
                val name = "spendly_backup_${System.currentTimeMillis()}"
                if (isProtected) {
                    chooseProtectedTarget.launch("$name.spendly")
                } else {
                    chooseTarget.launch("$name.json")
                }
            },
            onDismiss = {
                isAsking = false
                viewModel.forgetExportPassword()
            }
        )
    }

    return BackupPickers(
        export = {
            viewModel.forgetExportPassword()
            isAsking = true
        },
        // A protected backup is not JSON, so no kind of file can be ruled out here
        import = { chooseBackup.launch(ANY) }
    )
}

/** Offers a password before the backup is made. */
@Composable
private fun ExportOptionsDialog(
    password: TextFieldState,
    repeated: TextFieldState,
    onChoose: () -> Unit,
    onDismiss: () -> Unit
) {
    val matches = password.text.toString() == repeated.text.toString()
    SpendlyDialog(
        title = stringResource(R.string.title_export_options),
        message = stringResource(R.string.msg_export_password),
        icon = SpendlyIcons.Lock,
        avoidsKeyboard = true,
        onDismiss = onDismiss,
        buttons = {
            QuietButton(stringResource(R.string.button_cancel), onDismiss)
            PrimaryButton(stringResource(R.string.button_choose_file), onChoose, enabled = matches)
        }
    ) {
        PasswordField(
            label = stringResource(R.string.label_password_optional),
            state = password,
            modifier = Modifier.padding(top = 14.dp)
        )
        if (password.text.isNotEmpty()) {
            PasswordField(
                label = stringResource(R.string.label_repeat_password),
                state = repeated,
                errorText = if (repeated.text.isNotEmpty() && !matches) {
                    stringResource(R.string.error_passwords_differ)
                } else {
                    null
                },
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

/** Progress and results are shown by [BackupDialogHost], above every screen. */
@Composable
fun DataManagementScreen(onBack: () -> Unit, viewModel: DataManagementViewModel = hiltViewModel()) {
    val pickers = rememberBackupPickers(viewModel)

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
                PrimaryButton(stringResource(R.string.button_export_json), pickers.export, Modifier.fillMaxWidth())
            }
            ActionCard(
                icon = SpendlyIcons.Import,
                title = stringResource(R.string.label_import_data),
                text = stringResource(R.string.desc_import_data)
            ) {
                SecondaryButton(stringResource(R.string.button_import_json), pickers.import, Modifier.fillMaxWidth())
            }
            ImportNotice()
        }
    }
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
