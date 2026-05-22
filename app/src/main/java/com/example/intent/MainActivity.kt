package com.example.intent

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.intent.core.engine.AppState
import com.example.intent.theme.IntentTheme
import com.example.intent.ui.IntentViewModel
import com.example.intent.ui.home.HomeScreen
import com.example.intent.ui.window.ProtectedWindowScreen

class MainActivity : ComponentActivity() {

    private val intentViewModel: IntentViewModel by viewModels()

    private var accessibilityEnabled by mutableStateOf(false)
    private var overlayGranted by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshPermissionState()
        setContent {
            IntentTheme {
                val appState by intentViewModel.appState.collectAsStateWithLifecycle()
                val config by intentViewModel.config.collectAsStateWithLifecycle()

                when {
                    appState == AppState.SETUP -> {
                        IntentDashboard(
                            accessibilityEnabled = accessibilityEnabled,
                            overlayGranted = overlayGranted,
                        )
                    }
                    appState == AppState.PROTECTED_WINDOW -> {
                        ProtectedWindowScreen(config = config)
                    }
                    else -> {
                        HomeScreen(
                            config = config,
                            accessibilityEnabled = accessibilityEnabled,
                            overlayGranted = overlayGranted,
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionState()
        intentViewModel.onAppForegrounded()
    }

    private fun refreshPermissionState() {
        accessibilityEnabled = isAccessibilityServiceEnabled(this)
        overlayGranted = canDrawOverlays(this)
    }
}

private fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val expectedComponent =
        "${context.packageName}/com.intent.app.platform.AppInterceptionService"
    val enabled =
        Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
    return enabled.split(':').any { it.equals(expectedComponent, ignoreCase = true) }
}

private fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

// ─── Setup / Permissions dashboard ───────────────────────────────────────────
// Shown only while AppState is SETUP (config not yet seeded) or on first launch
// before the background init completes.

@Composable
private fun IntentDashboard(
    accessibilityEnabled: Boolean,
    overlayGranted: Boolean,
) {
    val context = LocalContext.current

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors =
                            listOf(
                                Color(0xFF080810),
                                Color(0xFF0C0C1C),
                                Color(0xFF080D18),
                            ),
                    )
                ),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 40.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            DashboardHeader()

            HairlineDivider()

            PermissionCard(
                title = "App Interception Service",
                description =
                    "Monitors foreground app launches via the Accessibility API to trigger mindful friction overlays before granting access.",
                isActive = accessibilityEnabled,
                activeLabel = "Active",
                inactiveLabel = "Disabled",
                actionLabel = "Open Accessibility Settings",
                onAction = {
                    context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                },
            )

            PermissionCard(
                title = "System Overlay Permission",
                description =
                    "Allows Intent to draw intervention screens above other apps. Required for the friction overlay to appear over restricted content.",
                isActive = overlayGranted,
                activeLabel = "Granted",
                inactiveLabel = "Not Granted",
                actionLabel = "Manage Overlay Permission",
                onAction = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}"),
                        )
                    )
                },
            )
        }
    }
}

// ─── Composable components ────────────────────────────────────────────────────

@Composable
private fun DashboardHeader() {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = "Intent Dashboard",
            color = Color(0xFFF0F0FF),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.8).sp,
        )
        Text(
            text = "System Configuration",
            color = Color(0xFF55556E),
            fontSize = 14.sp,
            fontWeight = FontWeight.Normal,
            letterSpacing = 0.8.sp,
        )
    }
}

@Composable
private fun HairlineDivider() {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0xFF18182A)),
    )
}

@Composable
private fun PermissionCard(
    title: String,
    description: String,
    isActive: Boolean,
    activeLabel: String,
    inactiveLabel: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val accentColor = if (isActive) Color(0xFF00E676) else Color(0xFFFF5252)
    val borderColor =
        if (isActive) Color(0xFF00E676).copy(alpha = 0.20f) else Color(0xFF22223A)

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF13132210), Color(0xFF10102010)),
                    )
                )
                .background(Color(0xFF12121E))
                .border(
                    width = 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(18.dp),
                ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = title,
                    color = Color(0xFFE0E0F4),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 20.sp,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                StatusBadge(
                    label = if (isActive) activeLabel else inactiveLabel,
                    accentColor = accentColor,
                )
            }

            Text(
                text = description,
                color = Color(0xFF4A4A66),
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )

            HairlineDivider()

            TextButton(
                onClick = onAction,
                modifier = Modifier.align(Alignment.End),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = actionLabel,
                    color = Color(0xFF7878B8),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.2.sp,
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(label: String, accentColor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier =
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(accentColor.copy(alpha = 0.10f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor),
        )
        Text(
            text = label,
            color = accentColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
        )
    }
}
