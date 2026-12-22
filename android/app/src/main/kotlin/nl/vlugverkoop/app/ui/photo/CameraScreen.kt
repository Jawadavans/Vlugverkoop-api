package nl.vlugverkoop.app.ui.photo

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File
import nl.vlugverkoop.app.R
import nl.vlugverkoop.app.ui.common.BusyButton
import nl.vlugverkoop.app.ui.common.MessageWithButton
import nl.vlugverkoop.app.ui.common.ScreenScaffold

/**
 * Takes one photo. The camera permission is asked here, the first time you need it. Saying no
 * leaves the rest of the app as it was: you can still choose a photo from the gallery.
 */
@Composable
fun CameraScreen(
    state: CameraUiState,
    onPhoto: (Uri) -> Unit,
    onFailed: () -> Unit,
    onBack: () -> Unit,
    onMessageShown: () -> Unit
) {
    val context = LocalContext.current
    var allowed by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    LaunchedEffect(Unit) {
        if (!allowed) ask.launch(Manifest.permission.CAMERA)
    }

    ScreenScaffold(
        title = stringResource(R.string.photo_take),
        onBack = onBack,
        message = state.message,
        onMessageShown = onMessageShown
    ) { modifier ->
        if (allowed) {
            Camera(context, state.busy, onPhoto, onFailed, modifier)
        } else {
            MessageWithButton(
                message = stringResource(R.string.camera_refused),
                button = stringResource(R.string.camera_allow),
                onClick = { ask.launch(Manifest.permission.CAMERA) },
                modifier = modifier
            )
        }
    }
}

@Composable
private fun Camera(
    context: Context,
    busy: Boolean,
    onPhoto: (Uri) -> Unit,
    onFailed: () -> Unit,
    modifier: Modifier
) {
    val owner = LocalLifecycleOwner.current
    val executor = remember { ContextCompat.getMainExecutor(context) }
    val controller = remember {
        LifecycleCameraController(context).apply { setEnabledUseCases(CameraController.IMAGE_CAPTURE) }
    }
    // Taking a picture before the camera has started would crash
    var ready by remember { mutableStateOf(false) }
    var taking by remember { mutableStateOf(false) }

    DisposableEffect(owner) {
        controller.bindToLifecycle(owner)
        controller.initializationFuture.addListener({
            if (!controller.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                controller.cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
            }
            ready = controller.hasCamera(controller.cameraSelector)
        }, executor)
        onDispose { controller.unbind() }
    }

    Column(modifier.fillMaxSize()) {
        AndroidView(
            factory = { PreviewView(it).apply { this.controller = controller } },
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
        BusyButton(
            text = stringResource(R.string.camera_shoot),
            busy = busy || taking || !ready,
            onClick = {
                taking = true
                val file = File(context.cacheDir, "capture.jpg")
                controller.takePicture(
                    ImageCapture.OutputFileOptions.Builder(file).build(),
                    executor,
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                            taking = false
                            onPhoto(Uri.fromFile(file))
                        }

                        override fun onError(exception: ImageCaptureException) {
                            taking = false
                            onFailed()
                        }
                    }
                )
            },
            modifier = Modifier.padding(16.dp)
        )
    }
}
