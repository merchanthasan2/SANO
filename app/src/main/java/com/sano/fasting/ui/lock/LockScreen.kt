package com.sano.fasting.ui.lock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sano.fasting.ui.components.BrandMark
import com.sano.fasting.ui.components.SanoPrimaryButton
import com.sano.fasting.ui.components.kairoEntrance

@Composable
fun LockScreen(onUnlock: () -> Unit) {
    BackHandler(enabled = true) { /* stay locked */ }
    LaunchedEffect(Unit) { onUnlock() }
    Box(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp).kairoEntrance(0)) {
            BrandMark(size = 104.dp)
            Spacer(Modifier.height(28.dp))
            Text("VitaSync", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(20.dp))
            Text(
                "Locked to keep your health data private.",
                style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(36.dp))
            SanoPrimaryButton("Unlock VitaSync", onClick = onUnlock, icon = Icons.Rounded.Fingerprint, modifier = Modifier.fillMaxWidth())
        }
    }
}
