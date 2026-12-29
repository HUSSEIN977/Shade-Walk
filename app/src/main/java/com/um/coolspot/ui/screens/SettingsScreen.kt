package com.um.coolspot.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.um.coolspot.ui.AppViewModel
import com.um.coolspot.ui.theme.AppPalette
import com.um.coolspot.ui.theme.ThemeMode

@Composable
fun SettingsScreen(vm: AppViewModel) {
    var confirm by remember { mutableStateOf(false) }
    val context = LocalContext.current

    ScreenColumn {
        Text("Settings", style = MaterialTheme.typography.titleLarge)

        SectionCard("Colour theme") {
            AppPalette.entries.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { palette ->
                        PaletteSwatch(palette, vm.palette == palette, { vm.updatePalette(palette) }, Modifier.weight(1f))
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        SectionCard("Appearance") {
            Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = vm.themeMode == mode,
                        onClick = { vm.updateThemeMode(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }
        }

        SectionCard("Heat alerts") {
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MutedText("Warn me when the campus heat reaches Danger.", Modifier.weight(1f))
                val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    vm.updateAlerts(granted)
                }
                Switch(
                    checked = vm.alertsEnabled,
                    onCheckedChange = { on ->
                        if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            notify.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            vm.updateAlerts(on)
                        }
                    }
                )
            }
        }

        SectionCard("Data") {
            MutedText("Delete every report saved on this phone.")
            TextButton(enabled = vm.reports.isNotEmpty(), onClick = { confirm = true }) {
                Text("Delete all reports", color = MaterialTheme.colorScheme.error)
            }
        }

        SectionCard("About") {
            MutedText(
                "Draft for a Universiti Malaya group project on SDG 13.1 and 13.3. Map and walkway data © " +
                    "OpenStreetMap contributors (ODbL). Weather from Open-Meteo. Cool spots and covered " +
                    "walkways have not been surveyed yet."
            )
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Delete all reports?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                TextButton(onClick = { confirm = false; vm.clearReports() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PaletteSwatch(palette: AppPalette, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = MaterialTheme.shapes.small
    val ring = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent
    Column(modifier.clip(shape).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(58.dp)
                .clip(shape)
                .background(Brush.linearGradient(listOf(palette.light.primary, palette.light.secondary)))
                .border(2.dp, ring, shape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
        Text(palette.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
    }
}
