package com.ledgerai.personal

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.view.MotionEvent
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Offline Jetpack CameraX receipt & slip scanner paired with Android Photo Picker and flash/tap-to-focus.
 */
private class ReceiptCameraXController(
    private val context: Context,
    private val onFailure: (String) -> Unit
) {
    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    var previewView: PreviewView? = null

    fun bind(owner: LifecycleOwner) {
        val view = previewView ?: return
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val p = future.get()
                provider = p
                val selector = CameraSelector.DEFAULT_BACK_CAMERA
                if (!p.hasCamera(selector)) {
                    onFailure(v6Text("Kamera belakang tidak tersedia. Pilih foto dari Galeri.", "Back camera unavailable. Choose a photo from Gallery."))
                    return@runCatching
                }
                val resolutionSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build()
                val preview = Preview.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .build()
                    .also { it.surfaceProvider = view.surfaceProvider }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setTargetRotation(view.display?.rotation ?: Surface.ROTATION_0)
                    .setResolutionSelector(resolutionSelector)
                    .build()
                p.unbindAll()
                camera = p.bindToLifecycle(owner, selector, preview, capture)
                imageCapture = capture
            }.onFailure {
                onFailure(v6Text("Kamera tidak tersedia. Gunakan Galeri atau coba lagi.", "Camera unavailable. Use Gallery or try again."))
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun unbind() {
        runCatching { provider?.unbindAll() }
        camera = null
        imageCapture = null
    }

    fun flash(enabled: Boolean): Boolean = runCatching {
        val cam = camera ?: return false
        if (!cam.cameraInfo.hasFlashUnit()) return false
        cam.cameraControl.enableTorch(enabled)
        true
    }.getOrDefault(false)

    fun focusAt(x: Float, y: Float) {
        val cam = camera ?: return
        val view = previewView ?: return
        val point = view.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        runCatching { cam.cameraControl.startFocusAndMetering(action) }
    }

    fun capture(done: (Uri) -> Unit) {
        val active = imageCapture ?: return onFailure(v6Text("Kamera belum siap. Coba lagi atau pilih dari Galeri.", "Camera not ready. Try again or pick from Gallery."))
        val folder = File(context.cacheDir, "receipts").apply { mkdirs() }
        val file = File(folder, "capture-${uid()}.jpg")
        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        active.takePicture(
            options,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    runCatching {
                        done(FileProvider.getUriForFile(context, "${context.packageName}.files", file))
                    }.onFailure {
                        file.delete()
                        onFailure(v6Text("Foto belum tersimpan. Coba ambil lagi.", "Could not save the photo. Please try again."))
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    file.delete()
                    onFailure(v6Text("Pengambilan foto gagal. Coba lagi atau pilih Galeri.", "Capture failed. Try again or choose Gallery."))
                }
            }
        )
    }
}

@Composable
fun ReceiptCamera(
    dismiss: () -> Unit,
    onCapturedWithOcr: ((Uri, String?) -> Unit)? = null,
    captured: (Uri) -> Unit
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var permitted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var error by remember { mutableStateOf("") }
    var taking by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Uri?>(null) }
    var handedOff by remember { mutableStateOf(false) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }

    val controller = remember(context) {
        ReceiptCameraXController(context) {
            error = it
            taking = false
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permitted = granted
        error = if (!granted) {
            v6Text("Izin kamera mati. Gunakan Galeri atau izinkan akses di Pengaturan.", "Camera permission is off. Use Gallery or allow camera access in Settings.")
        } else {
            ""
        }
    }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            preview = uri
            controller.unbind()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (!handedOff) preview?.let { TemporaryMedia.deleteCapture(context, it) }
            controller.unbind()
        }
    }

    LaunchedEffect(Unit) {
        if (!permitted) permission.launch(Manifest.permission.CAMERA)
    }

    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(900)
            focusPoint = null
        }
    }

    DisposableEffect(owner, permitted, preview) {
        if (permitted && preview == null) {
            controller.bind(owner)
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) controller.unbind()
            else if (event == Lifecycle.Event.ON_RESUME && permitted && preview == null) controller.bind(owner)
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
        }
    }

    var resumed by remember { mutableStateOf(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, _ ->
            resumed = owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    var flash by remember { mutableStateOf(false) }
    val reduced = android.provider.Settings.Global.getFloat(
        context.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    ) == 0f
    val scan = if (!reduced && resumed && preview == null) {
        val transition = rememberInfiniteTransition(label = "receipt scan")
        transition.animateFloat(
            .15f,
            .85f,
            infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Reverse),
            label = "scan line"
        ).value
    } else .5f

    preview?.let { uri ->
        V6ReceiptPhotoReview(
            uri = uri,
            retake = {
                TemporaryMedia.deleteCapture(context, uri)
                preview = null
                taking = false
            },
            usePhoto = {
                handedOff = true
                captured(uri)
            },
            onUseProcessed = { finalUri, editedOcr ->
                handedOff = true
                if (onCapturedWithOcr != null) onCapturedWithOcr(finalUri, editedOcr)
                else captured(finalUri)
            }
        )
        return
    }

    Dialog(
        onDismissRequest = dismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .testTag("receipt-camera")
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (permitted) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            setOnTouchListener { _, ev ->
                                if (ev.action == MotionEvent.ACTION_UP) {
                                    focusPoint = Offset(ev.x, ev.y)
                                    controller.focusAt(ev.x, ev.y)
                                }
                                true
                            }
                            controller.previewView = this
                            controller.bind(owner)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(UiCopy.key(R.string.ui_allow_camera_access_or_choose_gallery_c5802a72), color = Color.White)
            }

            V6ScannerChrome(
                permitted = permitted,
                taking = taking,
                error = error,
                flash = flash,
                back = dismiss,
                toggleFlash = {
                    val next = !flash
                    if (controller.flash(next)) flash = next
                    else error = v6Text("Flash tidak tersedia di kamera ini.", "Flash is unavailable on this camera.")
                },
                gallery = {
                    gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                capture = {
                    error = ""
                    taking = true
                    controller.capture { uri ->
                        preview = uri
                        taking = false
                        controller.unbind()
                    }
                },
                scan = scan,
                focusPoint = focusPoint,
                onRetryPermission = { permission.launch(Manifest.permission.CAMERA) }
            )
        }
    }
}
