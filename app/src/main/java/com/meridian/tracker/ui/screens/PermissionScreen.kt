package com.meridian.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.meridian.tracker.ui.components.MIcons
import com.meridian.tracker.ui.components.PillButton
import com.meridian.tracker.ui.components.sunriseHill
import com.meridian.tracker.ui.theme.MColors
import com.meridian.tracker.ui.theme.MType

@Composable
fun PermissionScreen(
    onAllow: () -> Unit,
    needsSettings: Boolean,
    onOpenSettings: () -> Unit,
    approximateOnly: Boolean,
) {
    BoxWithConstraints(Modifier.fillMaxSize().background(MColors.Bg)) {
        // The drawing takes what the words leave, and the button stays in view at any text size.
        val artHeight = (maxHeight - 425.dp).coerceIn(220.dp, 470.dp)
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Box(Modifier.fillMaxWidth().height(artHeight).sunriseHill()) {
                    Text("Meridian", style = MType.Title.copy(fontSize = 22.sp), modifier = Modifier.statusBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp))
                }
                Column(Modifier.padding(horizontal = 24.dp)) {
                    Text("Your routes.\nYour data.", style = MType.Title.copy(fontSize = 38.sp, lineHeight = 42.sp, letterSpacing = (-0.03).em), modifier = Modifier.semantics { heading() })
                    Spacer(Modifier.height(10.dp))
                    Text("Meridian records runs, rides and walks on this phone. No account and no feed.", style = MType.Body.copy(color = MColors.Text, fontSize = 16.sp))
                    Spacer(Modifier.height(10.dp))
                    Bullet("Keeps recording with the screen off")
                    Bullet("Works offline, even in airplane mode")
                    Bullet("Activities never leave your phone")
                    Spacer(Modifier.height(10.dp))
                    Text(
                        when {
                            approximateOnly -> "Meridian needs Precise location to measure distance. Turn it on in Settings."
                            needsSettings -> "Location was turned off for Meridian. You can allow it in Settings."
                            else -> "Location draws your route. The notification shows live stats while your screen is off."
                        },
                        style = MType.Small,
                    )
                }
            }
            val settings = needsSettings || approximateOnly
            PillButton(
                if (settings) "Open Settings" else "Allow location",
                icon = if (settings) MIcons.Settings else MIcons.Pin,
                onClick = if (settings) onOpenSettings else onAllow,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
            )
        }
    }
}

@Composable
private fun Bullet(text: String) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(MIcons.Check, contentDescription = null, tint = MColors.Accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MType.Body.copy(color = MColors.Text, fontWeight = FontWeight.Bold))
    }
}
