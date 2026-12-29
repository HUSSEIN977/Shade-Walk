package com.um.coolspot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.um.coolspot.data.Place
import com.um.coolspot.ui.AppViewModel
import com.um.coolspot.ui.screens.MapScreen
import com.um.coolspot.ui.screens.NowScreen
import com.um.coolspot.ui.screens.ReportScreen
import com.um.coolspot.ui.screens.RouteScreen
import com.um.coolspot.ui.screens.SettingsScreen
import com.um.coolspot.ui.theme.CoolSpotTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: AppViewModel = viewModel()
            CoolSpotTheme(vm.palette, vm.themeMode) { CoolSpotApp(vm) }
        }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("now", "Now", Icons.Default.Thermostat),
    Tab("map", "Map", Icons.Default.Map),
    Tab("route", "Route", Icons.Default.DirectionsWalk),
    Tab("report", "Report", Icons.Default.Campaign)
)

private fun NavHostController.openTab(route: String) {
    if (route == "now") {
        popBackStack("now", inclusive = false)
    } else {
        navigate(route) {
            popUpTo(graph.findStartDestination().id)
            launchSingleTop = true
        }
    }
}

@Composable
fun CoolSpotApp(vm: AppViewModel) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    var routeDestination by remember { mutableStateOf<Place?>(null) }

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = route == tab.route,
                        onClick = { nav.openTab(tab.route) },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(nav, startDestination = "now", modifier = Modifier.padding(padding)) {
            composable("now") {
                NowScreen(
                    vm,
                    onOpenSettings = { nav.navigate("settings") },
                    onOpenRoute = { nav.openTab("route") }
                )
            }
            composable("map") {
                MapScreen(vm, onRouteTo = { vm.clearRoute(); routeDestination = it; nav.openTab("route") })
            }
            composable("route") {
                RouteScreen(vm, routeDestination, onShowMap = { nav.openTab("map") })
            }
            composable("report") { ReportScreen(vm) }
            composable("settings") { SettingsScreen(vm) }
        }
    }
}
