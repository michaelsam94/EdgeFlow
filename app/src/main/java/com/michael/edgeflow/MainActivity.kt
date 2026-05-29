package com.michael.edgeflow

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.michael.edgeflow.data.EdgeFlowRepository
import com.michael.edgeflow.model.EdgeZone
import com.michael.edgeflow.model.GestureAction
import com.michael.edgeflow.model.GestureEventLog
import com.michael.edgeflow.model.ScreenEdge
import com.michael.edgeflow.ui.theme.MyApplicationTheme
import com.michael.edgeflow.service.EdgeOverlayService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.pow

class MainActivity : ComponentActivity() {

    private lateinit var repository: EdgeFlowRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        repository = EdgeFlowApplication.getRepository()
        lifecycleScope.launch(Dispatchers.IO) {
            repository.ensureDefaultEdgeConfiguration()
        }

        setContent {
            var hapticEnabled by remember { mutableStateOf(repository.isHapticEnabled()) }
            var visualFeedbackEnabled by remember { mutableStateOf(repository.isVisualFeedbackEnabled()) }
            var currentThemeHex by remember { mutableStateOf(repository.getHandleColorHex()) }

            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppMainLayout(
                        repository = repository,
                        themeColorHex = currentThemeHex,
                        hapticEnabled = hapticEnabled,
                        visualFeedbackEnabled = visualFeedbackEnabled,
                        onThemeColorChange = { hex ->
                            repository.setHandleColorHex(hex)
                            currentThemeHex = hex
                        },
                        onHapticToggle = { enabled ->
                            repository.setHapticEnabled(enabled)
                            hapticEnabled = enabled
                        },
                        onVisualFeedbackToggle = { enabled ->
                            repository.setVisualFeedbackEnabled(enabled)
                            visualFeedbackEnabled = enabled
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AppMainLayout(
    repository: EdgeFlowRepository,
    themeColorHex: String,
    hapticEnabled: Boolean,
    visualFeedbackEnabled: Boolean,
    onThemeColorChange: (String) -> Unit,
    onHapticToggle: (Boolean) -> Unit,
    onVisualFeedbackToggle: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var isOverlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var isAccessibilityEnabled by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }
    var sandboxBypassActive by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            isOverlayGranted = Settings.canDrawOverlays(context)
            isAccessibilityEnabled = isAccessibilityServiceEnabled(context)
            kotlinx.coroutines.delay(1200)
        }
    }

    var handleThickness by remember { mutableStateOf(repository.getHandleWidth().toFloat()) }
    var handleAlpha by remember { mutableStateOf(repository.getHandleAlpha()) }
    var selectedSubTab by remember { mutableStateOf("dashboard") }

    val zonesList by repository.observeZones.collectAsStateWithLifecycle(initialValue = emptyList())
    val recentLogs by repository.observeRecentLogs(50).collectAsStateWithLifecycle(initialValue = emptyList())
    var editingZone by remember { mutableStateOf<EdgeZone?>(null) }

    val primaryAccentColor = remember(themeColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(themeColorHex)) }.getOrElse { Color(0xFF1B6EF3) }
    }

    Scaffold(
        bottomBar = {
            if ((isOverlayGranted && isAccessibilityEnabled) || sandboxBypassActive) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.height(80.dp)
                ) {
                    NavigationBarItem(
                        selected = selectedSubTab == "dashboard",
                        onClick = { selectedSubTab = "dashboard" },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                        label = { Text("Home", fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = primaryAccentColor)
                    )
                    NavigationBarItem(
                        selected = selectedSubTab == "zones",
                        onClick = { selectedSubTab = "zones" },
                        icon = { Icon(Icons.Default.Build, contentDescription = "Zones") },
                        label = { Text("Custom Zones", fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = primaryAccentColor)
                    )
                    NavigationBarItem(
                        selected = selectedSubTab == "settings",
                        onClick = { selectedSubTab = "settings" },
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                        label = { Text("Preferences", fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = primaryAccentColor)
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                (!isOverlayGranted || !isAccessibilityEnabled) && !sandboxBypassActive -> {
                    PermissionDoctorView(
                        isOverlayGranted = isOverlayGranted,
                        isAccessibilityEnabled = isAccessibilityEnabled,
                        primaryColor = primaryAccentColor,
                        onOpenOverlaySettings = {
                            runCatching {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            }.onFailure {
                                val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                                context.startActivity(intent)
                            }
                        },
                        onOpenAccessibilitySettings = {
                            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            context.startActivity(intent)
                        },
                        onBypass = {
                            sandboxBypassActive = true
                            Toast.makeText(context, "Sandbox mode: visual-only local simulator activated", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
                else -> {
                    RowOrColumnAdaptiveContainer {
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Interactive Device Visualizer",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryAccentColor
                                )
                                Text(
                                    text = "Hover to scan. Tap side tracks to configure boundaries.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    InteractivePhoneIllustration(
                                        zones = zonesList,
                                        primaryColor = primaryAccentColor,
                                        handleAlpha = handleAlpha,
                                        onZoneClicked = { zone ->
                                            editingZone = zone
                                            selectedSubTab = "zones"
                                        }
                                    )
                                }

                                if (sandboxBypassActive) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Default.Warning,
                                                contentDescription = "Warning",
                                                tint = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    "Simulator Mode Active",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                                Text(
                                                    "Real system gestures won't fire until permissions are active in device Settings.",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Card(
                            modifier = Modifier
                                .weight(1.2f)
                                .fillMaxHeight()
                                .padding(end = 16.dp, top = 16.dp, bottom = 16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                            shape = RoundedCornerShape(24.dp)
                        ) {
                            AnimatedContent(
                                targetState = selectedSubTab,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220))
                                },
                                label = "SubTabTransition"
                            ) { tab ->
                                when (tab) {
                                    "dashboard" -> DashboardPanelView(
                                        recentLogs = recentLogs,
                                        primaryColor = primaryAccentColor,
                                        onClearLogs = {
                                            coroutineScope.launch(Dispatchers.IO) {
                                                repository.clearAllLogs()
                                            }
                                        }
                                    )
                                    "zones" -> ZonesListPanelView(
                                        zones = zonesList,
                                        editingZone = editingZone,
                                        primaryColor = primaryAccentColor,
                                        onEditStart = { editingZone = it },
                                        onEditCancel = { editingZone = null },
                                        onSaveZone = { updated ->
                                            coroutineScope.launch(Dispatchers.IO) {
                                                val replaced = zonesList.map { if (it.id == updated.id) updated else it }
                                                repository.saveZones(replaced)
                                                withContext(Dispatchers.Main) {
                                                    editingZone = null
                                                    Toast.makeText(context, "Zone updated successfully", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        }
                                    )
                                    "settings" -> SettingsPanelView(
                                        themeColorHex = themeColorHex,
                                        hapticEnabled = hapticEnabled,
                                        visualFeedbackEnabled = visualFeedbackEnabled,
                                        handleThickness = handleThickness,
                                        handleAlpha = handleAlpha,
                                        primaryColor = primaryAccentColor,
                                        onThemeColorChange = onThemeColorChange,
                                        onHapticToggle = onHapticToggle,
                                        onVisualFeedbackToggle = onVisualFeedbackToggle,
                                        onThicknessChange = {
                                            handleThickness = it
                                            repository.setHandleWidth(it.toInt())
                                        },
                                        onAlphaChange = {
                                            handleAlpha = it
                                            repository.setHandleAlpha(it)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RowOrColumnAdaptiveContainer(content: @Composable RowScope.() -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth > 680.dp
        if (isWide) {
            Row(modifier = Modifier.fillMaxSize(), content = content)
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
fun PermissionDoctorView(
    isOverlayGranted: Boolean,
    isAccessibilityEnabled: Boolean,
    primaryColor: Color,
    onOpenOverlaySettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onBypass: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(primaryColor.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.Build,
                contentDescription = "EdgeFlow Mascot",
                tint = primaryColor,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            "Welcome to EdgeFlow",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            "We require two core Android permissions to draw side-swipe tracks and fire fluid system action shortcuts.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isOverlayGranted) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            if (isOverlayGranted) Color(0xFF4CAF50).copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isOverlayGranted) Icons.Default.Check else Icons.Default.Info,
                        contentDescription = "Status",
                        tint = if (isOverlayGranted) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "1. Screen Overlay Permission",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "Allows EdgeFlow's invisible sidebar handle regions to receive swipe gestures.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!isOverlayGranted) {
                    Button(
                        onClick = onOpenOverlaySettings,
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Grant", fontSize = 12.sp)
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isAccessibilityEnabled) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            if (isAccessibilityEnabled) Color(0xFF4CAF50).copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isAccessibilityEnabled) Icons.Default.Check else Icons.Default.Info,
                        contentDescription = "Status",
                        tint = if (isAccessibilityEnabled) Color(0xFF2E7D32) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "2. Accessibility Service",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "Enables system actions (Back, Home, Notifications) when gestures are detected.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!isAccessibilityEnabled) {
                    Button(
                        onClick = onOpenAccessibilitySettings,
                        colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Enable", fontSize = 12.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        TextButton(onClick = onBypass) {
            Text(
                "Or Explore local Simulator Workspace first",
                fontWeight = FontWeight.Bold,
                color = primaryColor
            )
        }
    }
}

@Composable
fun InteractivePhoneIllustration(
    zones: List<EdgeZone>,
    primaryColor: Color,
    handleAlpha: Float,
    onZoneClicked: (EdgeZone) -> Unit
) {
    Canvas(
        modifier = Modifier
            .fillMaxHeight()
            .width(220.dp)
            .clip(RoundedCornerShape(32.dp))
            .clickable {
                // Background showcase
            }
    ) {
        val w = size.width
        val h = size.height

        // 1. Draw Outer Physical Phone Shell
        drawRoundRect(
            color = Color(0xFF1E293B),
            topLeft = Offset(10f, 10f),
            size = Size(w - 20f, h - 20f),
            cornerRadius = CornerRadius(80f, 80f),
            style = Fill
        )
        drawRoundRect(
            color = Color(0xFF64748B),
            topLeft = Offset(10f, 10f),
            size = Size(w - 20f, h - 20f),
            cornerRadius = CornerRadius(80f, 80f),
            style = Stroke(6f)
        )

        // 2. Mock Camera notch
        drawCircle(
            color = Color(0xFF0F172A),
            radius = 12f,
            center = Offset(w / 2f, 40f)
        )

        // 3. Mock Home bar indicator
        drawRoundRect(
            color = Color(0xFF475569),
            topLeft = Offset(w / 2f - 40f, h - 25f),
            size = Size(80f, 8f),
            cornerRadius = CornerRadius(4f, 4f)
        )

        // 4. Draw LEFT Zone regions
        val leftZones = zones.filter { it.edge == ScreenEdge.LEFT }
        leftZones.forEach { zone ->
            val startY = 15f + zone.startFraction * (h - 30f)
            val endY = 15f + zone.endFraction * (h - 30f)
            val handleHeight = endY - startY

            drawRoundRect(
                color = primaryColor.copy(alpha = handleAlpha * 1.5f),
                topLeft = Offset(11f, startY),
                size = Size(29f, handleHeight),
                cornerRadius = CornerRadius(12f, 12f),
                style = Fill
            )
            drawRoundRect(
                color = primaryColor,
                topLeft = Offset(11f, startY),
                size = Size(29f, handleHeight),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(2f)
            )
        }

        // 5. Draw RIGHT Zone regions
        val rightZones = zones.filter { it.edge == ScreenEdge.RIGHT }
        rightZones.forEach { zone ->
            val startY = 15f + zone.startFraction * (h - 30f)
            val endY = 15f + zone.endFraction * (h - 30f)
            val handleHeight = endY - startY

            drawRoundRect(
                color = primaryColor.copy(alpha = handleAlpha * 1.5f),
                topLeft = Offset(w - 40f, startY),
                size = Size(29f, handleHeight),
                cornerRadius = CornerRadius(12f, 12f),
                style = Fill
            )
            drawRoundRect(
                color = primaryColor,
                topLeft = Offset(w - 40f, startY),
                size = Size(29f, handleHeight),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(2f)
            )
        }

        // 6. Visual screen accent dividers mapping zone lines
        leftZones.forEach { zone ->
            val markY = 15f + zone.startFraction * (h - 30f)
            drawLine(
                color = Color.White.copy(alpha = 0.2f),
                start = Offset(40f, markY),
                end = Offset(w - 40f, markY),
                strokeWidth = 2f
            )
        }
        rightZones.forEach { zone ->
            val markY = 15f + zone.startFraction * (h - 30f)
            drawLine(
                color = Color.White.copy(alpha = 0.2f),
                start = Offset(40f, markY),
                end = Offset(w - 40f, markY),
                strokeWidth = 2f
            )
        }
    }
}

@Composable
fun DashboardPanelView(
    recentLogs: List<GestureEventLog>,
    primaryColor: Color,
    onClearLogs: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Live Activity Audit",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (recentLogs.isNotEmpty()) {
                IconButton(onClick = onClearLogs) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Clear audit history logs",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (recentLogs.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = "Empty",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "No gestures triggered yet",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Trigger a side edge gesture to view audit trails here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(recentLogs) { log ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        if (log.edge == ScreenEdge.LEFT) Color(0xFF9C27B0).copy(alpha = 0.15f)
                                        else Color(0xFF009688).copy(alpha = 0.15f),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (log.edge == ScreenEdge.LEFT) "L" else "R",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (log.edge == ScreenEdge.LEFT) Color(0xFF7B1FA2) else Color(0xFF00796B)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = log.resolvedActionLabel,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Edge: ${log.edge} Swipe (Height: ${(log.yFraction * 100).toInt()}%)",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val timeStr = remember(log.timestamp) {
                                val minutes = (log.timestamp / 1000 / 60) % 60
                                val seconds = (log.timestamp / 1000) % 60
                                String.format("%02d:%02d", minutes, seconds)
                            }
                            Text(
                                text = timeStr,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ZonesListPanelView(
    zones: List<EdgeZone>,
    editingZone: EdgeZone?,
    primaryColor: Color,
    onEditStart: (EdgeZone) -> Unit,
    onEditCancel: () -> Unit,
    onSaveZone: (EdgeZone) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (editingZone == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Text(
                    "Configured Edge Zones",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "Assign actions and vertical boundaries to change sidebar responses.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(zones) { zone ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEditStart(zone) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(primaryColor.copy(alpha = 0.1f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Build,
                                        contentDescription = "Zone",
                                        tint = primaryColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(14.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = zone.name,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "Trigger Action: ${zone.action.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = primaryColor,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Height span: ${(zone.startFraction * 100).toInt()}% to ${(zone.endFraction * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Edit",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            ZoneEditorForm(
                zone = editingZone,
                primaryColor = primaryColor,
                onCancel = onEditCancel,
                onSave = onSaveZone
            )
        }
    }
}

@Composable
fun ZoneEditorForm(
    zone: EdgeZone,
    primaryColor: Color,
    onCancel: () -> Unit,
    onSave: (EdgeZone) -> Unit
) {
    var zoneName by remember { mutableStateOf(zone.name) }
    var startFrac by remember { mutableStateOf(zone.startFraction) }
    var endFrac by remember { mutableStateOf(zone.endFraction) }
    var selectedActionDbString by remember { mutableStateOf(zone.action.toDbString()) }

    val systemActionsList = listOf(
        Pair("BACK", "System Back Action"),
        Pair("HOME", "System Home Action"),
        Pair("RECENTS", "Recent App List"),
        Pair("NOTIFICATIONS", "Notification Drawer Pull"),
        Pair("QUICK_SETTINGS", "Quick Settings Control Toggle"),
        Pair("VOLUME_UP", "Raise volume (+)"),
        Pair("VOLUME_DOWN", "Lower volume (-)"),
        Pair("SPLIT_SCREEN", "Toggle Split-Screen Layout"),
        Pair("PIE_MENU:Launcher", "Floating Circular Ring Launcher")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Configure Edge Track",
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            TextButton(onClick = onCancel) {
                Text("Cancel", color = MaterialTheme.colorScheme.error)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = zoneName,
            onValueChange = { zoneName = it },
            label = { Text("Friendly Track Name") },
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = primaryColor),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            "Vertical Handle Bounds (${(startFrac * 100).toInt()}% to ${(endFrac * 100).toInt()}%)",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "Determine where along the vertical screen border this gesture track responds.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        Column(modifier = Modifier.fillMaxWidth()) {
            Text("Start Point (0% = top)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Slider(
                value = startFrac,
                onValueChange = { startFrac = it.coerceAtMost(endFrac - 0.05f) },
                valueRange = 0.0f..1.0f,
                colors = SliderDefaults.colors(thumbColor = primaryColor, activeTrackColor = primaryColor)
            )

            Text("End Point (100% = bottom)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Slider(
                value = endFrac,
                onValueChange = { endFrac = it.coerceAtLeast(startFrac + 0.05f) },
                valueRange = 0.0f..1.0f,
                colors = SliderDefaults.colors(thumbColor = primaryColor, activeTrackColor = primaryColor)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            "Select Gesture Shortcut Action",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        systemActionsList.forEach { pair ->
            val isSelected = pair.first == selectedActionDbString
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { selectedActionDbString = pair.first },
                color = if (isSelected) primaryColor.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (isSelected) primaryColor else MaterialTheme.colorScheme.outlineVariant
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = { selectedActionDbString = pair.first },
                        colors = RadioButtonDefaults.colors(selectedColor = primaryColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            pair.second,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "Trigger: ${pair.first}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                val updatedZone = zone.copy(
                    name = zoneName,
                    startFraction = startFrac,
                    endFraction = endFrac,
                    action = GestureAction.fromDbString(selectedActionDbString)
                )
                onSave(updatedZone)
            },
            colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Boundary Boundaries", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SettingsPanelView(
    themeColorHex: String,
    hapticEnabled: Boolean,
    visualFeedbackEnabled: Boolean,
    handleThickness: Float,
    handleAlpha: Float,
    primaryColor: Color,
    onThemeColorChange: (String) -> Unit,
    onHapticToggle: (Boolean) -> Unit,
    onVisualFeedbackToggle: (Boolean) -> Unit,
    onThicknessChange: (Float) -> Unit,
    onAlphaChange: (Float) -> Unit
) {
    val themePillsList = listOf(
        Pair("#1B6EF3", "Space Blue"),
        Pair("#9C27B0", "Neon Grape"),
        Pair("#E91E63", "Cyber Grapefruit"),
        Pair("#4CAF50", "Tech Mint"),
        Pair("#FF9800", "Amber Flare"),
        Pair("#607D8B", "Industrial Slate")
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            "System Styling & Haptics",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            "Fine-tune overlay visibility, dimensions, and theme accents.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Text(
            "Overlay Theme Accent",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "Re-colors sidebar handle cues and interactive visuals.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            themePillsList.forEach { pill ->
                val isSelected = pill.first.equals(themeColorHex, ignoreCase = true)
                val pillColor = runCatching { Color(android.graphics.Color.parseColor(pill.first)) }.getOrElse { Color.Blue }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(pillColor)
                        .border(
                            width = if (isSelected) 3.dp else 0.dp,
                            color = if (isSelected) Color.White else Color.Transparent,
                            shape = CircleShape
                        )
                        .clickable { onThemeColorChange(pill.first) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = "Active color",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Physical Haptics Pulse",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    "Vibrates briefly upon triggering any edge shortcut boundaries.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = hapticEnabled,
                onCheckedChange = onHapticToggle,
                colors = SwitchDefaults.colors(checkedThumbColor = primaryColor, checkedTrackColor = primaryColor.copy(alpha = 0.5f))
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Overlay cues on screen edges",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    "Renders a transparent color indicator over side zones for easier guidance.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = visualFeedbackEnabled,
                onCheckedChange = onVisualFeedbackToggle,
                colors = SwitchDefaults.colors(checkedThumbColor = primaryColor, checkedTrackColor = primaryColor.copy(alpha = 0.5f))
            )
        }

        if (visualFeedbackEnabled) {
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                "Sidebar Handle Thickness (${handleThickness.toInt()}px)",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium
            )
            Slider(
                value = handleThickness,
                onValueChange = onThicknessChange,
                valueRange = 12f..64f,
                colors = SliderDefaults.colors(thumbColor = primaryColor, activeTrackColor = primaryColor)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                "Sidebar Overlay Transparency (${(handleAlpha * 100).toInt()}%)",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodyMedium
            )
            Slider(
                value = handleAlpha,
                onValueChange = onAlphaChange,
                valueRange = 0.05f..0.8f,
                colors = SliderDefaults.colors(thumbColor = primaryColor, activeTrackColor = primaryColor)
            )
        }
    }
}

fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val service = "${context.packageName}/${EdgeOverlayService::class.java.canonicalName}"
    val colonSplitter = android.text.TextUtils.SimpleStringSplitter(':')
    val enabledServicesSetting = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false

    colonSplitter.setString(enabledServicesSetting)
    while (colonSplitter.hasNext()) {
        val componentNameString = colonSplitter.next()
        if (componentNameString.equals(service, ignoreCase = true)) {
            return true
        }
    }
    return false
}
