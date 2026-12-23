package dev.lanthoor.spendly.ui.screens.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import dev.lanthoor.spendly.BuildConfig
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.components.GroupCard
import dev.lanthoor.spendly.ui.components.IconTile
import dev.lanthoor.spendly.ui.components.ListRow
import dev.lanthoor.spendly.ui.components.LocalToaster
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlyTopAppBar

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val scheme = MaterialTheme.colorScheme
    val website = stringResource(R.string.subtitle_website)
    val email = stringResource(R.string.subtitle_contact_email)
    val noApp = stringResource(R.string.error_no_app_for_link)
    fun open(action: String, address: String) {
        if (!context.open(action, address)) toaster.failure(noApp)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        SpendlyTopAppBar(stringResource(R.string.title_about), onBack)
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconTile(
                icon = SpendlyIcons.Wallet,
                size = 84.dp,
                tint = scheme.onPrimary,
                background = scheme.primary,
                modifier = Modifier.padding(top = 26.dp)
            )
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = scheme.onBackground,
                modifier = Modifier.padding(top = 16.dp)
            )
            Text(
                text = stringResource(R.string.label_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = stringResource(R.string.desc_about_app),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 24.dp)
            )
            GroupCard {
                ListRow(
                    title = stringResource(R.string.title_visit_website),
                    subtitle = website.substringAfter("://").trimEnd('/'),
                    leading = { IconTile(SpendlyIcons.Website) },
                    onClick = { open(Intent.ACTION_VIEW, website) }
                )
                ListRow(
                    title = stringResource(R.string.title_contact_us),
                    subtitle = email,
                    leading = { IconTile(SpendlyIcons.Email) },
                    onClick = { open(Intent.ACTION_SENDTO, "mailto:$email") }
                )
            }
            Text(
                text = stringResource(R.string.msg_made_with_love),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp)
            )
        }
    }
}

/** False when no app on the phone can open [address]. */
private fun Context.open(action: String, address: String): Boolean = try {
    startActivity(Intent(action, address.toUri()))
    true
} catch (_: ActivityNotFoundException) {
    false
}
