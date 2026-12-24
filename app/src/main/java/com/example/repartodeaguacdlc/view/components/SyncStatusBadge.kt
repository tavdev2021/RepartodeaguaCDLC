package com.example.repartodeaguacdlc.view.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.repartodeaguacdlc.viewmodel.SyncUiState

@Composable
fun SyncStatusBadge(
    state: SyncUiState,
    onSyncClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (backgroundColor, contentColor, icon) = when {
        state.isSyncing -> Triple(
            Color(0xFFE3F2FD),
            Color(0xFF1976D2),
            Icons.Default.Sync
        )
        state.pendingCount > 0 -> Triple(
            Color(0xFFFFF3E0),
            Color(0xFFE65100),
            Icons.Default.CloudUpload
        )
        else -> Triple(
            Color(0xFFE8F5E9),
            Color(0xFF2E7D32),
            Icons.Default.CloudDone
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "SyncRotation")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing)
        ),
        label = "rotation"
    )

    val canSync = state.pendingCount > 0 && !state.isSyncing

    Box(modifier = modifier) {
        Surface(
            modifier = if (canSync) Modifier.clickable { onSyncClick() } else Modifier,
            shape = RoundedCornerShape(16.dp),
            color = backgroundColor,
            shadowElevation = if (canSync) 2.dp else 0.dp
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = "Estado de sincronización",
                    tint = contentColor,
                    modifier = Modifier
                        .size(24.dp)
                        .then(if (state.isSyncing) Modifier.rotate(rotation) else Modifier)
                )
            }
        }

        if (state.pendingCount > 0) {
            Surface(
                shape = CircleShape,
                color = Color(0xFFE65100),
                modifier = Modifier
                    .size(18.dp)
                    .align(Alignment.TopEnd)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "${state.pendingCount}",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
