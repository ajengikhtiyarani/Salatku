package com.example.shalatku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.shalatku.ui.theme.ShalatkuTheme
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.shalatku.data.DatabaseProvider
import com.example.shalatku.data.SalatKuSettingsRepository
import com.example.shalatku.data.LocationProvider

// Material "expanded" width breakpoint (M11): at this width or more, Home shows two panes.
private const val EXPANDED_WIDTH_DP = 840

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ShalatkuTheme {
                ShalatkuApp()
            }
        }
    }
}

// Only this composable knows the ViewModel. Screens get values and lambdas.
@Composable
fun ShalatkuApp() {
    val context = LocalContext.current.applicationContext
    val viewModel: SalatKuViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                SalatKuViewModel(
                    dao = DatabaseProvider.getDatabase(context).prayerLogDao(),
                    settingsRepository = SalatKuSettingsRepository(context),
                    locationProvider = LocationProvider(context)
                )
            }
        }
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val expanded = LocalConfiguration.current.screenWidthDp >= EXPANDED_WIDTH_DP

    // M18: one NavController drives both the bottom bar and the detail screen.
    val navController = rememberNavController()
    val entry by navController.currentBackStackEntryAsState()
    val destination = entry?.destination

    // PrayerDetail is a secondary destination, so the bottom bar is hidden there.
    val showBottomBar = destination?.hasRoute<PrayerDetail>() != true

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    NavigationBarItem(
                        selected = destination?.hasRoute<Home>() == true,
                        onClick = { navController.navigateToTopLevel(Home) },
                        icon = { Icon(Icons.Default.Home, contentDescription = null) },
                        label = { Text("Home") }
                    )
                    NavigationBarItem(
                        selected = destination?.hasRoute<Tracker>() == true,
                        onClick = { navController.navigateToTopLevel(Tracker) },
                        icon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
                        label = { Text("Tracker") }
                    )
                    NavigationBarItem(
                        selected = destination?.hasRoute<Tasbih>() == true,
                        onClick = { navController.navigateToTopLevel(Tasbih) },
                        icon = { Icon(Icons.Default.Add, contentDescription = null) },
                        label = { Text("Tasbih") }
                    )
                    NavigationBarItem(
                        selected = destination?.hasRoute<Log>() == true,
                        onClick = { navController.navigateToTopLevel(Log) },
                        icon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                        label = { Text("Log") }
                    )
                }
            }
        }
    ) { innerPadding ->
        // innerPadding is applied once, to the whole NavHost.
        NavHost(
            navController = navController,
            startDestination = Home,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable<Home> {
                HomeScreen(
                    prayers = uiState.prayers,
                    selectedDay = uiState.selectedDay,
                    onSelectDay = { viewModel.onEvent(SalatKuEvent.DaySelected(it)) },
                    modifier = Modifier,
                    expanded = expanded,
                    isLoading = uiState.isLoading,
                    errorMessage = uiState.errorMessage,
                    reminder = uiState.reminder,
                    qiblaDirection = uiState.qiblaDirection,
                    onLoad = { viewModel.onEvent(SalatKuEvent.PrayersLoadRequested) },
                    onLoadWithError = { viewModel.onEvent(SalatKuEvent.PrayersLoadRequestedWithFailure) },
                    onCancel = { viewModel.onEvent(SalatKuEvent.PrayersLoadCancelled) },
                    onLoadQibla = { viewModel.onEvent(SalatKuEvent.QiblaLoadRequested) }

                )
            }
            composable<Tracker> {
                TrackerScreen(
                    prayers = uiState.prayers,
                    donePrayers = uiState.donePrayers,
                    doneCount = uiState.doneCount,
                    onToggle = { viewModel.onEvent(SalatKuEvent.PrayerToggled(it)) },
                    onClear = { viewModel.onEvent(SalatKuEvent.PrayersCleared) },
                    onPrayerClick = { name -> navController.navigate(PrayerDetail(name)) },
                    modifier = Modifier
                )
            }
            composable<Tasbih> {
                TasbihScreen(
                    count = uiState.tasbihCount,
                    rounds = uiState.completedRounds,
                    roundSize = uiState.roundSize,
                    onIncrement = { viewModel.onEvent(SalatKuEvent.TasbihIncremented) },
                    onReset = { viewModel.onEvent(SalatKuEvent.TasbihReset) },
                    onSelectRoundSize = { viewModel.onEvent(SalatKuEvent.RoundSizeSelected(it)) },
                    modifier = Modifier
                )
            }
            composable<Log> {
                LogScreen(cells = sampleLog, modifier = Modifier)
            }
            composable<PrayerDetail> { backStackEntry ->
                val route = backStackEntry.toRoute<PrayerDetail>()
                PrayerDetailScreen(
                    prayer = getPrayerByName(uiState, route.name),
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

fun getPrayerByName(uiState: SalatKuUiState, name: String): Prayer? =
    uiState.prayers.find { it.name == name }

// Switching tabs: don't pile up copies, keep each tab's own state.
private fun NavController.navigateToTopLevel(route: Any) {
    navigate(route) {
        popUpTo(Home) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}