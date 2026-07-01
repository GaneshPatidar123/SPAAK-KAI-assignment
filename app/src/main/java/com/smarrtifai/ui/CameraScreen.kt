package com.smarrtifai.ui

import android.graphics.SurfaceTexture
import android.media.Image
import android.util.Log
import android.view.TextureView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import android.view.ViewGroup
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import com.smarrtifai.camera.CameraHelper
import com.smarrtifai.cv.BodyTrackingData
import com.smarrtifai.cv.ImageProcessor
import com.smarrtifai.db.DatabaseHelper

data class GarmentItem(
    val id: Int,
    val name: String,
    val color: Color,
    val type: String, // "T-Shirt", "Jacket", "Dress", "Hoodie"
    val imagePath: String? = null
)

@Composable
fun CameraScreen() {
    val context = LocalContext.current
    val dbHelper = remember { DatabaseHelper(context) }

    var trackingData by remember { mutableStateOf(BodyTrackingData()) }
    var cameraHelper by remember { mutableStateOf<CameraHelper?>(null) }
    
    // User manual adjustment states
    var manualOffsetX by remember { mutableStateOf(0f) }
    var manualOffsetY by remember { mutableStateOf(0f) }
    var manualScale by remember { mutableStateOf(1.0f) }

    val builtInGarments = listOf(
        GarmentItem(1, "Neon Tee", Color(0xFF00FFCC), "T-Shirt"),
        GarmentItem(2, "Cyber Jacket", Color(0xFFFF0055), "Jacket"),
        GarmentItem(3, "Retro Hoodie", Color(0xFFFFCC00), "Hoodie"),
        GarmentItem(4, "Synth Dress", Color(0xFF9900FF), "Dress")
    )

    var customGarments by remember { mutableStateOf<List<GarmentItem>>(emptyList()) }

    LaunchedEffect(Unit) {
        try {
            val list = dbHelper.getCustomGarments().map {
                GarmentItem(
                    id = it.id + 100, // Offset to avoid collision with built-in IDs
                    name = it.name,
                    color = Color(android.graphics.Color.parseColor(it.colorHex)),
                    type = it.type,
                    imagePath = it.imagePath
                )
            }
            customGarments = list
        } catch (e: Exception) {
            Log.e("CameraScreen", "Failed to load custom garments", e)
        }
    }

    val allGarments = builtInGarments + customGarments
    var selectedGarment by remember { mutableStateOf(builtInGarments[0]) }

    // Ensure selectedGarment updates if we switch tabs and allGarments changes
    LaunchedEffect(allGarments) {
        if (allGarments.isNotEmpty() && allGarments.none { it.id == selectedGarment.id }) {
            selectedGarment = allGarments[0]
        }
    }

    val customBitmap = remember(selectedGarment) {
        selectedGarment.imagePath?.let { path ->
            try {
                android.graphics.BitmapFactory.decodeFile(path)
            } catch (e: Exception) {
                null
            }
        }
    }

    // Pulsing/Scanning animations
    val infiniteTransition = rememberInfiniteTransition(label = "scanner")
    val laserY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Camera Preview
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
                            cameraHelper = CameraHelper(ctx, this@apply) { image ->
                                trackingData = ImageProcessor.processFrame(image)
                            }.apply {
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

        // Overlay Canvas for Joint Tracking & Garments
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        manualOffsetX += pan.x
                        manualOffsetY += pan.y
                        manualScale = min(3.0f, max(0.4f, manualScale * zoom))
                    }
                }
        ) {
            val w = size.width
            val h = size.height

            // 1. Draw Skeleton Tracking lines if tracked
            if (trackingData.isTracked) {
                val head = Offset(trackingData.headX * w, trackingData.headY * h)
                val lShoulder = Offset(trackingData.leftShoulderX * w, trackingData.leftShoulderY * h)
                val rShoulder = Offset(trackingData.rightShoulderX * w, trackingData.rightShoulderY * h)
                val lHip = Offset(trackingData.leftHipX * w, trackingData.leftHipY * h)
                val rHip = Offset(trackingData.rightHipX * w, trackingData.rightHipY * h)

                // Neon lines
                val neonGlow = Color(0xFF00FFCC)
                val strokeWidth = 5f

                drawLine(neonGlow, lShoulder, rShoulder, strokeWidth = strokeWidth)
                drawLine(neonGlow, lShoulder, lHip, strokeWidth = strokeWidth)
                drawLine(neonGlow, rShoulder, rHip, strokeWidth = strokeWidth)
                drawLine(neonGlow, lHip, rHip, strokeWidth = strokeWidth)

                // Joint Nodes
                drawCircle(neonGlow, radius = 12f, center = head)
                drawCircle(neonGlow, radius = 10f, center = lShoulder)
                drawCircle(neonGlow, radius = 10f, center = rShoulder)
                drawCircle(neonGlow, radius = 10f, center = lHip)
                drawCircle(neonGlow, radius = 10f, center = rHip)

                // 2. Render Virtual Garment Overlay
                val shoulderWidth = abs(rShoulder.x - lShoulder.x)
                val garmentWidth = shoulderWidth * 1.6f * manualScale
                val garmentHeight = garmentWidth * when (selectedGarment.type) {
                    "Dress" -> 1.8f
                    "Jacket" -> 1.2f
                    "Hoodie" -> 1.3f
                    else -> 1.1f
                }

                val garmentCenterX = (lShoulder.x + rShoulder.x) / 2f + manualOffsetX
                val garmentTopY = lShoulder.y - (garmentHeight * 0.15f) + manualOffsetY
                val garmentCenter = Offset(garmentCenterX, garmentTopY + garmentHeight / 2f)

                // Calculate tilt angle of the shoulders to rotate the garment with the body posture
                val angleRad = kotlin.math.atan2(rShoulder.y - lShoulder.y, rShoulder.x - lShoulder.x)
                val angleDeg = Math.toDegrees(angleRad.toDouble()).toFloat()

                rotate(
                    degrees = angleDeg,
                    pivot = garmentCenter
                ) {
                    if (customBitmap != null) {
                        drawImage(
                            image = customBitmap.asImageBitmap(),
                            dstOffset = IntOffset((garmentCenterX - garmentWidth / 2f).toInt(), garmentTopY.toInt()),
                            dstSize = IntSize(garmentWidth.toInt(), garmentHeight.toInt())
                        )
                    } else {
                        drawGarmentVector(
                            type = selectedGarment.type,
                            color = selectedGarment.color,
                            topLeft = Offset(garmentCenterX - garmentWidth / 2f, garmentTopY),
                            width = garmentWidth,
                            height = garmentHeight
                        )
                    }
                }
            }

            // 3. Draw Laser Scanline
            val scanY = laserY * h
            drawLine(
                color = Color(0xFF00FFCC),
                start = Offset(0f, scanY),
                end = Offset(w, scanY),
                strokeWidth = 6f
            )
        }

        // Top Status Panel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .align(Alignment.TopCenter)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.6f))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "AVATARX LIVE TRACKER",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (trackingData.isTracked) "Body Tracked successfully" else "Scanning for full body...",
                        color = if (trackingData.isTracked) Color(0xFF00FFCC) else Color(0xFFFF5555),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Shoulder: ${"%.1f".format(trackingData.estimatedShoulderWidth)} cm",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Height: ${"%.1f".format(trackingData.estimatedHeight)} cm",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                    Text(
                        text = "Hip: ${"%.1f".format(trackingData.estimatedHipWidth)} cm",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                    Text(
                        text = "S/H Ratio: ${"%.2f".format(trackingData.shoulderToHipRatio)}",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Sidebar Control Panel (Camera toggle & Scale adjustments)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(24.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.6f))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val toastContext = LocalContext.current
            ControlBtn(text = "Flip") {
                cameraHelper?.switchCamera()
            }
            ControlBtn(text = "Snap") {
                if (trackingData.isTracked) {
                    val avatar = com.smarrtifai.db.SavedAvatar(
                        height = trackingData.estimatedHeight,
                        shoulderWidth = trackingData.estimatedShoulderWidth,
                        hipWidth = trackingData.estimatedHeight * 0.48f,
                        hairStyle = "Medium",
                        teeColor = Color(0xFF00FFCC).toArgb()
                    )
                    dbHelper.saveAvatar(avatar)
                    android.widget.Toast.makeText(
                        toastContext,
                        "Captured! Profile created with Height: ${trackingData.estimatedHeight.toInt()}cm, Shoulder: ${trackingData.estimatedShoulderWidth.toInt()}cm. Check 'My Avatar' tab!",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                } else {
                    android.widget.Toast.makeText(
                        toastContext,
                        "Align your body to track and snap!",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            }
            ControlBtn(text = "+") {
                manualScale += 0.05f
            }
            ControlBtn(text = "-") {
                manualScale = max(0.5f, manualScale - 0.05f)
            }
            ControlBtn(text = "Reset") {
                manualOffsetX = 0f
                manualOffsetY = 0f
                manualScale = 1.0f
            }
        }

        // Bottom Garment Selector Carousel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
                .align(Alignment.BottomCenter)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(allGarments) { garment ->
                    val isSelected = selectedGarment.id == garment.id
                    Box(
                        modifier = Modifier
                            .width(110.dp)
                            .height(130.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isSelected) Color.White.copy(alpha = 0.15f)
                                else Color.Black.copy(alpha = 0.6f)
                            )
                            .border(
                                width = 2.dp,
                                brush = if (isSelected) Brush.horizontalGradient(
                                    listOf(Color(0xFF00FFCC), Color(0xFF0099FF))
                                ) else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)),
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable { selectedGarment = garment }
                            .padding(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Mini garment thumbnail drawing
                            Canvas(modifier = Modifier.size(50.dp)) {
                                val itemBitmap = garment.imagePath?.let { path ->
                                    try {
                                        android.graphics.BitmapFactory.decodeFile(path)?.asImageBitmap()
                                    } catch (e: Exception) {
                                        null
                                    }
                                }
                                if (itemBitmap != null) {
                                    drawImage(
                                        image = itemBitmap,
                                        dstOffset = IntOffset(0, 0),
                                        dstSize = IntSize(size.width.toInt(), size.height.toInt())
                                    )
                                } else {
                                    drawGarmentVector(
                                        type = garment.type,
                                        color = garment.color,
                                        topLeft = Offset(0f, 0f),
                                        width = size.width,
                                        height = size.height
                                    )
                                }
                            }
                            Text(
                                text = garment.name,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ControlBtn(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.1f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Custom vector garment drawings using Jetpack Compose paths.
 */
fun DrawScope.drawGarmentVector(
    type: String,
    color: Color,
    topLeft: Offset,
    width: Float,
    height: Float
) {
    val path = Path()
    when (type) {
        "T-Shirt" -> {
            // Sleeve points
            path.moveTo(topLeft.x + width * 0.3f, topLeft.y)
            path.lineTo(topLeft.x + width * 0.7f, topLeft.y)
            
            // Neck cutout
            path.quadraticTo(topLeft.x + width * 0.5f, topLeft.y + height * 0.1f, topLeft.x + width * 0.7f, topLeft.y)
            
            // Right sleeve
            path.lineTo(topLeft.x + width, topLeft.y + height * 0.2f)
            path.lineTo(topLeft.x + width * 0.85f, topLeft.y + height * 0.35f)
            path.lineTo(topLeft.x + width * 0.75f, topLeft.y + height * 0.3f)
            
            // Right body
            path.lineTo(topLeft.x + width * 0.75f, topLeft.y + height)
            // Bottom edge
            path.lineTo(topLeft.x + width * 0.25f, topLeft.y + height)
            // Left body
            path.lineTo(topLeft.x + width * 0.25f, topLeft.y + height * 0.3f)
            
            // Left sleeve
            path.lineTo(topLeft.x + width * 0.15f, topLeft.y + height * 0.35f)
            path.lineTo(topLeft.x, topLeft.y + height * 0.2f)
            path.close()
        }
        "Jacket" -> {
            // Collar & outer boundary
            path.moveTo(topLeft.x + width * 0.25f, topLeft.y)
            path.lineTo(topLeft.x + width * 0.75f, topLeft.y)
            path.lineTo(topLeft.x + width, topLeft.y + height * 0.25f)
            path.lineTo(topLeft.x + width * 0.8f, topLeft.y + height * 0.35f)
            path.lineTo(topLeft.x + width * 0.8f, topLeft.y + height)
            path.lineTo(topLeft.x + width * 0.2f, topLeft.y + height)
            path.lineTo(topLeft.x + width * 0.2f, topLeft.y + height * 0.35f)
            path.lineTo(topLeft.x, topLeft.y + height * 0.25f)
            path.close()
        }
        "Hoodie" -> {
            // Hood outline
            path.moveTo(topLeft.x + width * 0.35f, topLeft.y + height * 0.15f)
            path.quadraticTo(topLeft.x + width * 0.5f, topLeft.y - height * 0.05f, topLeft.x + width * 0.65f, topLeft.y + height * 0.15f)
            
            // Shoulders & sleeves
            path.lineTo(topLeft.x + width, topLeft.y + height * 0.3f)
            path.lineTo(topLeft.x + width * 0.8f, topLeft.y + height * 0.4f)
            
            // Pocket & bottom body
            path.lineTo(topLeft.x + width * 0.8f, topLeft.y + height)
            path.lineTo(topLeft.x + width * 0.2f, topLeft.y + height)
            path.lineTo(topLeft.x + width * 0.2f, topLeft.y + height * 0.4f)
            path.lineTo(topLeft.x, topLeft.y + height * 0.3f)
            path.close()
        }
        "Dress" -> {
            // Straps & neckline
            path.moveTo(topLeft.x + width * 0.35f, topLeft.y)
            path.lineTo(topLeft.x + width * 0.4f, topLeft.y + height * 0.1f)
            path.quadraticTo(topLeft.x + width * 0.5f, topLeft.y + height * 0.15f, topLeft.x + width * 0.6f, topLeft.y + height * 0.1f)
            path.lineTo(topLeft.x + width * 0.65f, topLeft.y)
            
            // Waist curve
            path.lineTo(topLeft.x + width * 0.7f, topLeft.y + height * 0.4f)
            // Flared skirt bottom
            path.lineTo(topLeft.x + width * 0.9f, topLeft.y + height)
            path.lineTo(topLeft.x + width * 0.1f, topLeft.y + height)
            path.lineTo(topLeft.x + width * 0.3f, topLeft.y + height * 0.4f)
            path.close()
        }
    }
    
    // Draw filled garment
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(color, color.copy(alpha = 0.6f))
        )
    )
    
    // Draw glowing border stroke
    drawPath(
        path = path,
        color = color.copy(alpha = 0.9f),
        style = Stroke(width = 3f)
    )
}
