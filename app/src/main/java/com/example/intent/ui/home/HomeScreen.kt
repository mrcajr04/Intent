package com.example.intent.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.intent.core.database.Configuration
import java.util.Calendar

@Composable
fun HomeScreen(
    config: Configuration?,
    accessibilityEnabled: Boolean,
    overlayGranted: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF080810), Color(0xFF0C0C1C), Color(0xFF080D18))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 40.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            HomeHeader()

            if (config != null) {
                IntentionCard(intentionText = config.intentionText)
                MonitoredAppsCard(count = config.restrictedApps.size)
            }

            if (!accessibilityEnabled || !overlayGranted) {
                PermissionsWarningCard(
                    accessibilityEnabled = accessibilityEnabled,
                    overlayGranted = overlayGranted,
                )
            }
        }
    }
}

@Composable
private fun HomeHeader() {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = when (hour) {
        in 5..11  -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..20 -> "Good evening"
        else      -> "Good night"
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = greeting,
            color = Color(0xFFF0F0FF),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp,
        )
        Text(
            text = "Conscious Mode",
            color = Color(0xFF55556E),
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.8.sp,
        )
    }
}

@Composable
private fun IntentionCard(intentionText: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF12121E))
            .border(1.dp, Color(0xFF22223A), RoundedCornerShape(18.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = "YOUR INTENTION",
            color = Color(0xFF55556E),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
        )
        Text(
            text = "\"$intentionText\"",
            color = Color(0xCCFFFFFF),
            fontSize = 15.sp,
            fontStyle = FontStyle.Italic,
            lineHeight = 23.sp,
        )
    }
}

@Composable
private fun MonitoredAppsCard(count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF12121E))
            .border(1.dp, Color(0xFF22223A), RoundedCornerShape(18.dp))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Monitored apps",
            color = Color(0xFF55556E),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = "$count",
            color = Color(0xFFE0E0F4),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun PermissionsWarningCard(
    accessibilityEnabled: Boolean,
    overlayGranted: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF12121E))
            .border(1.dp, Color(0xFF3A2200), RoundedCornerShape(18.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Setup incomplete",
            color = Color(0xFFFF9800),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (!accessibilityEnabled) {
            Text(
                text = "App Interception Service is not enabled",
                color = Color(0xFF4A4A66),
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }
        if (!overlayGranted) {
            Text(
                text = "System Overlay permission not granted",
                color = Color(0xFF4A4A66),
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }
    }
}
