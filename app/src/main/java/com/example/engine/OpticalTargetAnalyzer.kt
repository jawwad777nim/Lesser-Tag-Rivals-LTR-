package com.example.engine

import android.graphics.Color
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.model.DetectionMode
import com.example.model.TargetLockResult
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

class OpticalTargetAnalyzer(
    private val onResult: (TargetLockResult) -> Unit
) : ImageAnalysis.Analyzer {

    @Volatile
    var targetHue: Float = 0f

    @Volatile
    var targetHueTolerance: Float = 18f

    @Volatile
    var targetMinSat: Float = 0.34f

    @Volatile
    var detectionMode: DetectionMode = DetectionMode.DUAL

    private val barcodeOptions = BarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .build()

    private val barcodeScanner = BarcodeScanning.getClient(barcodeOptions)
    private val isScanningQr = AtomicBoolean(false)
    private var lastQrScanMs = 0L
    private var lastQrDetectedMs = 0L
    private var lastQrPlayerId: String? = null
    private var lastQrCallsign: String? = null
    private var lastQrTeamCode: String? = null

    private val hsvScratch = FloatArray(3)

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val now = SystemClock.elapsedRealtime()
        val colorStats = computeReticleColorStats(imageProxy)

        val shouldScanQr = detectionMode != DetectionMode.COLOR_LOCK &&
            (now - lastQrScanMs >= 140L) &&
            isScanningQr.compareAndSet(false, true)

        val mediaImage = imageProxy.image
        if (shouldScanQr && mediaImage != null) {
            lastQrScanMs = now
            val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            barcodeScanner.process(inputImage)
                .addOnSuccessListener { barcodes ->
                    val ltrQr = barcodes.firstNotNullOfOrNull { barcode ->
                        barcode.rawValue?.takeIf { it.startsWith("LTR:") }
                    }
                    if (ltrQr != null) {
                        val parts = ltrQr.split(":")
                        if (parts.size >= 4) {
                            lastQrPlayerId = parts[1]
                            lastQrCallsign = parts[2]
                            lastQrTeamCode = parts[3]
                            lastQrDetectedMs = SystemClock.elapsedRealtime()
                        }
                    }
                }
                .addOnCompleteListener {
                    emitCombined(colorStats)
                    isScanningQr.set(false)
                    imageProxy.close()
                }
        } else {
            emitCombined(colorStats)
            imageProxy.close()
        }
    }

    private fun emitCombined(stats: ColorStats) {
        val now = SystemClock.elapsedRealtime()
        val qrFresh = (now - lastQrDetectedMs) < 950L && lastQrPlayerId != null
        val activeQrId = if (qrFresh) lastQrPlayerId else null
        val activeQrName = if (qrFresh) lastQrCallsign else null
        val activeQrTeam = if (qrFresh) lastQrTeamCode else null

        val effectiveRatio = if (detectionMode == DetectionMode.QR_BADGE) 0f else stats.matchRatio
        val lockStrength = when {
            activeQrId != null -> 1.0f
            detectionMode == DetectionMode.QR_BADGE -> 0f
            else -> (effectiveRatio * 2.2f).coerceIn(0f, 1f)
        }
        val isLocked = when (detectionMode) {
            DetectionMode.QR_BADGE -> activeQrId != null
            DetectionMode.COLOR_LOCK -> effectiveRatio >= 0.22f
            DetectionMode.DUAL -> activeQrId != null || effectiveRatio >= 0.22f
        }

        onResult(
            TargetLockResult(
                colorMatchRatio = effectiveRatio,
                sampledHue = stats.avgHue,
                sampledSat = stats.avgSat,
                sampledVal = stats.avgVal,
                qrPlayerId = activeQrId,
                qrCallsign = activeQrName,
                qrTeamCode = activeQrTeam,
                lockStrength = lockStrength,
                isLocked = isLocked
            )
        )
    }

    private fun computeReticleColorStats(image: ImageProxy): ColorStats {
        if (image.planes.size < 3) return ColorStats()
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]

        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val width = image.width
        val height = image.height
        if (width <= 0 || height <= 0) return ColorStats()

        val yRowStride = yPlane.rowStride
        val yPixelStride = yPlane.pixelStride
        val uvRowStride = uPlane.rowStride
        val uvPixelStride = uPlane.pixelStride

        // Inspect central 22% tactical reticle window
        val startX = (width * 0.39f).toInt().coerceAtLeast(0)
        val endX = (width * 0.61f).toInt().coerceAtMost(width - 1)
        val startY = (height * 0.39f).toInt().coerceAtLeast(0)
        val endY = (height * 0.61f).toInt().coerceAtMost(height - 1)
        val step = 4

        var total = 0
        var matched = 0
        var sinSum = 0.0
        var cosSum = 0.0
        var satSum = 0.0
        var valSum = 0.0

        val targetH = targetHue
        val tol = targetHueTolerance
        val minS = targetMinSat

        for (row in startY..endY step step) {
            val uvRow = row / 2
            for (col in startX..endX step step) {
                val uvCol = col / 2
                val yIdx = row * yRowStride + col * yPixelStride
                val uvIdx = uvRow * uvRowStride + uvCol * uvPixelStride

                if (yIdx >= yBuf.limit() || uvIdx >= uBuf.limit() || uvIdx >= vBuf.limit()) continue

                val y = (yBuf.get(yIdx).toInt() and 0xFF)
                val u = (uBuf.get(uvIdx).toInt() and 0xFF) - 128
                val v = (vBuf.get(uvIdx).toInt() and 0xFF) - 128

                val r = (y + 1.370705f * v).toInt().coerceIn(0, 255)
                val g = (y - 0.337633f * u - 0.698001f * v).toInt().coerceIn(0, 255)
                val b = (y + 1.732446f * u).toInt().coerceIn(0, 255)

                Color.RGBToHSV(r, g, b, hsvScratch)
                val h = hsvScratch[0]
                val s = hsvScratch[1]
                val br = hsvScratch[2]

                val rad = Math.toRadians(h.toDouble())
                sinSum += kotlin.math.sin(rad)
                cosSum += kotlin.math.cos(rad)
                satSum += s
                valSum += br
                total++

                if (s >= minS && br >= 0.16f && hueDistance(h, targetH) <= tol) {
                    matched++
                }
            }
        }

        if (total == 0) return ColorStats()
        val avgRad = kotlin.math.atan2(sinSum / total, cosSum / total)
        var avgDeg = Math.toDegrees(avgRad).toFloat()
        if (avgDeg < 0f) avgDeg += 360f

        return ColorStats(
            matchRatio = matched.toFloat() / total.toFloat(),
            avgHue = avgDeg,
            avgSat = (satSum / total).toFloat(),
            avgVal = (valSum / total).toFloat()
        )
    }

    private fun hueDistance(a: Float, b: Float): Float {
        val diff = abs(a - b)
        return minOf(diff, 360f - diff)
    }

    fun close() {
        try {
            barcodeScanner.close()
        } catch (_: Throwable) {
        }
    }

    private data class ColorStats(
        val matchRatio: Float = 0f,
        val avgHue: Float = 0f,
        val avgSat: Float = 0f,
        val avgVal: Float = 0f
    )
}
