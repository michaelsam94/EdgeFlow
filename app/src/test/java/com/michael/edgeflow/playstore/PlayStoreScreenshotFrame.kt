package com.michael.edgeflow.playstore

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.michael.edgeflow.DashboardPanelView
import com.michael.edgeflow.InteractivePhoneIllustration
import com.michael.edgeflow.SettingsPanelView
import com.michael.edgeflow.ZoneMenuEditorForm
import com.michael.edgeflow.ZonesListPanelView
import com.michael.edgeflow.fixedAreaZones
import com.michael.edgeflow.menuIdForZone
import com.michael.edgeflow.model.DefaultEdgeConfiguration
import com.michael.edgeflow.ui.theme.MyApplicationTheme

enum class PlayStoreScene {
    Dashboard,
    Zones,
    EditActions,
    Settings
}

@Composable
fun PlayStoreScreenshotFrame(scene: PlayStoreScene) {
    val accent = Color(0xFF1B6EF3)
    val zones = fixedAreaZones(DefaultEdgeConfiguration.zones())
    MyApplicationTheme(darkTheme = false, dynamicColor = false) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth > 680.dp
                if (isWide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        VisualizerPanel(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(24.dp),
                            accent = accent
                        )
                        ScenePanel(
                            scene = scene,
                            modifier = Modifier
                                .weight(1.18f)
                                .fillMaxHeight()
                                .padding(top = 24.dp, end = 24.dp, bottom = 24.dp),
                            accent = accent
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        VisualizerPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(245.dp)
                                .padding(start = 16.dp, end = 16.dp, top = 14.dp),
                            accent = accent
                        )
                        ScenePanel(
                            scene = scene,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            accent = accent
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VisualizerPanel(
    modifier: Modifier,
    accent: Color
) {
    val zones = fixedAreaZones(DefaultEdgeConfiguration.zones())
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            InteractivePhoneIllustration(
                zones = zones,
                primaryColor = accent,
                handleAlpha = 0.32f,
                onZoneClicked = {}
            )
        }
    }
}

@Composable
private fun ScenePanel(
    scene: PlayStoreScene,
    modifier: Modifier,
    accent: Color
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        when (scene) {
            PlayStoreScene.Dashboard -> DashboardPanelView(
                recentLogs = PlayStoreTestFixtures.recentLogs,
                primaryColor = accent,
                onClearLogs = {}
            )
            PlayStoreScene.Zones -> ZonesListPanelView(
                zones = fixedAreaZones(DefaultEdgeConfiguration.zones()),
                editingZone = null,
                editingMenuItems = null,
                primaryColor = accent,
                loadMenuItems = { menuId -> DefaultEdgeConfiguration.defaultItemsForMenu(menuId) },
                onEditStart = {},
                onEditCancel = {},
                onSaveMenuItems = { _, _ -> }
            )
            PlayStoreScene.EditActions -> {
                val zone = DefaultEdgeConfiguration.zones().first { it.id == "right_middle" }
                ZoneMenuEditorForm(
                    zone = zone,
                    menuItems = DefaultEdgeConfiguration.defaultItemsForMenu(menuIdForZone(zone)),
                    primaryColor = accent,
                    onCancel = {},
                    onSave = { _, _ -> }
                )
            }
            PlayStoreScene.Settings -> SettingsPanelView(
                themeColorHex = "#1B6EF3",
                edgeFlowEnabled = true,
                hapticEnabled = true,
                visualFeedbackEnabled = true,
                handleThickness = 24f,
                handleAlpha = 0.32f,
                primaryColor = accent,
                onThemeColorChange = {},
                onEdgeFlowToggle = {},
                onHapticToggle = {},
                onVisualFeedbackToggle = {},
                onThicknessChange = {},
                onAlphaChange = {}
            )
        }
    }
}
