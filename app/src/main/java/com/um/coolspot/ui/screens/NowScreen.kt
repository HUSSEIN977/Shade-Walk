package com.um.coolspot.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.um.coolspot.data.Activity
import com.um.coolspot.data.HeatLevel
import com.um.coolspot.data.HeatReport
import com.um.coolspot.data.HourlyHeat
import com.um.coolspot.data.describeWeatherCode
import com.um.coolspot.data.isRainy
import com.um.coolspot.data.nearestRestStops
import com.um.coolspot.data.weatherIcon
import com.um.coolspot.ui.AppViewModel
import com.um.coolspot.ui.WeatherState
import com.um.coolspot.ui.theme.heatColors
import kotlin.math.roundToInt

@Composable
fun NowScreen(vm: AppViewModel, onOpenSettings: () -> Unit, onOpenRoute: () -> Unit) {
    val weather = vm.weather
    val report = (weather as? WeatherState.Ready)?.report

    ScreenColumn {
        HeatHero(report, vm.heatLevel, weather, onOpenSettings, vm::refresh)

        if (weather is WeatherState.Error) {
            AppCard {
                Text(weather.message, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = vm::refresh) { Text("Try again") }
            }
        }

        vm.risk()?.let { risk ->
            SectionCard("Your heat risk") {
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Bottom) {
                    Text(
                        "${risk.score}", style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        " / 100 · ${risk.band.label}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
                LinearProgressIndicator(
                    progress = { risk.score / 100f },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).height(10.dp)
                )
                MutedText("Minutes outdoors: ${vm.minutesOutdoors}")
                Slider(
                    value = vm.minutesOutdoors.toFloat(),
                    onValueChange = { vm.minutesOutdoors = it.roundToInt() },
                    valueRange = 5f..60f,
                    steps = 10
                )
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Activity.entries.forEach { activity ->
                        FilterChip(
                            selected = vm.activity == activity,
                            onClick = { vm.activity = activity },
                            label = { Text(activity.label) }
                        )
                    }
                }
            }
        }

        report?.let { BestTimeCard(it.next12Hours) }

        SectionCard("Cool spots near you") {
            Column(Modifier.padding(top = 8.dp)) {
                PlacePicker("I'm near", vm.currentPlace, vm::updateCurrentPlace)
            }
            val closest = nearestRestStops(vm.currentPlace, 8)
                .sortedBy { vm.walkMinutes(vm.currentPlace, it) ?: Int.MAX_VALUE }
                .take(3)
            closest.forEach { place ->
                Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(place.name, style = MaterialTheme.typography.bodyLarge)
                        MutedText(place.type.label)
                    }
                    Text(
                        vm.walkMinutes(vm.currentPlace, place)?.let { "$it min" } ?: "…",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            TextButton(onClick = onOpenRoute) { Text("Plan a cool route") }
        }

        MutedText("Heat index bands follow the US National Weather Service. Weather: Open-Meteo. Not medical advice.")
    }
}

@Composable
private fun HeatHero(
    report: HeatReport?,
    level: HeatLevel?,
    weather: WeatherState,
    onOpenSettings: () -> Unit,
    onRefresh: () -> Unit
) {
    val current = report?.current
    // On calm days the banner follows the chosen theme; once it's genuinely hot it switches to the
    // amber/red heat-warning colours so the danger reads the same whatever palette is picked.
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val themeBanner = if (dark) listOf(scheme.primaryContainer, scheme.secondaryContainer)
    else listOf(scheme.primary, scheme.secondary)
    val bannerColors = when (level) {
        null, HeatLevel.NORMAL -> themeBanner
        else -> heatColors(level)
    }
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(bannerColors))
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Shadewalk", style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text("Universiti Malaya", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                }
                IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, "Refresh", tint = Color.White) }
                IconButton(onClick = onOpenSettings) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
            }
            if (current != null && level != null) {
                MutedHero("Feels like", Modifier.padding(top = 14.dp))
                Text(
                    "%.0f°C".format(current.heatIndex),
                    style = MaterialTheme.typography.displaySmall, color = Color.White
                )
                Text(level.label, style = MaterialTheme.typography.titleLarge, color = Color.White)
                Text(level.advice, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                MutedHero(
                    describeWeatherCode(current.weatherCode) +
                        " · %.0f°C · ".format(current.temperatureC) +
                        "${current.humidity.roundToInt()}% humidity · UV " + "%.0f".format(current.uvIndex),
                    Modifier.padding(top = 8.dp)
                )
                val rainChance = report?.next12Hours?.firstOrNull()?.rainChance ?: 0
                val icon = weatherIcon(current.weatherCode, current.hour)
                Text(
                    if (isRainy(current.weatherCode)) "$icon Raining right now · $rainChance% this hour"
                    else "$icon No rain right now · $rainChance% chance this hour",
                    style = MaterialTheme.typography.titleMedium, color = Color.White,
                    modifier = Modifier.padding(top = 6.dp)
                )
            } else {
                Text(
                    if (weather is WeatherState.Error) "Weather unavailable" else "Checking the heat…",
                    style = MaterialTheme.typography.titleLarge, color = Color.White,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            }
        }
    }
}

@Composable
private fun MutedHero(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.92f))
}

@Composable
private fun BestTimeCard(hours: List<HourlyHeat>) {
    val daylight = hours.filter { it.hour in 7..19 }
    val best = daylight.minByOrNull { it.heatIndex }
    SectionCard("Next 12 hours") {
        if (best != null) {
            Text(
                "Coolest daylight time: ${best.time.substringAfter('T')}, feels like " + "%.0f°C".format(best.heatIndex),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        HeatChart(hours)
    }
}

@Composable
private fun HeatChart(hours: List<HourlyHeat>) {
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val track = MaterialTheme.colorScheme.primaryContainer
    Canvas(Modifier.fillMaxWidth().height(130.dp).padding(top = 8.dp)) {
        if (hours.isEmpty()) return@Canvas
        val labelArea = 20.dp.toPx()
        val chartHeight = size.height - labelArea
        val slot = size.width / hours.size
        val barWidth = slot * 0.62f
        val radius = CornerRadius(minOf(barWidth / 2, 6.dp.toPx()))
        hours.forEachIndexed { i, hour ->
            val left = i * slot + (slot - barWidth) / 2
            drawRoundRect(track, Offset(left, 0f), Size(barWidth, chartHeight), radius)
            val fraction = ((hour.heatIndex - 20) / 30).coerceIn(0.05, 1.0).toFloat()
            val height = chartHeight * fraction
            drawRoundRect(
                heatColors(HeatLevel.from(hour.heatIndex)).last(),
                Offset(left, chartHeight - height), Size(barWidth, height), radius
            )
            if (i % 3 == 0) {
                val text = measurer.measure(hour.time.substringAfter('T'), labelStyle)
                val x = (left + barWidth / 2 - text.size.width / 2f).coerceIn(0f, size.width - text.size.width)
                drawText(text, topLeft = Offset(x, chartHeight + 4.dp.toPx()))
            }
        }
    }
}
