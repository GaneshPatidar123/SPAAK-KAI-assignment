package com.smarrtifai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smarrtifai.ui.theme.Purple40
import com.smarrtifai.ui.theme.Purple80

sealed class Screen(val title: String) {
    object TryOn : Screen("Try-On")
    object Avatar : Screen("My Avatar")
    object Scan : Screen("Scan Garment")
}

@Composable
fun MainScreen() {
    var currentScreen by remember { mutableStateOf<Screen>(Screen.TryOn) }

    Scaffold(
        bottomBar = {
            GlassBottomNavigation(
                selectedScreen = currentScreen,
                onScreenSelected = { currentScreen = it }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color(0xFF0F0E17)) // Modern sleek dark background
        ) {
            when (currentScreen) {
                is Screen.TryOn -> CameraScreen()
                is Screen.Avatar -> AvatarScreen()
                is Screen.Scan -> ScanScreen()
            }
        }
    }
}

@Composable
fun GlassBottomNavigation(
    selectedScreen: Screen,
    onScreenSelected: (Screen) -> Unit
) {
    val screens = listOf(Screen.TryOn, Screen.Avatar, Screen.Scan)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .height(72.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.White.copy(alpha = 0.03f)
                    )
                )
            ),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        screens.forEach { screen ->
            val isSelected = selectedScreen == screen
            val tintColor = if (isSelected) Color(0xFF00FFCC) else Color.White.copy(alpha = 0.5f)
            val glowBrush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF00FFCC), Color(0xFF0099FF))
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onScreenSelected(screen) }
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Futuristic Glowing Indicator or Circle
                Box(
                    modifier = Modifier
                        .size(if (isSelected) 10.dp else 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) glowBrush else Brush.linearGradient(listOf(Color.Gray, Color.DarkGray)))
                )
                
                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = screen.title,
                    color = tintColor,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}
