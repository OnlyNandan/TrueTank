package com.truetank.app.ui.scan

import android.content.Context
import android.net.Uri
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.truetank.app.domain.ocr.OcrTextLine
import com.truetank.app.domain.ocr.ScanMode
import com.truetank.app.ui.theme.ElectricBlueAccent
import com.truetank.app.ui.theme.EmeraldAccent
import java.io.File
import java.util.concurrent.Executors

@Composable
fun RoiOverlay(
    mode: ScanMode,
    modifier: Modifier = Modifier
) {
    val accent = when (mode) {
        ScanMode.RECEIPT -> EmeraldAccent
        ScanMode.PUMP_METER -> ElectricBlueAccent
        ScanMode.ODOMETER -> Color(0xFFF59E0B)
        ScanMode.MANUAL -> Color.Transparent
    }

    if (mode == ScanMode.MANUAL) return

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = Color.Black.copy(alpha = 0.45f))

        val (widthFrac, heightFrac) = when (mode) {
            ScanMode.RECEIPT -> 0.78f to 0.72f
            ScanMode.PUMP_METER -> 0.86f to 0.48f
            ScanMode.ODOMETER -> 0.82f to 0.28f
            ScanMode.MANUAL -> 0f to 0f
        }

        val boxW = size.width * widthFrac
        val boxH = size.height * heightFrac
        val left = (size.width - boxW) / 2f
        val top = (size.height - boxH) / 2f

        drawRoundRect(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(14.dp.toPx()),
            blendMode = BlendMode.Clear
        )

        drawRoundRect(
            color = accent,
            topLeft = Offset(left, top),
            size = Size(boxW, boxH),
            cornerRadius = CornerRadius(14.dp.toPx()),
            style = Stroke(width = 2.5.dp.toPx())
        )
    }
}

class LocalMlKitController(private val context: Context) {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val executor = Executors.newSingleThreadExecutor()

    fun recognizeFromFile(
        file: File,
        onResult: (List<OcrTextLine>, Long) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        val startMs = System.currentTimeMillis()
        runCatching { InputImage.fromFilePath(context, Uri.fromFile(file)) }
            .onFailure(onError)
            .onSuccess { input ->
                recognizer.process(input)
                    .addOnSuccessListener { visionText ->
                        val elapsed = System.currentTimeMillis() - startMs
                        onResult(visionText.toOcrTextLines(), elapsed)
                    }
                    .addOnFailureListener(onError)
            }
    }

    fun captureAndRecognize(
        imageCapture: ImageCapture,
        outputDir: File,
        onResult: (List<OcrTextLine>, File, Long) -> Unit,
        onError: (Throwable) -> Unit
    ) {
        outputDir.mkdirs()
        val photoFile = File(outputDir, "scan_${System.currentTimeMillis()}.jpg")
        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()

        imageCapture.takePicture(
            outputOptions,
            executor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    recognizeFromFile(
                        file = photoFile,
                        onResult = { lines, elapsed -> onResult(lines, photoFile, elapsed) },
                        onError = onError
                    )
                }

                override fun onError(exception: ImageCaptureException) {
                    onError(exception)
                }
            }
        )
    }

    fun close() {
        recognizer.close()
        executor.shutdown()
    }
}

private fun Text.toOcrTextLines(): List<OcrTextLine> =
    textBlocks.flatMap { block ->
        block.lines.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            OcrTextLine(
                text = line.text,
                left = box.left.toFloat(),
                top = box.top.toFloat(),
                right = box.right.toFloat(),
                bottom = box.bottom.toFloat()
            )
        }
    }

@Composable
fun CameraPreviewPane(
    mode: ScanMode,
    torchEnabled: Boolean,
    onImageCaptureReady: (ImageCapture) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(torchEnabled, boundCamera) {
        runCatching {
            boundCamera?.cameraControl?.enableTorch(torchEnabled)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            val provider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }
            val imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
            onImageCaptureReady(imageCapture)

            runCatching {
                provider.unbindAll()
                boundCamera = provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
                boundCamera?.cameraControl?.enableTorch(torchEnabled)
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching {
                boundCamera?.cameraControl?.enableTorch(false)
                cameraProviderFuture.get().unbindAll()
            }
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )
        RoiOverlay(mode = mode)
    }
}
