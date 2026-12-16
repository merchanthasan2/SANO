package com.sano.fasting.ui.lock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sano.fasting.ui.components.GradientButton
import com.sano.fasting.ui.theme.Brand

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    BackHandler(enabled = true) { /* stay locked */ }
    LaunchedEffect(Unit) { onUnlock() }
    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Brand.ForestTile, Brand.Forest, Brand.ForestDeep)))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Box(Modifier.size(96.dp).clip(CircleShape).background(Color(0x22FFFFFF)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Lock, null, tint = Brand.Mint, modifier = Modifier.size(44.dp))
            }
            Spacer(Modifier.height(28.dp))
            Text("SANO", style = MaterialTheme.typography.displaySmall, color = Color.White)
            Text("YOUR HEALTH. YOUR RHYTHM.", style = MaterialTheme.typography.labelMedium, color = Brand.MintSoft)
            Spacer(Modifier.height(20.dp))
            Text(
                "Sano is locked to keep your health data private.",
                style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(36.dp))
            GradientButton("Unlock", onClick = onUnlock, icon = Icons.Rounded.Fingerprint, modifier = Modifier.fillMaxWidth())
        }
    }
}
