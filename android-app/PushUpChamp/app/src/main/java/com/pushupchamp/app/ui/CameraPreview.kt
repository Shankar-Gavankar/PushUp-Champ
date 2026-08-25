package com.pushupchamp.app.ui

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import com.pushupchamp.app.vision.PoseLandmarkerHelper
import com.pushupchamp.app.vision.toBitmap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * CameraX preview + frame analyzer, wired to [PoseLandmarkerHelper].
 * This is the Android equivalent of the Python prototype's
 * `cv2.VideoCapture(0)` capture loop feeding frames into `pose.process()`.
 */
@Composable
fun CameraPreview(
    onPoseResult: (PoseLandmarkerResult, Long) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor: ExecutorService = remember { Executors.newSingleThreadExecutor() }

    val poseHelper = remember {
        PoseLandmarkerHelper(
            context = context,
            listener = object : PoseLandmarkerHelper.LandmarkerListener {
                override fun onResults(result: PoseLandmarkerResult, inputWidth: Int, inputHeight: Int) {
                    onPoseResult(result, System.currentTimeMillis())
                }
                override fun onError(error: String) {
                    onError(error)
                }
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
            poseHelper.close()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            startCamera(ctx, previewView, lifecycleOwner, cameraExecutor, poseHelper, onError)
            previewView
        }
    )
}

private fun startCamera(
    context: Context,
    previewView: PreviewView,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    executor: ExecutorService,
    poseHelper: PoseLandmarkerHelper,
    onError: (String) -> Unit
) {
    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
    cameraProviderFuture.addListener({
        try {
            val cameraProvider = cameraProviderFuture.get()

            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            val imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            imageAnalysis.setAnalyzer(executor) { imageProxy ->
                try {
                    val rotation = imageProxy.imageInfo.rotationDegrees
                    val bitmap = imageProxy.toBitmap(rotation)
                    poseHelper.detectLiveStream(bitmap, System.currentTimeMillis())
                } catch (e: Exception) {
                    onError("Frame analysis failed: ${e.message}")
                } finally {
                    imageProxy.close()
                }
            }

            // Front camera — the user is doing pushups facing the phone,
            // same framing as the tutorial.gif in the original repo.
            val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA

            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(lifecycleOwner, cameraSelector, preview, imageAnalysis)
        } catch (e: Exception) {
            onError("Camera bind failed: ${e.message}")
        }
    }, androidx.core.content.ContextCompat.getMainExecutor(context))
}
