package com.smarrtifai.cv

import android.graphics.Bitmap
import android.graphics.Color
import android.media.Image
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class BodyTrackingData(
    val isTracked: Boolean = false,
    val headX: Float = 0.5f,
    val headY: Float = 0.2f,
    val leftShoulderX: Float = 0.35f,
    val leftShoulderY: Float = 0.35f,
    val rightShoulderX: Float = 0.65f,
    val rightShoulderY: Float = 0.35f,
    val leftHipX: Float = 0.38f,
    val leftHipY: Float = 0.62f,
    val rightHipX: Float = 0.62f,
    val rightHipY: Float = 0.62f,
    val estimatedHeight: Float = 175.0f,
    val estimatedShoulderWidth: Float = 42.0f,
    val estimatedHipWidth: Float = 85.0f,
    val shoulderToHipRatio: Float = 0.49f
)

object ImageProcessor {
    private var lastLeftShoulderX = 0.35f
    private var lastRightShoulderX = 0.65f
    private var lastLeftHipX = 0.38f
    private var lastRightHipX = 0.62f

    /**
     * Processes a YUV camera frame and estimates body landmarks.
     * Uses horizontal intensity edge-gradient scanners to identify
     * shoulder and hip contours without external ML libraries.
     */
    fun processFrame(image: Image): BodyTrackingData {
        val planes = image.planes
        if (planes.isEmpty()) return BodyTrackingData()

        val yBuffer = planes[0].buffer
        val width = image.width
        val height = image.height
        val rowStride = planes[0].rowStride
        val pixelStride = planes[0].pixelStride

        // 1. Detect shoulders (upper torso)
        val shoulderResult = detectHorizontalRegion(
            yBuffer = yBuffer,
            width = width,
            height = height,
            rowStride = rowStride,
            pixelStride = pixelStride,
            yStartRatio = 0.28f,
            yEndRatio = 0.46f,
            edgeThreshold = 28,
            minWidthRatio = 0.22f,
            maxWidthRatio = 0.78f
        )

        // 2. Detect hips (lower torso)
        val hipResult = detectHorizontalRegion(
            yBuffer = yBuffer,
            width = width,
            height = height,
            rowStride = rowStride,
            pixelStride = pixelStride,
            yStartRatio = 0.58f,
            yEndRatio = 0.76f,
            edgeThreshold = 24,
            minWidthRatio = 0.18f,
            maxWidthRatio = 0.80f
        )

        var isTracked = false

        if (shoulderResult.edgeCount > 10) {
            val shoulderWidthFraction = shoulderResult.avgRightX - shoulderResult.avgLeftX
            if (shoulderWidthFraction in 0.22f..0.78f) {
                isTracked = true
                lastLeftShoulderX = lastLeftShoulderX * 0.8f + shoulderResult.avgLeftX * 0.2f
                lastRightShoulderX = lastRightShoulderX * 0.8f + shoulderResult.avgRightX * 0.2f
            }
        }

        if (hipResult.edgeCount > 10) {
            val hipWidthFraction = hipResult.avgRightX - hipResult.avgLeftX
            if (hipWidthFraction in 0.18f..0.80f) {
                isTracked = true
                lastLeftHipX = lastLeftHipX * 0.8f + hipResult.avgLeftX * 0.2f
                lastRightHipX = lastRightHipX * 0.8f + hipResult.avgRightX * 0.2f
            }
        }

        // If only shoulders detected, estimate hip position from shoulder width
        if (shoulderResult.edgeCount > 10 && hipResult.edgeCount <= 10) {
            val shoulderWidthFraction = lastRightShoulderX - lastLeftShoulderX
            lastLeftHipX = lastLeftHipX * 0.9f + (lastLeftShoulderX + shoulderWidthFraction * 0.04f) * 0.1f
            lastRightHipX = lastRightHipX * 0.9f + (lastRightShoulderX - shoulderWidthFraction * 0.04f) * 0.1f
        }

        // 3. Estimate proportions in centimeters
        val metrics = estimateBodyMetrics(
            width = width,
            shoulderWidthRatio = lastRightShoulderX - lastLeftShoulderX,
            hipWidthRatio = lastRightHipX - lastLeftHipX
        )

        return BodyTrackingData(
            isTracked = isTracked,
            headX = (lastLeftShoulderX + lastRightShoulderX) / 2f,
            headY = 0.18f,
            leftShoulderX = lastLeftShoulderX,
            leftShoulderY = 0.35f,
            rightShoulderX = lastRightShoulderX,
            rightShoulderY = 0.35f,
            leftHipX = lastLeftHipX,
            leftHipY = 0.66f,
            rightHipX = lastRightHipX,
            rightHipY = 0.66f,
            estimatedHeight = metrics.estimatedHeight,
            estimatedShoulderWidth = metrics.estimatedShoulderWidth,
            estimatedHipWidth = metrics.estimatedHipWidth,
            shoulderToHipRatio = metrics.shoulderToHipRatio
        )
    }

    private data class RegionResult(
        val avgLeftX: Float = 0f,
        val avgRightX: Float = 0f,
        val edgeCount: Int = 0
    )

    private fun detectHorizontalRegion(
        yBuffer: java.nio.ByteBuffer,
        width: Int,
        height: Int,
        rowStride: Int,
        pixelStride: Int,
        yStartRatio: Float,
        yEndRatio: Float,
        edgeThreshold: Int,
        minWidthRatio: Float,
        maxWidthRatio: Float
    ): RegionResult {
        val yStart = (height * yStartRatio).toInt()
        val yEnd = (height * yEndRatio).toInt()
        val rowStep = 4

        var leftEdgeSum = 0
        var rightEdgeSum = 0
        var edgeCount = 0

        for (y in yStart until yEnd step rowStep) {
            val rowOffset = y * rowStride
            var leftEdgeX = -1
            var rightEdgeX = -1

            // Scan from left to middle for left edge
            for (x in 20 until (width / 2) - 10) {
                val idx1 = rowOffset + x * pixelStride
                val idx2 = rowOffset + (x + 3) * pixelStride
                if (idx2 < yBuffer.capacity()) {
                    val val1 = yBuffer.get(idx1).toInt() and 0xFF
                    val val2 = yBuffer.get(idx2).toInt() and 0xFF
                    if (abs(val1 - val2) > edgeThreshold) {
                        leftEdgeX = x
                        break
                    }
                }
            }

            // Scan from right to middle for right edge
            for (x in (width - 20) downTo (width / 2) + 10) {
                val idx1 = rowOffset + x * pixelStride
                val idx2 = rowOffset + (x - 3) * pixelStride
                if (idx2 < yBuffer.capacity()) {
                    val val1 = yBuffer.get(idx1).toInt() and 0xFF
                    val val2 = yBuffer.get(idx2).toInt() and 0xFF
                    if (abs(val1 - val2) > edgeThreshold) {
                        rightEdgeX = x
                        break
                    }
                }
            }

            if (leftEdgeX != -1 && rightEdgeX != -1 && rightEdgeX > leftEdgeX) {
                val widthFraction = (rightEdgeX - leftEdgeX).toFloat() / width
                if (widthFraction in minWidthRatio..maxWidthRatio) {
                    leftEdgeSum += leftEdgeX
                    rightEdgeSum += rightEdgeX
                    edgeCount++
                }
            }
        }

        return if (edgeCount > 0) {
            RegionResult(
                avgLeftX = (leftEdgeSum.toFloat() / edgeCount) / width,
                avgRightX = (rightEdgeSum.toFloat() / edgeCount) / width,
                edgeCount = edgeCount
            )
        } else {
            RegionResult()
        }
    }

    data class BodyMetrics(
        val estimatedHeight: Float,
        val estimatedShoulderWidth: Float,
        val estimatedHipWidth: Float,
        val shoulderToHipRatio: Float
    )

    /**
     * Pure function to estimate body metrics from normalized shoulder/hip width ratios.
     * Extracted for testability.
     *
     * @param width image width in pixels, used to convert normalized ratios to real-world cm
     */
    fun estimateBodyMetrics(
        width: Int,
        shoulderWidthRatio: Float,
        hipWidthRatio: Float
    ): BodyMetrics {
        // Calibration factor: original implementation used 0.15f per pixel.
        // This maps a 640px-wide frame with 0.35 shoulder ratio to ~33.6 cm shoulder width.
        val pixelToCm = 0.15f
        val shoulderWidthPx = shoulderWidthRatio * width
        val hipWidthPx = hipWidthRatio * width
        val estimatedShoulderWidth = max(30f, min(65f, shoulderWidthPx * pixelToCm))
        val estimatedHipWidth = max(55f, min(130f, hipWidthPx * pixelToCm))
        val estimatedHeight = max(140f, min(210f, 150f + shoulderWidthRatio * 75f))
        val shoulderToHipRatio = if (estimatedHipWidth > 0) estimatedShoulderWidth / estimatedHipWidth else 0.49f
        return BodyMetrics(
            estimatedHeight = estimatedHeight,
            estimatedShoulderWidth = estimatedShoulderWidth,
            estimatedHipWidth = estimatedHipWidth,
            shoulderToHipRatio = shoulderToHipRatio
        )
    }

    /**
     * Pure RGB color distance (Manhattan) for segmentation logic.
     * Extracted for testability.
     */
    fun colorDistance(r1: Int, g1: Int, b1: Int, r2: Int, g2: Int, b2: Int): Int {
        return abs(r1 - r2) + abs(g1 - g2) + abs(b1 - b2)
    }

    /**
     * Segments a flat-laid garment from a neutral background using color differences.
     * Takes background reference samples from the corners of the image.
     */
    fun segmentGarment(src: Bitmap): Bitmap {
        val width = src.width
        val height = src.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        // Sample background colors from corners
        val bg1 = src.getPixel(10, 10)
        val bg2 = src.getPixel(width - 10, 10)
        val bg3 = src.getPixel(10, height - 10)
        val bg4 = src.getPixel(width - 10, height - 10)

        val bgR = (Color.red(bg1) + Color.red(bg2) + Color.red(bg3) + Color.red(bg4)) / 4
        val bgG = (Color.green(bg1) + Color.green(bg2) + Color.green(bg3) + Color.green(bg4)) / 4
        val bgB = (Color.blue(bg1) + Color.blue(bg2) + Color.blue(bg3) + Color.blue(bg4)) / 4

        val threshold = 85 // color distance threshold

        val pixels = IntArray(width * height)
        src.getPixels(pixels, 0, width, 0, 0, width, height)

        for (i in pixels.indices) {
            val color = pixels[i]
            val r = Color.red(color)
            val g = Color.green(color)
            val b = Color.blue(color)

            val dist = colorDistance(r, g, b, bgR, bgG, bgB)

            if (dist < threshold) {
                // Background -> Make fully transparent
                pixels[i] = Color.TRANSPARENT
            } else {
                // Garment -> Retain original color
                pixels[i] = color
            }
        }

        output.setPixels(pixels, 0, width, 0, 0, width, height)
        return output
    }
}
