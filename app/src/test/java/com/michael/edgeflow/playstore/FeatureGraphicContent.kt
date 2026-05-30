package com.michael.edgeflow.playstore

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.michael.edgeflow.InteractivePhoneIllustration
import com.michael.edgeflow.fixedAreaZones
import com.michael.edgeflow.model.DefaultEdgeConfiguration
import com.michael.edgeflow.ui.theme.MyApplicationTheme

@Composable
fun FeatureGraphicContent() {
    val accent = Color(0xFF1B6EF3)
    val zones = fixedAreaZones(DefaultEdgeConfiguration.zones())
    MyApplicationTheme(darkTheme = false, dynamicColor = false) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF07111F), Color(0xFF123B74), Color(0xFF1B6EF3))
                    )
                )
                .padding(horizontal = 64.dp, vertical = 42.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    modifier = Modifier.size(64.dp),
                    color = Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                    shape = CircleShape
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Build,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = "EdgeFlow",
                    color = Color.White,
                    fontSize = 64.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "One-handed edge gestures for faster Android navigation",
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 25.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 32.sp,
                    modifier = Modifier.width(560.dp)
                )
            }

            Card(
                modifier = Modifier
                    .width(250.dp)
                    .fillMaxHeight(),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.12f)),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                shape = RoundedCornerShape(28.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    InteractivePhoneIllustration(
                        zones = zones,
                        primaryColor = accent,
                        handleAlpha = 0.38f,
                        onZoneClicked = {}
                    )
                }
            }

            Spacer(modifier = Modifier.width(28.dp))

            Column(
                modifier = Modifier.width(156.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                FeatureChip("6 edge zones")
                FeatureChip("30 shortcuts")
                FeatureChip("Haptics")
            }
        }
    }
}

@Composable
private fun FeatureChip(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        shape = RoundedCornerShape(18.dp)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp)
        )
    }
}
