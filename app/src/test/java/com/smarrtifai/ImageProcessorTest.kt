package com.smarrtifai

import com.smarrtifai.cv.BodyTrackingData
import com.smarrtifai.cv.ImageProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageProcessorTest {

    @Test
    fun `default BodyTrackingData has sensible defaults`() {
        val data = BodyTrackingData()
        assertFalse(data.isTracked)
        assertEquals(0.5f, data.headX, 0.001f)
        assertEquals(0.35f, data.leftShoulderX, 0.001f)
        assertEquals(0.65f, data.rightShoulderX, 0.001f)
        assertEquals(175.0f, data.estimatedHeight, 0.001f)
        assertEquals(42.0f, data.estimatedShoulderWidth, 0.001f)
        assertEquals(85.0f, data.estimatedHipWidth, 0.001f)
    }

    @Test
    fun `estimateBodyMetrics returns expected values for average adult`() {
        // shoulderWidthRatio ~0.35 on 640px frame -> ~33.6 cm shoulder
        val metrics = ImageProcessor.estimateBodyMetrics(
            width = 640,
            shoulderWidthRatio = 0.35f,
            hipWidthRatio = 0.30f
        )
        assertEquals(0.35f * 640 * 0.15f, metrics.estimatedShoulderWidth, 0.001f)
        assertEquals(55f, metrics.estimatedHipWidth, 0.001f) // clamped to realistic minimum
        assertEquals(150f + 0.35f * 75f, metrics.estimatedHeight, 0.001f)
        assertEquals(metrics.estimatedShoulderWidth / metrics.estimatedHipWidth, metrics.shoulderToHipRatio, 0.001f)
    }

    @Test
    fun `estimateBodyMetrics clamps values to realistic ranges`() {
        // Very narrow ratios should be clamped to minimum realistic body measurements
        val narrowMetrics = ImageProcessor.estimateBodyMetrics(
            width = 640,
            shoulderWidthRatio = 0.01f,
            hipWidthRatio = 0.01f
        )
        assertEquals(30f, narrowMetrics.estimatedShoulderWidth, 0.001f)
        assertEquals(55f, narrowMetrics.estimatedHipWidth, 0.001f)
        assertEquals(150f + 0.01f * 75f, narrowMetrics.estimatedHeight, 0.001f)

        // Wide ratios should be clamped to maximum realistic body measurements
        val wideMetrics = ImageProcessor.estimateBodyMetrics(
            width = 640,
            shoulderWidthRatio = 0.85f,
            hipWidthRatio = 0.85f
        )
        assertEquals(65f, wideMetrics.estimatedShoulderWidth, 0.001f)
        assertEquals(0.85f * 640 * 0.15f, wideMetrics.estimatedHipWidth, 0.001f) // not clamped, realistic
        assertEquals(210f, wideMetrics.estimatedHeight, 0.001f)
    }

    @Test
    fun `colorDistance calculates Manhattan distance correctly`() {
        assertEquals(0, ImageProcessor.colorDistance(100, 100, 100, 100, 100, 100))
        assertEquals(60, ImageProcessor.colorDistance(100, 100, 100, 120, 120, 120))
        assertEquals(255 * 3, ImageProcessor.colorDistance(0, 0, 0, 255, 255, 255))
    }

    @Test
    fun `tracked BodyTrackingData returns calculated metrics`() {
        val data = BodyTrackingData(
            isTracked = true,
            estimatedHeight = 180f,
            estimatedShoulderWidth = 45f,
            estimatedHipWidth = 90f,
            shoulderToHipRatio = 0.5f
        )
        assertTrue(data.isTracked)
        assertEquals(180f, data.estimatedHeight, 0.001f)
        assertEquals(0.5f, data.shoulderToHipRatio, 0.001f)
    }
}
