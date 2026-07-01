package com.smarrtifai.ui

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.view.TextureView
import android.view.ViewGroup
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.smarrtifai.camera.CameraPreviewHelper
import com.smarrtifai.cv.ImageProcessor
import com.smarrtifai.db.DatabaseHelper
import java.io.File
import java.io.FileOutputStream

sealed class ScanState {
    object Preview : ScanState()
    object Processing : ScanState()
    object Segmented : ScanState()
}

@Composable
fun ScanScreen() {
    val context = LocalContext.current
    val dbHelper = remember { DatabaseHelper(context) }

    var scanState by remember { mutableStateOf<ScanState>(ScanState.Preview) }
    var cameraHelper by remember { mutableStateOf<CameraPreviewHelper?>(null) }

    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var segmentedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Animation progress
    val processProgress = remember { Animatable(0f) }

    LaunchedEffect(scanState) {
        if (scanState == ScanState.Processing) {
            processProgress.snapTo(0f)
            processProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(1500, easing = LinearOutSlowInEasing)
            )
            // Run segmentation after animation for visual feedback
            capturedBitmap?.let { captured ->
                segmentedBitmap = ImageProcessor.segmentGarment(captured)
            }
            scanState = ScanState.Segmented
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "GARMENT SEGMENTER",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Lay a garment flat on a contrasting surface. Tap Capture, then remove the background to add it to your wardrobe.",
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        // Camera preview area (when in preview/capture mode)
        if (scanState == ScanState.Preview) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(
                                    surface: SurfaceTexture,
                                    width: Int,
                                    height: Int
                                ) {
                                    cameraHelper = CameraPreviewHelper(ctx, this@apply).apply {
                                        startCamera()
                                    }
                                }

                                override fun onSurfaceTextureSizeChanged(
                                    surface: SurfaceTexture,
                                    width: Int,
                                    height: Int
                                ) {}

                                override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                                    cameraHelper?.stopCamera()
                                    cameraHelper = null
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Camera flip button
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable { cameraHelper?.switchCamera() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "⇄",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Overlay hint
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "Back camera recommended",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Compare panel (Captured vs Segmented)
        if (scanState == ScanState.Processing || scanState == ScanState.Segmented) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Left: Original Capture
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "CAPTURED",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.3f))
                            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        capturedBitmap?.let {
                            Image(
                                bitmap = it.asImageBitmap(),
                                contentDescription = "Captured Garment",
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Right: Segmented result
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "SEGMENTED",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF2A2A2A), Color(0xFF151515))
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (scanState == ScanState.Segmented && segmentedBitmap != null) {
                            Image(
                                bitmap = segmentedBitmap!!.asImageBitmap(),
                                contentDescription = "Segmented Garment",
                                modifier = Modifier.fillMaxSize()
                            )
                        } else if (scanState == ScanState.Processing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(processProgress.value)
                                    .background(Color(0xFF00FFCC).copy(alpha = 0.3f))
                                    .align(Alignment.TopCenter)
                            )
                            Text(
                                text = "Removing background...",
                                color = Color(0xFF00FFCC),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Reset button
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.1f))
                    .clickable {
                        cameraHelper?.startCamera()
                        scanState = ScanState.Preview
                        capturedBitmap = null
                        segmentedBitmap = null
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "RETAKE",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Primary action button
            Box(
                modifier = Modifier
                    .weight(2f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = when (scanState) {
                                ScanState.Segmented -> listOf(Color(0xFF00FFCC), Color(0xFF00FFCC))
                                else -> listOf(Color(0xFF00FFCC), Color(0xFF0099FF))
                            }
                        )
                    )
                    .clickable(enabled = scanState != ScanState.Processing) {
                        when (scanState) {
                            ScanState.Preview -> {
                                cameraHelper?.capturePreviewBitmap()?.let { bitmap ->
                                    // Stop camera to freeze frame and save resources
                                    cameraHelper?.stopCamera()
                                    capturedBitmap = bitmap
                                    scanState = ScanState.Processing
                                } ?: run {
                                    android.widget.Toast.makeText(
                                        context,
                                        "Camera not ready. Please wait...",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                            ScanState.Segmented -> {
                                // Save Segmented Garment to Disk & SQLite
                                segmentedBitmap?.let { segmented ->
                                    try {
                                        val fileName = "custom_garment_${System.currentTimeMillis()}.png"
                                        val file = File(context.filesDir, fileName)
                                        FileOutputStream(file).use { out ->
                                            segmented.compress(Bitmap.CompressFormat.PNG, 100, out)
                                        }
                                        val success = dbHelper.addCustomGarment(
                                            name = "Scanned Garment",
                                            imagePath = file.absolutePath,
                                            colorHex = "#FF0055",
                                            type = "T-Shirt"
                                        )
                                        if (success) {
                                            android.widget.Toast.makeText(
                                                context,
                                                "Saved to Virtual Wardrobe!",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                            scanState = ScanState.Preview
                                            capturedBitmap = null
                                            segmentedBitmap = null
                                            cameraHelper?.startCamera()
                                        } else {
                                            android.widget.Toast.makeText(
                                                context,
                                                "Database save failed",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    } catch (e: Exception) {
                                        android.widget.Toast.makeText(
                                            context,
                                            "Failed to save: ${e.localizedMessage}",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                            else -> {}
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = when (scanState) {
                        ScanState.Preview -> "CAPTURE GARMENT"
                        ScanState.Processing -> "PROCESSING..."
                        ScanState.Segmented -> "SAVE TO WARDROBE"
                    },
                    color = Color.Black,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
