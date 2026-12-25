package dev.lanthoor.spendly.ui.screens.editor.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.model.Receipt
import dev.lanthoor.spendly.ui.components.IconTile
import dev.lanthoor.spendly.ui.components.ListRow
import dev.lanthoor.spendly.ui.components.LocalIsHidden
import dev.lanthoor.spendly.ui.components.LocalToaster
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlySheet
import dev.lanthoor.spendly.utils.PermissionUtils
import dev.lanthoor.spendly.utils.FileUtils

private val TileShape = RoundedCornerShape(16.dp)
private val TileModifier = Modifier.size(width = 104.dp, height = 118.dp)

/** The receipts of a saved expense, then a tile to add another. */
@Composable
fun ReceiptTiles(receipts: List<Receipt>, onDelete: (Receipt) -> Unit, onAdd: () -> Unit) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        receipts.forEach { receipt -> ReceiptTile(receipt) { onDelete(receipt) } }
        AddTile(onAdd)
    }
}

@Composable
private fun ReceiptTile(receipt: Receipt, onDelete: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    Box(
        modifier = TileModifier
            .clip(TileShape)
            .background(scheme.surface),
        contentAlignment = Alignment.Center
    ) {
        if (receipt.isImage()) {
            AsyncImage(
                model = remember(receipt.filePath) {
                    ImageRequest.Builder(context)
                        .data(FileUtils.getReceiptFile(context, receipt.filePath))
                        .memoryCacheKey(receipt.filePath)
                        .diskCacheKey(receipt.filePath)
                        .build()
                },
                contentDescription = stringResource(R.string.cd_receipt_image),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(SpendlyIcons.Document, null, tint = scheme.primary, modifier = Modifier.size(30.dp))
                Text(
                    text = stringResource(R.string.label_pdf),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }
        }
        Box(Modifier.align(Alignment.TopEnd), contentAlignment = Alignment.Center) {
            // Keeps the button readable on top of a photo
            Box(
                Modifier
                    .size(32.dp)
                    .background(scheme.surface.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
            )
            SpendlyIconButton(
                icon = SpendlyIcons.Delete,
                contentDescription = stringResource(R.string.cd_delete_receipt),
                onClick = onDelete,
                tint = scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AddTile(onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.primary
    Column(
        modifier = TileModifier
            .clip(TileShape)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.cd_add_receipt), onClick = onClick)
            .drawBehind {
                val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
                drawRoundRect(
                    color = color,
                    cornerRadius = CornerRadius(16.dp.toPx()),
                    style = Stroke(1.5.dp.toPx(), pathEffect = dash)
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
    ) {
        Icon(SpendlyIcons.Add, null, tint = color, modifier = Modifier.size(24.dp))
        Text(stringResource(R.string.button_add), style = MaterialTheme.typography.labelLarge, color = color)
    }
}

/** Asks where a receipt comes from, then takes the photo or opens the file picker. */
@Composable
fun ReceiptAdder(
    isOpen: Boolean,
    onClose: () -> Unit,
    onPicked: (Uri) -> Unit,
    pendingCount: Int = 0,
    onRemovePending: () -> Unit = {}
) {
    var isCameraOpen by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val cameraNeeded = stringResource(R.string.error_camera_permission)
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onPicked(uri)
    }
    val askForCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) isCameraOpen = true else toaster.failure(cameraNeeded)
    }

    if (isOpen) {
        SpendlySheet(title = stringResource(R.string.header_add_receipt), onDismiss = onClose) {
            SourceRow(R.string.take_photo, R.string.capture_using_camera, SpendlyIcons.Camera) {
                onClose()
                if (PermissionUtils.hasCameraPermission(context)) {
                    isCameraOpen = true
                } else {
                    askForCamera.launch(PermissionUtils.CAMERA_PERMISSION)
                }
            }
            SourceRow(R.string.choose_from_files, R.string.select_file_types_desc, SpendlyIcons.File) {
                onClose()
                pickFile.launch("*/*")
            }
            if (pendingCount > 0) {
                SourceRow(R.string.button_remove_receipts, null, SpendlyIcons.Delete) {
                    onRemovePending()
                    onClose()
                }
            }
        }
    }
    if (isCameraOpen && !LocalIsHidden.current) {
        Dialog(
            onDismissRequest = { isCameraOpen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            CameraCapture(
                onPhotoCaptured = {
                    isCameraOpen = false
                    onPicked(it)
                },
                onDismiss = { isCameraOpen = false }
            )
        }
    }
}

@Composable
private fun SourceRow(title: Int, subtitle: Int?, icon: ImageVector, onClick: () -> Unit) {
    ListRow(
        title = stringResource(title),
        subtitle = subtitle?.let { stringResource(it) },
        leading = { IconTile(icon) },
        onClick = onClick
    )
}
