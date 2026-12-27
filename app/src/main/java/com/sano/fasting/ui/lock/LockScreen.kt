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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sano.fasting.ui.components.KairoAtmosphereBackdrop
import com.sano.fasting.ui.components.KairoBrandCrest
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.kairoEntrance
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
        KairoAtmosphereBackdrop(
            accentPrimary = Brand.Mint.copy(alpha = 0.25f),
            accentSecondary = Brand.Teal.copy(alpha = 0.18f),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp).kairoEntrance(0)) {
            KairoBrandCrest(size = 104.dp, animated = true)
            Spacer(Modifier.height(28.dp))
            Text("VITASYNC", style = MaterialTheme.typography.displaySmall, color = Color.White)
            Text("YOUR HEALTH RHYTHM", style = MaterialTheme.typography.labelMedium, color = Brand.MintSoft)
            Spacer(Modifier.height(20.dp))
            Text(
                "VitaSync is locked to keep your health data private.",
                style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.8f), textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(36.dp))
            SanoPrimaryButton("Unlock VitaSync", onClick = onUnlock, icon = Icons.Rounded.Fingerprint, modifier = Modifier.fillMaxWidth())
        }
    }
}
