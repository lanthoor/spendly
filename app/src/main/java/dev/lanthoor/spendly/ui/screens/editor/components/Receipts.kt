package dev.lanthoor.spendly.ui.screens.editor.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.graphics.createBitmap
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.domain.model.Receipt
import dev.lanthoor.spendly.ui.components.DeleteDialog
import dev.lanthoor.spendly.ui.components.IconTile
import dev.lanthoor.spendly.ui.components.ListRow
import dev.lanthoor.spendly.ui.components.LocalIsHidden
import dev.lanthoor.spendly.ui.components.LocalToaster
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.ui.components.SpendlySheet
import dev.lanthoor.spendly.utils.FileUtils
import dev.lanthoor.spendly.utils.PermissionUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val TileShape = RoundedCornerShape(16.dp)
private val TileModifier = Modifier.size(width = 104.dp, height = 118.dp)

/** The longest side a receipt is loaded at, which leaves room to zoom. */
private const val PICTURE_SIDE = 2048

/** The receipts of a saved expense, then a tile to add another. */
@Composable
fun ReceiptTiles(receipts: List<Receipt>, onDelete: (Receipt) -> Unit, onAdd: () -> Unit) {
    val context = LocalContext.current
    var openId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        receipts.forEachIndexed { index, receipt ->
            ReceiptTile(
                source = remember(receipt.filePath) { FileUtils.getReceiptFile(context, receipt.filePath) },
                isImage = receipt.isImage(),
                label = stringResource(R.string.cd_open_receipt, index + 1, receipts.size),
                onOpen = { openId = receipt.id },
                delete = DeleteButton(
                    label = stringResource(R.string.cd_delete_receipt, index + 1, receipts.size),
                    onClick = { deletingId = receipt.id }
                )
            )
        }
        AddTile(onAdd)
    }
    val deleting = receipts.indexOfFirst { it.id == deletingId }
    if (deleting >= 0) {
        DeleteDialog(
            title = stringResource(R.string.title_delete_receipt),
            message = stringResource(R.string.msg_delete_receipt, deleting + 1, receipts.size),
            onConfirm = {
                deletingId = null
                onDelete(receipts[deleting])
            },
            onDismiss = { deletingId = null }
        )
    }
    val open = receipts.indexOfFirst { it.id == openId }
    if (open >= 0 && !LocalIsHidden.current) {
        val receipt = receipts[open]
        ReceiptViewer(
            source = remember(receipt.filePath) { FileUtils.getReceiptFile(context, receipt.filePath) },
            isImage = receipt.isImage(),
            title = stringResource(R.string.title_receipt_of, open + 1, receipts.size),
            onClose = { openId = null }
        )
    }
}

/** The receipts chosen for an expense that isn't saved yet. */
@Composable
private fun PendingTiles(receipts: List<Uri>, onOpen: (Int) -> Unit) {
    val context = LocalContext.current
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        receipts.forEachIndexed { index, uri ->
            ReceiptTile(
                source = uri,
                isImage = remember(uri) { isImage(context, uri) },
                label = stringResource(R.string.cd_open_receipt, index + 1, receipts.size),
                onOpen = { onOpen(index) },
                // The sheet behind is the usual tile colour
                background = MaterialTheme.colorScheme.background
            )
        }
    }
}

private fun isImage(context: Context, uri: Uri): Boolean =
    runCatching { FileUtils.getFileExtension(uri, context) != "pdf" }.getOrDefault(true)

private class DeleteButton(val label: String, val onClick: () -> Unit)

/** [source] is the file of a saved receipt, or the address of one that was just chosen. */
@Composable
private fun ReceiptTile(
    source: Any,
    isImage: Boolean,
    label: String,
    onOpen: () -> Unit,
    delete: DeleteButton? = null,
    background: Color = MaterialTheme.colorScheme.surface
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    var isBroken by remember(source) { mutableStateOf(false) }
    Box(
        modifier = TileModifier
            .clip(TileShape)
            .background(background)
            .clickable(role = Role.Button, onClick = onOpen)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        if (isImage && !isBroken) {
            AsyncImage(
                model = remember(source) { ImageRequest.Builder(context).data(source).build() },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onError = { isBroken = true },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    if (isImage) SpendlyIcons.Warning else SpendlyIcons.Document,
                    null,
                    tint = scheme.primary,
                    modifier = Modifier.size(30.dp)
                )
                if (!isImage) {
                    Text(
                        text = stringResource(R.string.label_pdf),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant
                    )
                }
            }
        }
        if (delete != null) {
            Box(Modifier.align(Alignment.TopEnd), contentAlignment = Alignment.Center) {
                // Keeps the button readable on top of a photo
                Box(
                    Modifier
                        .size(32.dp)
                        .background(scheme.surface.copy(alpha = 0.85f), RoundedCornerShape(16.dp))
                )
                SpendlyIconButton(
                    icon = SpendlyIcons.Delete,
                    contentDescription = delete.label,
                    onClick = delete.onClick,
                    tint = scheme.onSurfaceVariant
                )
            }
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
    pending: List<Uri> = emptyList(),
    onRemovePending: () -> Unit = {}
) {
    var isCameraOpen by rememberSaveable { mutableStateOf(false) }
    var openPending by rememberSaveable { mutableStateOf<Int?>(null) }
    var isAskingToRemove by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val toaster = LocalToaster.current
    val cameraNeeded = stringResource(R.string.error_camera_permission)
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        // The camera stays behind the file picker, for someone who comes back without a file
        if (uri != null) {
            isCameraOpen = false
            onPicked(uri)
        }
    }
    val askForCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) isCameraOpen = true else toaster.failure(cameraNeeded)
    }

    if (isOpen) {
        SpendlySheet(title = stringResource(R.string.header_add_receipt), onDismiss = onClose) {
            if (pending.isNotEmpty()) {
                Box(Modifier.padding(bottom = 8.dp)) { PendingTiles(pending, onOpen = { openPending = it }) }
            }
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
            if (pending.isNotEmpty()) {
                SourceRow(R.string.button_remove_receipts, null, SpendlyIcons.Delete) { isAskingToRemove = true }
            }
            // Inside the sheet, so the question is in front of it
            if (isAskingToRemove && pending.isNotEmpty()) {
                DeleteDialog(
                    title = pluralStringResource(R.plurals.title_remove_chosen_receipts, pending.size, pending.size),
                    message = pluralStringResource(R.plurals.msg_remove_chosen_receipts, pending.size),
                    confirmLabel = stringResource(R.string.button_remove),
                    onConfirm = {
                        isAskingToRemove = false
                        onRemovePending()
                        onClose()
                    },
                    onDismiss = { isAskingToRemove = false }
                )
            }
        }
    }
    val shown = openPending?.takeIf { it < pending.size }
    if (shown != null && !LocalIsHidden.current) {
        val uri = pending[shown]
        ReceiptViewer(
            source = uri,
            isImage = remember(uri) { isImage(context, uri) },
            title = stringResource(R.string.title_receipt_of, shown + 1, pending.size),
            onClose = { openPending = null }
        )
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
                onDismiss = { isCameraOpen = false },
                onChooseFile = { pickFile.launch("*/*") }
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

/** A receipt over the whole screen. Closing it leaves whatever is underneath as it was. */
@Composable
private fun ReceiptViewer(source: Any, isImage: Boolean, title: String, onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        MatchStatusBarIcons()
        var page by rememberSaveable { mutableStateOf(0) }
        val zoom = remember(source, page) { ZoomState() }
        var shown by remember(source, page) { mutableStateOf<Shown>(Shown.Loading) }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding()
        ) {
            ViewerHeader(title, zoom.takeIf { shown is Shown.Ready }, onClose)
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds(),
                contentAlignment = Alignment.Center
            ) {
                if (shown == Shown.Broken) {
                    Text(
                        text = stringResource(R.string.msg_receipt_unreadable),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp)
                    )
                } else if (isImage) {
                    Zoomable(zoom) { PictureReceipt(source) { shown = it } }
                } else {
                    Zoomable(zoom) { PdfReceipt(source, page) { shown = it } }
                }
            }
            val pages = (shown as? Shown.Ready)?.pages ?: 0
            // Stays while the next page is drawn
            var lastPages by remember(source) { mutableStateOf(0) }
            if (pages > 0) lastPages = pages
            if (lastPages > 1) PageButtons(page, lastPages) { page = it }
        }
    }
}

private sealed interface Shown {
    data object Loading : Shown
    data object Broken : Shown
    data class Ready(val pages: Int) : Shown
}

@Composable
private fun ViewerHeader(title: String, zoom: ZoomState?, onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SpendlyIconButton(SpendlyIcons.Close, stringResource(R.string.cd_close), onClose)
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp)
                .semantics { heading() }
        )
        if (zoom != null) {
            SpendlyIconButton(
                icon = if (zoom.isZoomed) SpendlyIcons.ZoomOut else SpendlyIcons.ZoomIn,
                contentDescription = stringResource(if (zoom.isZoomed) R.string.cd_zoom_out else R.string.cd_zoom_in),
                onClick = zoom::toggle
            )
        }
    }
}

/** Pinch and drag to look closer; a double tap does the same as the zoom button. */
@Composable
private fun Zoomable(zoom: ZoomState, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(zoom) { detectTapGestures(onDoubleTap = { zoom.toggle() }) }
            .pointerInput(zoom) {
                detectTransformGestures { centroid, pan, factor, _ ->
                    zoom.transform(
                        factor = factor,
                        panX = pan.x,
                        panY = pan.y,
                        fromCentreX = centroid.x - size.width / 2f,
                        fromCentreY = centroid.y - size.height / 2f,
                        width = size.width,
                        height = size.height
                    )
                }
            }
            .graphicsLayer {
                scaleX = zoom.scale
                scaleY = zoom.scale
                translationX = zoom.x
                translationY = zoom.y
            },
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
private fun PictureReceipt(source: Any, onShown: (Shown) -> Unit) {
    val context = LocalContext.current
    AsyncImage(
        model = remember(source) {
            ImageRequest.Builder(context).data(source).size(PICTURE_SIDE).build()
        },
        contentDescription = stringResource(R.string.cd_receipt_image),
        contentScale = ContentScale.Fit,
        onSuccess = { onShown(Shown.Ready(pages = 1)) },
        onError = { onShown(Shown.Broken) },
        modifier = Modifier.fillMaxSize()
    )
}

/** One page of a PDF, drawn inside the app. */
@Composable
private fun PdfReceipt(source: Any, page: Int, onShown: (Shown) -> Unit) {
    val context = LocalContext.current
    val report by rememberUpdatedState(onShown)
    val image by produceState<Bitmap?>(null, source, page) {
        val drawn = withContext(Dispatchers.IO) {
            runCatching { drawPage(context, source, page) }
                .onFailure { Log.w("Receipts", "Couldn't draw a PDF page", it) }
                .getOrNull()
        }
        value = drawn?.first
        report(if (drawn == null) Shown.Broken else Shown.Ready(drawn.second))
    }
    image?.let {
        Image(
            bitmap = it.asImageBitmap(),
            contentDescription = stringResource(R.string.cd_pdf_page, page + 1),
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
    }
}

/** Draws a page on white and counts the pages. A chosen file is copied first, as it may not allow seeking. */
private fun drawPage(context: Context, source: Any, page: Int): Pair<Bitmap, Int> {
    val copy = (source as? Uri)?.let { checkNotNull(FileUtils.copyUriToTempFile(context, it, "pdf")) }
    try {
        val file = copy ?: source as File
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { pdf ->
                pdf.openPage(page).use { open ->
                    val (width, height) = pdfPageSize(open.width, open.height, PICTURE_SIDE)
                    val bitmap = createBitmap(width, height)
                    bitmap.eraseColor(android.graphics.Color.WHITE)
                    open.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return bitmap to pdf.pageCount
                }
            }
        }
    } finally {
        copy?.delete()
    }
}

@Composable
private fun PageButtons(page: Int, pages: Int, onPage: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PageButton(SpendlyIcons.Previous, R.string.cd_previous_page, page > 0) { onPage(page - 1) }
        Text(
            text = stringResource(R.string.label_page_of, page + 1, pages),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        PageButton(SpendlyIcons.Next, R.string.cd_next_page, page < pages - 1) { onPage(page + 1) }
    }
}

@Composable
private fun PageButton(icon: ImageVector, description: Int, isEnabled: Boolean, onClick: () -> Unit) {
    SpendlyIconButton(
        icon = icon,
        contentDescription = stringResource(description),
        onClick = onClick,
        enabled = isEnabled,
        tint = MaterialTheme.colorScheme.onBackground.copy(alpha = if (isEnabled) 1f else 0.38f)
    )
}

/** The viewer has a window of its own, whose status bar icons must suit the page behind them. */
@Composable
private fun MatchStatusBarIcons() {
    val view = LocalView.current
    val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = isLight
            isAppearanceLightNavigationBars = isLight
        }
    }
}
