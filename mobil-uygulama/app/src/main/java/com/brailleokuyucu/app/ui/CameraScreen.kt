package com.brailleokuyucu.app.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.Surface
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.brailleokuyucu.app.R
import java.io.File
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow

@Composable
fun CameraScreen(
    notice: String?,
    shutterKey: Flow<Unit>,
    onReady: () -> Unit,
    onPermissionNeeded: () -> Unit,
    onCaptured: (File) -> Unit,
    onCaptureFailed: () -> Unit,
    onPicked: (Uri) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    fun hasPermission() = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

    var granted by remember { mutableStateOf(hasPermission()) }
    // İzin sistem ayarlarından verilip dönülmüş olabilir.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = hasPermission() }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) {
        if (it != null) onPicked(it)
    }
    val pickPhoto = {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    val header = @Composable {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ScreenTitle("Braille Okuyucu", Modifier.weight(1f))
            TextButton(
                onOpenSettings,
                Modifier.heightIn(min = 56.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = Paper),
            ) {
                Icon(painterResource(R.drawable.ic_settings), null, Modifier.size(24.dp))
                Text(
                    "Ayarlar",
                    Modifier.padding(start = 8.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
        if (notice != null) Notice(notice, Modifier.fillMaxWidth())
    }

    if (granted) {
        CameraContent(
            header, shutterKey, notice == null, onReady, onCaptured, onCaptureFailed, pickPhoto,
        )
    } else {
        LaunchedEffect(Unit) { onPermissionNeeded() }
        PermissionContent(header, onResult = { granted = it }, onPick = pickPhoto)
    }
}

@Composable
private fun CameraContent(
    header: @Composable () -> Unit,
    shutterKey: Flow<Unit>,
    announceReady: Boolean,
    onReady: () -> Unit,
    onCaptured: (File) -> Unit,
    onCaptureFailed: () -> Unit,
    onPick: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var capturing by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    val hasTorch = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
    }

    val previewView = remember {
        PreviewView(context).apply {
            setBackgroundColor(InkRaised.toArgb())
            // Çekilen karenin tamamı görünsün, kenarlar kırpılmasın.
            scaleType = PreviewView.ScaleType.FIT_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    // Yön ekrana sabitlenir. Telefon sayfaya paralelken yön algılayıcısı yanıldığından fotoğraf
    // yan dönebiliyordu; şimdi önizlemede yukarıda ne varsa fotoğrafta da o yukarıdadır.
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .setTargetRotation(view.display?.rotation ?: Surface.ROTATION_0)
            // Küçük Braille noktaları kaybolmasın diye kameranın en yüksek 4:3 çözünürlüğü istenir.
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                    .build(),
            )
            .build()
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    LaunchedEffect(lifecycleOwner) {
        val provider = ProcessCameraProvider.awaitInstance(context)
        val preview = Preview.Builder()
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build(),
            )
            .build()
            .apply { surfaceProvider = previewView.surfaceProvider }
        try {
            camera = provider.bindToLifecycle(
                lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture,
            )
            awaitCancellation()
        } catch (e: IllegalArgumentException) {
            // Arka kamera yok: önizleme boş kalır, çekim denenirse hata söylenir; galeri çalışır.
        } finally {
            provider.unbind(preview, imageCapture)
        }
    }
    // CameraX, uygulama arka plana gidince feneri kapatır; düğme de bunu göstersin.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { torchOn = false }

    var announced by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!announced && announceReady) onReady()
        announced = true
    }

    fun capture() {
        if (capturing) return
        capturing = true
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        val file = File.createTempFile("page", ".jpg", context.cacheDir)
        fun fail() {
            capturing = false
            file.delete()
            onCaptureFailed()
        }
        imageCapture.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    capturing = false
                    onCaptured(file)
                }

                override fun onError(exception: ImageCaptureException) = fail()
            },
        )
    }
    val currentCapture by rememberUpdatedState(::capture)
    LaunchedEffect(shutterKey) { shutterKey.collect { currentCapture() } }

    ScreenFrame(
        action = {
            ActionSlab(if (capturing) "Çekiliyor" else "Çek ve oku", ::capture) {
                BrailleCell(height = 64.dp, color = Ink, raised = setOf(1, 3, 5)) // "o" harfi
            }
        },
    ) {
        header()
        if (announceReady) {
            Text(
                "Sayfanın tamamını köşelerin içine alın.",
                style = MaterialTheme.typography.bodyLarge,
                color = PaperDim,
            )
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Kare 4:3 çekilir; kutu aynı oranda olunca görünen alan çekilen alanın tamamıdır.
            Box(Modifier.aspectRatio(3f / 4f).clip(RoundedCornerShape(24.dp)).background(InkRaised)) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                        .semantics { contentDescription = "Kamera görüntüsü" },
                )
                PageGuide(Modifier.fillMaxSize())
            }
        }
        ToolRow {
            SecondaryButton("Galeriden seç", onPick, Modifier.weight(1f).fillMaxHeight(), icon = R.drawable.ic_gallery)
            if (hasTorch) {
                SecondaryButton(
                    if (torchOn) "Işığı kapat" else "Işığı aç",
                    onClick = {
                        torchOn = !torchOn
                        camera?.cameraControl?.enableTorch(torchOn)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    icon = R.drawable.ic_light,
                    active = torchOn,
                )
            }
        }
    }
}

/** Sayfanın sığdırılacağı alanı gösteren köşeler; koyu kenar, beyaz kâğıtta da seçilmesini sağlar. */
@Composable
private fun PageGuide(modifier: Modifier) = Canvas(modifier) {
    val inset = 20.dp.toPx()
    val arm = 36.dp.toPx()
    val corners = Path().apply {
        for (x in listOf(inset to 1f, size.width - inset to -1f)) {
            for (y in listOf(inset to 1f, size.height - inset to -1f)) {
                val corner = Offset(x.first, y.first)
                moveTo(corner.x + arm * x.second, corner.y)
                lineTo(corner.x, corner.y)
                lineTo(corner.x, corner.y + arm * y.second)
            }
        }
    }
    for ((color, width) in listOf(Ink to 8.dp, Paper to 4.dp)) {
        drawPath(corners, color, style = Stroke(width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
@Composable
private fun PermissionContent(
    header: @Composable () -> Unit,
    onResult: (Boolean) -> Unit,
    onPick: () -> Unit,
) {
    val context = LocalContext.current
    val activity = context as Activity
    var blocked by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        // Sistem artık soru penceresi göstermiyorsa tek yol uygulama ayarlarıdır.
        blocked = !ok && !ActivityCompat.shouldShowRequestPermissionRationale(
            activity, Manifest.permission.CAMERA,
        )
        onResult(ok)
    }

    val openSettings = {
        context.startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null),
            ),
        )
    }
    ScreenFrame(
        action = {
            ActionSlab(
                if (blocked) "Uygulama ayarlarını aç" else "Kameraya izin ver",
                onClick = {
                    if (blocked) openSettings() else request.launch(Manifest.permission.CAMERA)
                },
            )
        },
    ) {
        header()
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            BrailleCell(height = 120.dp, color = Paper, raised = setOf(1, 3, 5))
            Text("Kamera izni gerekiyor", style = MaterialTheme.typography.headlineMedium)
            Text(
                if (blocked) "İzin kapalı. Uygulama ayarlarında İzinler bölümünden kamerayı açın."
                else "Braille sayfanın fotoğrafını çekebilmek için kameraya erişim verin.",
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        SecondaryButton(
            "Galeriden seç", onPick, Modifier.fillMaxWidth(), icon = R.drawable.ic_gallery,
        )
    }
}