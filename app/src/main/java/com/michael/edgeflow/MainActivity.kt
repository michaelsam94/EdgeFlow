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
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.michael.edgeflow.data.EdgeFlowRepository
import com.michael.edgeflow.model.DefaultEdgeConfiguration
import com.michael.edgeflow.model.EdgeZone
import com.michael.edgeflow.model.GestureAction
import com.michael.edgeflow.model.GestureEventLog
import com.michael.edgeflow.model.PieMenuItem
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
    var editingMenuItems by remember { mutableStateOf<List<PieMenuItem>?>(null) }
    val fixedZones = remember(zonesList) { fixedAreaZones(zonesList) }

    fun startEditingArea(zone: EdgeZone) {
        editingZone = zone
        editingMenuItems = null
        selectedSubTab = "zones"
        coroutineScope.launch(Dispatchers.IO) {
            val menuId = menuIdForZone(zone)
            val storedItems = repository.getPieItemsForMenu(menuId)
            val items = menuItemsForEditor(menuId, storedItems)
            withContext(Dispatchers.Main) {
                if (editingZone?.id == zone.id) {
                    editingMenuItems = items
                }
            }
        }
    }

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
                                    text = "Tap an edge area to edit its five hold + swipe actions.",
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
                                        zones = fixedZones,
                                        primaryColor = primaryAccentColor,
                                        handleAlpha = handleAlpha,
                                        onZoneClicked = ::startEditingArea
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
                                        zones = fixedZones,
                                        editingZone = editingZone,
                                        editingMenuItems = editingMenuItems,
                                        primaryColor = primaryAccentColor,
                                        onEditStart = ::startEditingArea,
                                        onEditCancel = {
                                            editingZone = null
                                            editingMenuItems = null
                                        },
                                        onSaveMenuItems = { menuId, items ->
                                            coroutineScope.launch(Dispatchers.IO) {
                                                repository.savePieItemsForMenu(menuId, items)
                                                withContext(Dispatchers.Main) {
                                                    editingZone = null
                                                    editingMenuItems = null
                                                    Toast.makeText(context, "Area actions updated successfully", Toast.LENGTH_SHORT).show()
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

fun fixedAreaZones(savedZones: List<EdgeZone>): List<EdgeZone> {
    val savedById = savedZones.associateBy { it.id }
    return DefaultEdgeConfiguration.zones().map { defaultZone ->
        val savedZone = savedById[defaultZone.id]
        defaultZone.copy(action = savedZone?.action ?: defaultZone.action)
    }
}

fun menuIdForZone(zone: EdgeZone): String {
    return (zone.action as? GestureAction.OpenPieMenu)?.menuId ?: "menu_${zone.id}"
}

fun menuItemsForEditor(menuId: String, storedItems: List<PieMenuItem>): List<PieMenuItem> {
    val defaults = DefaultEdgeConfiguration.defaultItemsForMenu(menuId)
    val sourceItems = storedItems.ifEmpty { defaults }
    return (0 until 5).map { index ->
        sourceItems.getOrNull(index)
            ?: defaults.getOrNull(index)
            ?: PieMenuItem(
                id = "${menuId}_item_$index",
                label = GestureAction.Back.label,
                action = GestureAction.Back,
                angleDegrees = index * 45f
            )
    }
}

fun supportedMenuActions(): List<GestureAction> = listOf(
    GestureAction.Back,
    GestureAction.Home,
    GestureAction.Recents,
    GestureAction.Notifications,
    GestureAction.QuickSettings,
    GestureAction.VolumeUp,
    GestureAction.VolumeDown,
    GestureAction.SplitScreen
)

private fun String.positionInitial(): String {
    return when {
        contains("Top", ignoreCase = true) -> "T"
        contains("Middle", ignoreCase = true) -> "M"
        contains("Bottom", ignoreCase = true) -> "B"
        else -> take(1).uppercase()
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
            .pointerInput(zones) {
                detectTapGestures { offset ->
                    val side = when {
                        offset.x <= 52f -> ScreenEdge.LEFT
                        offset.x >= size.width - 52f -> ScreenEdge.RIGHT
                        else -> null
                    }
                    if (side != null) {
                        val yFraction = ((offset.y - 15f) / (size.height - 30f)).coerceIn(0f, 1f)
                        zones.firstOrNull { zone ->
                            zone.edge == side && yFraction >= zone.startFraction && yFraction <= zone.endFraction
                        }?.let(onZoneClicked)
                    }
                }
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
    editingMenuItems: List<PieMenuItem>?,
    primaryColor: Color,
    onEditStart: (EdgeZone) -> Unit,
    onEditCancel: () -> Unit,
    onSaveMenuItems: (String, List<PieMenuItem>) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (editingZone == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Text(
                    "Edge Areas",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "Each area opens a five-action menu after hold + swipe inward.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    listOf(ScreenEdge.LEFT, ScreenEdge.RIGHT).forEach { edge ->
                        item {
                            Text(
                                text = if (edge == ScreenEdge.LEFT) "Left Edge" else "Right Edge",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                            )
                        }
                        items(zones.filter { it.edge == edge }) { zone ->
                            AreaCard(
                                zone = zone,
                                primaryColor = primaryColor,
                                onClick = { onEditStart(zone) }
                            )
                        }
                    }
                }
            }
        } else {
            ZoneMenuEditorForm(
                zone = editingZone,
                menuItems = editingMenuItems,
                primaryColor = primaryColor,
                onCancel = onEditCancel,
                onSave = onSaveMenuItems
            )
        }
    }
}

@Composable
fun AreaCard(
    zone: EdgeZone,
    primaryColor: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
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
                Text(
                    text = zone.name.positionInitial(),
                    fontWeight = FontWeight.ExtraBold,
                    color = primaryColor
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
                    text = "Opens 5 custom actions",
                    style = MaterialTheme.typography.bodySmall,
                    color = primaryColor,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Hold, then swipe inward from this edge area.",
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

@Composable
fun ZoneMenuEditorForm(
    zone: EdgeZone,
    menuItems: List<PieMenuItem>?,
    primaryColor: Color,
    onCancel: () -> Unit,
    onSave: (String, List<PieMenuItem>) -> Unit
) {
    val menuId = remember(zone) { menuIdForZone(zone) }
    var editableItems by remember(menuId, menuItems) {
        mutableStateOf(menuItems?.let { menuItemsForEditor(menuId, it) })
    }

    LaunchedEffect(menuId, menuItems) {
        editableItems = menuItems?.let { menuItemsForEditor(menuId, it) }
    }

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
                "Edit ${zone.name} Actions",
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            TextButton(onClick = onCancel) {
                Text("Cancel", color = MaterialTheme.colorScheme.error)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            "Five-action hold + swipe menu",
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "Choose the system action assigned to each menu slot. Area boundaries stay fixed.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        val items = editableItems
        if (items == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = primaryColor)
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items.forEachIndexed { index, item ->
                    PieMenuSlotEditor(
                        slotNumber = index + 1,
                        item = item,
                        primaryColor = primaryColor,
                        onActionSelected = { action ->
                            editableItems = items.mapIndexed { itemIndex, existing ->
                                if (itemIndex == index) {
                                    existing.copy(action = action, label = action.label)
                                } else {
                                    existing
                                }
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = { onSave(menuId, items) },
                colors = ButtonDefaults.buttonColors(containerColor = primaryColor),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save 5 Actions", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun PieMenuSlotEditor(
    slotNumber: Int,
    item: PieMenuItem,
    primaryColor: Color,
    onActionSelected: (GestureAction) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(primaryColor.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    slotNumber.toString(),
                    fontWeight = FontWeight.ExtraBold,
                    color = primaryColor,
                    fontSize = 13.sp
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.label,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Slot angle: ${item.angleDegrees.toInt()} deg",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                TextButton(onClick = { expanded = true }) {
                    Text("Change", color = primaryColor, fontWeight = FontWeight.Bold)
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    supportedMenuActions().forEach { action ->
                        DropdownMenuItem(
                            text = { Text(action.label) },
                            onClick = {
                                expanded = false
                                onActionSelected(action)
                            }
                        )
                    }
                }
            }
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
