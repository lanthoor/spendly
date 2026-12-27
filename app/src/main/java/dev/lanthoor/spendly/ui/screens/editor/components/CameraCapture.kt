package dev.lanthoor.spendly.ui.screens.editor.components

import android.net.Uri
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.lanthoor.spendly.R
import dev.lanthoor.spendly.ui.components.SpendlyIconButton
import dev.lanthoor.spendly.ui.components.SpendlyIcons
import dev.lanthoor.spendly.utils.CAMERA_PHOTO_PREFIX
import java.io.File

private const val TAG = "CameraCapture"

// The camera looks the same in both themes
private val CameraBackground = Color(0xFF15161C)
private val CameraForeground = Color(0xFFFEFEFE)
private val CameraScrim = Color(0x9915161C)

/** Full-screen camera for a receipt photo. */
@Composable
fun CameraCapture(onPhotoCaptured: (Uri) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isCapturing by remember { mutableStateOf(false) }
    var isReady by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    val controller = remember {
        LifecycleCameraController(context).apply { cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA }
    }
    val preview = remember { PreviewView(context) }

    DisposableEffect(lifecycleOwner) {
        try {
            preview.controller = controller
            controller.bindToLifecycle(lifecycleOwner)
            isReady = true
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Couldn't start the camera", e)
            error = R.string.error_start_camera
        }
        onDispose { controller.unbind() }
    }

    fun takePhoto() {
        isCapturing = true
        error = null
        val photo = File.createTempFile(CAMERA_PHOTO_PREFIX, ".jpg", context.cacheDir)
        controller.takePicture(
            ImageCapture.OutputFileOptions.Builder(photo).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    isCapturing = false
                    onPhotoCaptured(Uri.fromFile(photo))
                }

                override fun onError(exception: ImageCaptureException) {
                    Log.e(TAG, "Couldn't take the photo", exception)
                    isCapturing = false
                    error = R.string.error_take_photo
                }
            }
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(CameraBackground)
    ) {
        AndroidView(factory = { preview }, modifier = Modifier.fillMaxSize())
        // The picture fills the screen; the controls stay clear of the system's buttons and the cutout
        Box(
            Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(start = 34.dp, end = 34.dp, top = 72.dp, bottom = 200.dp)
                    .border(2.dp, CameraForeground.copy(alpha = 0.75f), RoundedCornerShape(24.dp))
            )
            SpendlyIconButton(
                icon = SpendlyIcons.Close,
                contentDescription = stringResource(R.string.cd_cancel),
                onClick = onDismiss,
                tint = CameraForeground,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .background(CameraScrim, CircleShape)
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CameraMessage(error)
                Shutter(isEnabled = isReady && !isCapturing, isBusy = isCapturing || (!isReady && error == null), ::takePhoto)
            }
        }
    }
}

/** The hint over the shutter, or what went wrong. A screen reader says an error as it appears. */
@Composable
internal fun CameraMessage(error: Int?) {
    // A new live region for each message, so that it is spoken
    key(error) {
        Text(
            text = stringResource(error ?: R.string.hint_fit_receipt),
            color = CameraForeground,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .background(CameraScrim, RoundedCornerShape(12.dp))
                .semantics { if (error != null) liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun Shutter(isEnabled: Boolean, isBusy: Boolean, onClick: () -> Unit) {
    val description = stringResource(R.string.cd_capture)
    Box(
        modifier = Modifier
            .size(80.dp)
            .clip(CircleShape)
            .border(4.dp, CameraForeground, CircleShape)
            .clickable(enabled = isEnabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(9.dp)
            .background(MaterialTheme.colorScheme.tertiary, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (isBusy) CircularProgressIndicator(Modifier.size(32.dp), color = CameraBackground)
    }
}
