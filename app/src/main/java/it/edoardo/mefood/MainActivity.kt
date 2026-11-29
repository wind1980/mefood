package it.edoardo.mefood

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import it.edoardo.mefood.ai.Photos
import it.edoardo.mefood.data.MealType
import it.edoardo.mefood.ui.HistoryScreen
import it.edoardo.mefood.ui.LibraryScreen
import it.edoardo.mefood.ui.MainViewModel
import it.edoardo.mefood.ui.ReviewScreen
import it.edoardo.mefood.ui.SettingsScreen
import it.edoardo.mefood.ui.TodayScreen
import it.edoardo.mefood.ui.theme.MeFoodTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MeFoodTheme { MeFoodApp() } }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("today", "Diario", Icons.Rounded.Today),
    Tab("history", "Storico", Icons.Rounded.BarChart),
    Tab("settings", "Impostazioni", Icons.Rounded.Settings),
)

@Composable
private fun MeFoodApp(vm: MainViewModel = viewModel()) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val snackbar = remember { SnackbarHostState() }
    val message by vm.message.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    var pendingCamera by rememberSaveable { mutableStateOf<String?>(null) }
    // Tipo di pasto scelto con il + di una sezione del Diario (null = deciso dall'orario).
    var pendingType by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCamera
        if (ok && uri != null) {
            vm.startFromPhoto(Uri.parse(uri), pendingType?.let { MealType.of(it) })
            nav.navigate("review")
        }
        pendingCamera = null
        pendingType = null
    }

    fun openCamera(type: MealType?) {
        val uri = Photos.newCameraUri(context)
        pendingCamera = uri.toString()
        pendingType = type?.key
        camera.launch(uri)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            vm.startFromPhoto(uri)
            nav.navigate("review")
        }
    }

    fun goTab(r: String) {
        nav.navigate(r) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Al primo avvio, senza chiave API, si parte dalle impostazioni.
    val startRoute = remember { if (settings.apiKey.isBlank()) "settings" else "today" }
    val onTabs = route in tabs.map { it.route }
    var moreOpen by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.White,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            AnimatedVisibility(onTabs, enter = fadeIn(), exit = fadeOut()) {
                NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                    tabs.forEach { t ->
                        NavigationBarItem(
                            selected = route == t.route,
                            onClick = { goTab(t.route) },
                            icon = { Icon(t.icon, null) },
                            label = { Text(t.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            AnimatedVisibility(route == "today", enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Altri modi di inserire un pasto: si aprono con il pulsante "Altro"
                    AnimatedVisibility(moreOpen, enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            FabOption("Dal mio archivio", Icons.Rounded.Inventory2) {
                                moreOpen = false; vm.startFromLibrary(action = "archivio"); nav.navigate("review")
                            }
                            FabOption("Codice a barre", Icons.Rounded.QrCodeScanner) {
                                moreOpen = false; vm.startFromLibrary(action = "codice"); nav.navigate("review")
                            }
                            FabOption("Dalla galleria", Icons.Rounded.PhotoLibrary) {
                                moreOpen = false
                                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            FabOption("Descrivi a parole", Icons.Rounded.EditNote) {
                                moreOpen = false; vm.startFromText(); nav.navigate("review")
                            }
                        }
                    }
                    SmallFloatingActionButton(
                        onClick = { moreOpen = !moreOpen },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ) { Icon(if (moreOpen) Icons.Rounded.Close else Icons.Rounded.Add, "Altri modi di inserire") }
                    ExtendedFloatingActionButton(
                        onClick = { openCamera(null) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    ) {
                        Icon(Icons.Rounded.CameraAlt, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Fotografa")
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = startRoute,
            enterTransition = { fadeIn() + slideInHorizontally { it / 12 } },
            exitTransition = { fadeOut() },
            popEnterTransition = { fadeIn() },
            popExitTransition = { fadeOut() + slideOutHorizontally { it / 12 } },
        ) {
            composable("today") {
                TodayScreen(
                    vm, padding,
                    onOpenMeal = { id -> vm.editMeal(id); nav.navigate("review") },
                    onAddMeal = { type -> openCamera(type) },
                )
            }
            composable("history") {
                HistoryScreen(vm, padding, onOpenDay = { d -> vm.selectDay(d); goTab("today") })
            }
            composable("settings") { SettingsScreen(vm, padding, onOpenLibrary = { nav.navigate("library") }) }
            composable("library") { LibraryScreen(vm, onBack = { nav.popBackStack() }) }
            composable("review") { ReviewScreen(vm, onClose = { nav.popBackStack() }) }
        }
    }
}

@Composable
private fun FabOption(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = MaterialTheme.shapes.small,
            color = Color.White,
            shadowElevation = 3.dp,
            onClick = onClick,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
        Spacer(Modifier.width(10.dp))
        SmallFloatingActionButton(onClick = onClick, containerColor = MaterialTheme.colorScheme.primaryContainer) {
            Icon(icon, label)
        }
    }
}
