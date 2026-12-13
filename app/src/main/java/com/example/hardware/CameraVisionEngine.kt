package com.example.hardware

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Base64
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.LifecycleCameraController
import com.example.data.CameraVisionMode
import com.example.data.DetectedFaceInfo
import com.example.data.SavedFaceProfile
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executor
import kotlin.math.hypot
import kotlin.math.sqrt

object CameraVisionEngine {

    private val faceDetector by lazy {
        val opts = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .enableTracking()
            .build()
        FaceDetection.getClient(opts)
    }

    private val textRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    fun captureBase64Frame(
        controller: LifecycleCameraController,
        executor: Executor,
        onCaptured: (String?) -> Unit
    ) {
        controller.takePicture(
            executor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val base64 = runCatching {
                        val rawBmp = image.toBitmap()
                        val rotated = rotateBitmapIfNeeded(rawBmp, image.imageInfo.rotationDegrees)
                        encodeBitmapToBase64Jpeg(rotated, maxWidth = 960)
                    }.getOrNull()
                    image.close()
                    onCaptured(base64)
                }

                override fun onError(exception: ImageCaptureException) {
                    onCaptured(null)
                }
            }
        )
    }

    @OptIn(ExperimentalGetImage::class)
    fun analyzeFrame(
        imageProxy: ImageProxy,
        mode: CameraVisionMode,
        isFrontCamera: Boolean,
        savedProfiles: List<SavedFaceProfile>,
        onFaces: (List<DetectedFaceInfo>) -> Unit,
        onOcrText: (String) -> Unit
    ) {
        val mediaImage = imageProxy.image
        if (mediaImage == null || mode == CameraVisionMode.AI_VISION) {
            imageProxy.close()
            return
        }
        val rot = imageProxy.imageInfo.rotationDegrees
        val input = InputImage.fromMediaImage(mediaImage, rot)
        val imgW = if (rot == 90 || rot == 270) imageProxy.height.toFloat() else imageProxy.width.toFloat()
        val imgH = if (rot == 90 || rot == 270) imageProxy.width.toFloat() else imageProxy.height.toFloat()

        when (mode) {
            CameraVisionMode.FACE_DETECT -> {
                faceDetector.process(input)
                    .addOnSuccessListener { faces ->
                        val mapped = faces.map { face ->
                            val sig = extractFaceGeometrySignature(face)
                            val match = if (sig != null) matchFaceSignature(sig, savedProfiles) else null
                            val b = face.boundingBox
                            var l = (b.left / imgW).coerceIn(0f, 1f)
                            var r = (b.right / imgW).coerceIn(0f, 1f)
                            if (isFrontCamera) {
                                val nl = 1f - r
                                val nr = 1f - l
                                l = nl
                                r = nr
                            }
                            DetectedFaceInfo(
                                trackingId = face.trackingId,
                                leftNorm = l,
                                topNorm = (b.top / imgH).coerceIn(0f, 1f),
                                rightNorm = r,
                                bottomNorm = (b.bottom / imgH).coerceIn(0f, 1f),
                                smilingProb = face.smilingProbability?.takeIf { it >= 0f },
                                matchedName = match?.first?.name,
                                matchedNote = match?.first?.note,
                                confidencePct = match?.second ?: 0,
                                signature = sig
                            )
                        }
                        onFaces(mapped)
                    }
                    .addOnCompleteListener {
                        imageProxy.close()
                    }
            }

            CameraVisionMode.LIVE_OCR -> {
                textRecognizer.process(input)
                    .addOnSuccessListener { visionText ->
                        val clean = visionText.text
                            .lines()
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .take(6)
                            .joinToString("\n")
                        onOcrText(clean)
                    }
                    .addOnCompleteListener {
                        imageProxy.close()
                    }
            }

            CameraVisionMode.AI_VISION -> {
                imageProxy.close()
            }
        }
    }

    /**
     * Extracts a scale-invariant 8D geometric face descriptor from ML Kit facial landmarks.
     * Normalized by inter-ocular distance so camera distance does not skew matching.
     */
    fun extractFaceGeometrySignature(face: Face): List<Float>? {
        val leftEye = face.getLandmark(FaceLandmark.LEFT_EYE)?.position ?: return null
        val rightEye = face.getLandmark(FaceLandmark.RIGHT_EYE)?.position ?: return null
        val nose = face.getLandmark(FaceLandmark.NOSE_BASE)?.position ?: return null
        val mouthLeft = face.getLandmark(FaceLandmark.MOUTH_LEFT)?.position ?: return null
        val mouthRight = face.getLandmark(FaceLandmark.MOUTH_RIGHT)?.position ?: return null

        val eyeDist = hypot((rightEye.x - leftEye.x).toDouble(), (rightEye.y - leftEye.y).toDouble()).toFloat()
        if (eyeDist < 8f) return null

        val midEyeX = (leftEye.x + rightEye.x) / 2f
        val midEyeY = (leftEye.y + rightEye.y) / 2f
        val mouthMidX = (mouthLeft.x + mouthRight.x) / 2f
        val mouthMidY = (mouthLeft.y + mouthRight.y) / 2f

        val noseFromEye = hypot((nose.x - midEyeX).toDouble(), (nose.y - midEyeY).toDouble()).toFloat() / eyeDist
        val mouthWidth = hypot((mouthRight.x - mouthLeft.x).toDouble(), (mouthRight.y - mouthLeft.y).toDouble()).toFloat() / eyeDist
        val mouthFromEye = hypot((mouthMidX - midEyeX).toDouble(), (mouthMidY - midEyeY).toDouble()).toFloat() / eyeDist
        val mouthFromNose = hypot((mouthMidX - nose.x).toDouble(), (mouthMidY - nose.y).toDouble()).toFloat() / eyeDist
        val leftEyeToMouth = hypot((mouthLeft.x - leftEye.x).toDouble(), (mouthLeft.y - leftEye.y).toDouble()).toFloat() / eyeDist
        val rightEyeToMouth = hypot((mouthRight.x - rightEye.x).toDouble(), (mouthRight.y - rightEye.y).toDouble()).toFloat() / eyeDist
        val boxAspect = (face.boundingBox.width().toFloat() / face.boundingBox.height().coerceAtLeast(1).toFloat())

        val leftCheek = face.getLandmark(FaceLandmark.LEFT_CHEEK)?.position
        val rightCheek = face.getLandmark(FaceLandmark.RIGHT_CHEEK)?.position
        val cheekRatio = if (leftCheek != null && rightCheek != null) {
            hypot((rightCheek.x - leftCheek.x).toDouble(), (rightCheek.y - leftCheek.y).toDouble()).toFloat() / eyeDist
        } else {
            1.65f
        }

        val vec = listOf(
            noseFromEye,
            mouthWidth,
            mouthFromEye,
            mouthFromNose,
            leftEyeToMouth,
            rightEyeToMouth,
            boxAspect,
            cheekRatio
        )
        // L2-normalize descriptor
        val norm = sqrt(vec.sumOf { (it * it).toDouble() }).toFloat().coerceAtLeast(1e-4f)
        return vec.map { it / norm }
    }

    fun matchFaceSignature(
        signature: List<Float>,
        profiles: List<SavedFaceProfile>
    ): Pair<SavedFaceProfile, Int>? {
        if (profiles.isEmpty()) return null
        var bestProfile: SavedFaceProfile? = null
        var bestDist = Float.MAX_VALUE

        for (profile in profiles) {
            if (profile.signature.size != signature.size) continue
            var sq = 0f
            for (i in signature.indices) {
                val d = signature[i] - profile.signature[i]
                sq += d * d
            }
            val dist = sqrt(sq)
            if (dist < bestDist) {
                bestDist = dist
                bestProfile = profile
            }
        }
        val winner = bestProfile ?: return null
        // Strict threshold for normalized 8D geometry vector
        val confidence = ((1f - (bestDist / 0.22f)) * 100f).toInt().coerceIn(0, 99)
        return if (confidence >= 68) winner to confidence else null
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun encodeBitmapToBase64Jpeg(bitmap: Bitmap, maxWidth: Int = 960): String {
        val scaled = if (bitmap.width > maxWidth) {
            val ratio = maxWidth.toFloat() / bitmap.width.toFloat()
            Bitmap.createScaledBitmap(bitmap, maxWidth, (bitmap.height * ratio).toInt().coerceAtLeast(1), true)
        } else {
            bitmap
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
