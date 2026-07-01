package com.smarrtifai.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smarrtifai.db.DatabaseHelper
import com.smarrtifai.db.SavedAvatar

@Composable
fun AvatarScreen() {
    val context = LocalContext.current
    val dbHelper = remember { DatabaseHelper(context) }

    var heightSlider by remember { mutableStateOf(175f) } // cm
    var shoulderSlider by remember { mutableStateOf(42f) } // cm
    var hipSlider by remember { mutableStateOf(85f) } // cm
    var avatarColor by remember { mutableStateOf(Color(0xFF00FFCC)) }
    var hairStyle by remember { mutableStateOf("Short") } // "Short", "Long", "Medium"

    LaunchedEffect(Unit) {
        val saved = dbHelper.getAvatar()
        if (saved != null) {
            heightSlider = saved.height
            shoulderSlider = saved.shoulderWidth
            hipSlider = saved.hipWidth
            hairStyle = saved.hairStyle
            avatarColor = Color(saved.teeColor)
        }
    }

    // Animate proportions changes smoothly
    val animatedHeightScale by animateFloatAsState(
        targetValue = heightSlider / 175f,
        animationSpec = tween(400),
        label = "height"
    )
    val animatedShoulderScale by animateFloatAsState(
        targetValue = shoulderSlider / 42f,
        animationSpec = tween(400),
        label = "shoulder"
    )
    val animatedHipScale by animateFloatAsState(
        targetValue = hipSlider / 85f,
        animationSpec = tween(400),
        label = "hip"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = "AVATAR CUSTOMIZER",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // Glass container for 3D-like digital avatar preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.05f),
                            Color.White.copy(alpha = 0.01f)
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height * 0.5f

                // Reference sizes based on animations
                val headRadius = 28f
                val neckWidth = 14f
                val neckHeight = 18f
                
                val bodyHeight = 120f * animatedHeightScale
                val shoulderWidth = 90f * animatedShoulderScale
                val hipWidth = 75f * animatedHipScale

                // 1. Draw head
                val headCenter = Offset(cx, cy - bodyHeight/2f - neckHeight - headRadius)
                drawCircle(
                    color = Color(0xFFFFD1A9), // skin tone
                    radius = headRadius,
                    center = headCenter
                )

                // Hair drawing
                val hairPath = Path()
                if (hairStyle == "Short") {
                    // Short hair: an arc from left ear to right ear, going over the top of the head
                    hairPath.moveTo(headCenter.x - headRadius, headCenter.y)
                    // Go over the top of the head (with volume: headCenter.y - headRadius * 1.2f)
                    hairPath.cubicTo(
                        headCenter.x - headRadius, headCenter.y - headRadius * 1.2f,
                        headCenter.x + headRadius, headCenter.y - headRadius * 1.2f,
                        headCenter.x + headRadius, headCenter.y
                    )
                    // Hairline across the forehead (headCenter.y - headRadius * 0.5f)
                    hairPath.quadraticTo(
                        headCenter.x, headCenter.y - headRadius * 0.5f,
                        headCenter.x - headRadius, headCenter.y
                    )
                    hairPath.close()
                } else if (hairStyle == "Medium") {
                    hairPath.moveTo(headCenter.x - headRadius * 1.05f, headCenter.y + headRadius * 0.4f)
                    // Go up and over the top
                    hairPath.cubicTo(
                        headCenter.x - headRadius * 1.1f, headCenter.y - headRadius * 1.2f,
                        headCenter.x + headRadius * 1.1f, headCenter.y - headRadius * 1.2f,
                        headCenter.x + headRadius * 1.05f, headCenter.y + headRadius * 0.4f
                    )
                    // Hairline
                    hairPath.quadraticTo(
                        headCenter.x, headCenter.y - headRadius * 0.4f,
                        headCenter.x - headRadius * 1.05f, headCenter.y + headRadius * 0.4f
                    )
                    hairPath.close()
                } else { // Long
                    hairPath.moveTo(headCenter.x - headRadius * 1.1f, headCenter.y + headRadius * 1.2f) // down to neck/shoulders
                    // Go up along the left side
                    hairPath.lineTo(headCenter.x - headRadius * 1.1f, headCenter.y)
                    // Go over the top
                    hairPath.cubicTo(
                        headCenter.x - headRadius * 1.1f, headCenter.y - headRadius * 1.25f,
                        headCenter.x + headRadius * 1.1f, headCenter.y - headRadius * 1.25f,
                        headCenter.x + headRadius * 1.1f, headCenter.y
                    )
                    // Go down along the right side
                    hairPath.lineTo(headCenter.x + headRadius * 1.1f, headCenter.y + headRadius * 1.2f)
                    // Inner hairline and neck cutout
                    hairPath.lineTo(headCenter.x + headRadius * 0.9f, headCenter.y + headRadius * 0.4f)
                    // Forehead hairline
                    hairPath.quadraticTo(
                        headCenter.x, headCenter.y - headRadius * 0.4f,
                        headCenter.x - headRadius * 0.9f, headCenter.y + headRadius * 0.4f
                    )
                    // Go to left bottom shoulder hair
                    hairPath.lineTo(headCenter.x - headRadius * 1.1f, headCenter.y + headRadius * 1.2f)
                    hairPath.close()
                }
                drawPath(hairPath, Color(0xFF2A2521))

                // 2. Draw neck
                drawRect(
                    color = Color(0xFFFFD1A9),
                    topLeft = Offset(cx - neckWidth / 2f, cy - bodyHeight/2f - neckHeight),
                    size = Size(neckWidth, neckHeight)
                )

                // 3. Draw Body Torso
                val torsoPath = Path().apply {
                    moveTo(cx - shoulderWidth / 2f, cy - bodyHeight / 2f)
                    lineTo(cx + shoulderWidth / 2f, cy - bodyHeight / 2f)
                    lineTo(cx + hipWidth / 2f, cy + bodyHeight / 2f)
                    lineTo(cx - hipWidth / 2f, cy + bodyHeight / 2f)
                    close()
                }
                drawPath(
                    path = torsoPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(avatarColor, avatarColor.copy(alpha = 0.5f))
                    )
                )
                drawPath(
                    path = torsoPath,
                    color = avatarColor.copy(alpha = 0.8f),
                    style = Stroke(width = 3f)
                )

                // Legs
                val legWidth = 16f
                val legHeight = 90f * animatedHeightScale
                // Left Leg
                drawRect(
                    color = Color(0xFFFFD1A9),
                    topLeft = Offset(cx - hipWidth / 3f - legWidth / 2f, cy + bodyHeight / 2f),
                    size = Size(legWidth, legHeight)
                )
                // Right Leg
                drawRect(
                    color = Color(0xFFFFD1A9),
                    topLeft = Offset(cx + hipWidth / 3f - legWidth / 2f, cy + bodyHeight / 2f),
                    size = Size(legWidth, legHeight)
                )

                // Arms
                val armWidth = 12f
                val armHeight = 85f * animatedHeightScale
                // Left Arm
                drawRect(
                    color = Color(0xFFFFD1A9),
                    topLeft = Offset(cx - shoulderWidth / 2f - armWidth, cy - bodyHeight / 2f),
                    size = Size(armWidth, armHeight)
                )
                // Right Arm
                drawRect(
                    color = Color(0xFFFFD1A9),
                    topLeft = Offset(cx + shoulderWidth / 2f, cy - bodyHeight / 2f),
                    size = Size(armWidth, armHeight)
                )
            }
        }

        // Color Picker Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Tee Color", color = Color.White, fontSize = 14.sp)
            val colors = listOf(Color(0xFF00FFCC), Color(0xFFFF0055), Color(0xFFFFCC00), Color(0xFF9900FF))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                colors.forEach { color ->
                    val isSelected = avatarColor == color
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(color)
                            .border(
                                width = if (isSelected) 3.dp else 0.dp,
                                color = Color.White,
                                shape = RoundedCornerShape(50)
                            )
                            .clickable { avatarColor = color }
                    )
                }
            }
        }

        // Hair Styles Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Hair Style", color = Color.White, fontSize = 14.sp)
            val styles = listOf("Short", "Medium", "Long")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                styles.forEach { style ->
                    val isSelected = hairStyle == style
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) Color(0xFF00FFCC) else Color.White.copy(alpha = 0.05f)
                            )
                            .clickable { hairStyle = style }
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = style,
                            color = if (isSelected) Color.Black else Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Sliders for Body dimensions adjustments
        SliderItem(
            label = "Height",
            value = heightSlider,
            range = 150f..210f,
            unit = "cm",
            onValueChange = { heightSlider = it }
        )

        SliderItem(
            label = "Shoulder Width",
            value = shoulderSlider,
            range = 30f..60f,
            unit = "cm",
            onValueChange = { shoulderSlider = it }
        )

        SliderItem(
            label = "Waist / Hip size",
            value = hipSlider,
            range = 60f..120f,
            unit = "cm",
            onValueChange = { hipSlider = it }
        )

        // Generate digital card button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xFF00FFCC), Color(0xFF0099FF))
                    )
                )
                .clickable {
                    val avatar = SavedAvatar(
                        height = heightSlider,
                        shoulderWidth = shoulderSlider,
                        hipWidth = hipSlider,
                        hairStyle = hairStyle,
                        teeColor = avatarColor.toArgb()
                    )
                    dbHelper.saveAvatar(avatar)
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "EXPORT DIGITAL TWIN",
                color = Color.Black,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SliderItem(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.03f))
            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(text = "${value.toInt()} $unit", color = Color(0xFF00FFCC), fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFF00FFCC),
                activeTrackColor = Color(0xFF00FFCC),
                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
            )
        )
    }
}
