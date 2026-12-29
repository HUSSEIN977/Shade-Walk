package com.um.coolspot.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.um.coolspot.data.HeatLevel
import com.um.coolspot.data.Place
import com.um.coolspot.data.campusPlaces
import com.um.coolspot.ui.AppViewModel
import com.um.coolspot.ui.WeatherState

@Composable
fun RouteScreen(vm: AppViewModel, initialDestination: Place?, onShowMap: () -> Unit) {
    var from by remember { mutableStateOf(vm.activeRoute?.from ?: vm.currentPlace) }
    var to by remember {
        mutableStateOf(
            vm.activeRoute?.to ?: initialDestination ?: campusPlaces.first { it.name == "Fakulti Alam Bina" }
        )
    }
    val knownLevel = vm.heatLevel
    val level = knownLevel ?: HeatLevel.CAUTION
    val heatNow = when {
        knownLevel != null -> "Heat now: ${knownLevel.label}."
        vm.weather is WeatherState.Error -> "Live weather is unavailable, so routes assume ${level.label} heat."
        else -> "Checking the heat…"
    }
    val route = vm.activeRoute

    ScreenColumn {
        Text("Cool route", style = MaterialTheme.typography.titleLarge)
        MutedText(
            "$heatNow Shadewalk favours covered walkways and suggests a rest " +
                "after about ${level.maxStretchMinutes} minutes in the open."
        )
        PlacePicker("From", from, { if (it != from) vm.clearRoute(); from = it })
        PlacePicker("To", to, { if (it != to) vm.clearRoute(); to = it })
        Button(
            enabled = from != to && vm.network != null,
            onClick = { vm.planRoute(from, to) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when {
                    from == to -> "Choose two different places"
                    vm.network == null -> "Loading walkways…"
                    else -> "Find my route"
                }
            )
        }

        route?.let { active ->
            SectionCard("Your route") {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Stat("${active.totalMinutes} min", "total walk", Modifier.weight(1f))
                    Stat("${active.coveredPercent}%", "covered", Modifier.weight(1f))
                    Stat("${active.exposedMinutes} min", "in the open", Modifier.weight(1f))
                }
                MutedText(
                    "Fastest path: ${active.fastestMinutes} min, ${active.fastestExposedMinutes} min in the open.",
                    Modifier.padding(top = 8.dp)
                )
                MutedText(
                    if (active.raining) "Planned for rain, so covered paths come first." else "Planned for ${active.sun.label}.",
                    Modifier.padding(top = 4.dp)
                )
                if (active.avoidedShadeReports > 0) {
                    Text(
                        "Routed around ${active.avoidedShadeReports} reported shade " +
                            "problem${if (active.avoidedShadeReports == 1) "" else "s"}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (active.restStops.isEmpty()) {
                    Text(
                        "No rest stop needed on this walk.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                active.restStops.forEach { stop ->
                    Column(Modifier.padding(top = 12.dp)) {
                        Text("Rest at ${stop.place.name}", style = MaterialTheme.typography.bodyLarge)
                        MutedText("${stop.place.type.label} · about ${stop.afterMinutes} min into your walk")
                    }
                }
                vm.waterStopsAlong(active).forEach { stop ->
                    Column(Modifier.padding(top = 12.dp)) {
                        Text("Refill water at ${stop.name}", style = MaterialTheme.typography.bodyLarge)
                        MutedText("${stop.type.label} · water refill marked by students")
                    }
                }
                OutlinedButton(onClick = onShowMap, modifier = Modifier.padding(top = 12.dp)) {
                    Text("Show on map")
                }
            }
            MutedText(
                "Paths come from OpenStreetMap and may be incomplete. Covered sections are as mapped, " +
                    "not yet checked on campus."
            )
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        MutedText(label)
    }
}
