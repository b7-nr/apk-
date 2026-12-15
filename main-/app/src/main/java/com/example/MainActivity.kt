package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.DeviceRepository
import com.example.data.model.Device
import com.example.notifications.ReminderScheduler
import com.example.ui.i18n.AppLanguage
import com.example.ui.i18n.LanguagePrefs
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DeviceDetailScreen
import com.example.ui.screens.DeviceEditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.state.MainTab
import com.example.ui.state.UiState
import com.example.ui.theme.DeviceLogTheme
import com.example.ui.viewmodel.DeviceDetailViewModel
import com.example.ui.viewmodel.DeviceLogViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ReminderScheduler.ensureChannel(this)
        setContent {
            val context = LocalContext.current
            var currentLanguage by remember { mutableStateOf(LanguagePrefs.load(context)) }
            val onLanguageSelected: (AppLanguage) -> Unit = { language ->
                currentLanguage = language
                LanguagePrefs.save(context, language)
            }

            DeviceLogTheme(language = currentLanguage) {
                AppRoot(
                    currentLanguage = currentLanguage,
                    onLanguageSelected = onLanguageSelected
                )
            }
        }
    }
}

@Composable
private fun AppRoot(
    currentLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    val auth = Firebase.auth
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = auth.currentUser },
            onLanguageSelected = onLanguageSelected
        )
    } else {
        // Key composition and ViewModels by uid so sign-out / account switch isolates state cleanly
        key(user.uid) {
            AuthenticatedAppShell(
                currentUserId = user.uid,
                displayName = user.displayName ?: "",
                email = user.email ?: "",
                currentLanguage = currentLanguage,
                onLanguageSelected = onLanguageSelected
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    displayName: String,
    email: String,
    currentLanguage: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainViewModel: DeviceLogViewModel = viewModel(
        key = "main_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                DeviceLogViewModel(DeviceRepository(db), currentUserId)
            }
        }
    )

    LaunchedEffect(s) {
        mainViewModel.updateStrings(s)
    }

    val devicesState by mainViewModel.devicesState.collectAsStateWithLifecycle()
    val filteredDevicesState by mainViewModel.filteredDevices.collectAsStateWithLifecycle()
    val summary by mainViewModel.summaryState.collectAsStateWithLifecycle()
    val alerts by mainViewModel.alertsState.collectAsStateWithLifecycle()
    val settings by mainViewModel.settingsState.collectAsStateWithLifecycle()
    val filter by mainViewModel.filterState.collectAsStateWithLifecycle()
    val isSaving by mainViewModel.isSaving.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(MainTab.DEVICES) }
    var activeDeviceId by remember { mutableStateOf<String?>(null) }
    var editingDevice by remember { mutableStateOf<Device?>(null) }
    var showCreateEditor by remember { mutableStateOf(false) }

    var hasNotifPermission by remember {
        mutableStateOf(ReminderScheduler.hasNotificationPermission(context))
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            val list = (devicesState as? UiState.Success)?.data ?: emptyList()
            ReminderScheduler.scheduleUpcomingAlerts(context, list, settings)
            mainViewModel.emitMessage(s.msgNotifEnabled)
        } else {
            mainViewModel.emitMessage(s.msgNotifDenied)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(mainViewModel) {
        mainViewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Re-schedule local AlarmManager reminders whenever devices, threshold settings, or language change
    LaunchedEffect(devicesState, settings, hasNotifPermission, currentLanguage) {
        val list = (devicesState as? UiState.Success)?.data ?: return@LaunchedEffect
        if (hasNotifPermission && settings.notificationsEnabled) {
            ReminderScheduler.scheduleUpcomingAlerts(context, list, settings)
        }
    }

    val requestNotifPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotifPermission = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val deviceId = activeDeviceId
        if (deviceId != null) {
            key(currentUserId, deviceId) {
                val detailViewModel: DeviceDetailViewModel = viewModel(
                    key = "detail_${currentUserId}_$deviceId",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val dbId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(dbId)
                            DeviceDetailViewModel(DeviceRepository(db), currentUserId, deviceId)
                        }
                    }
                )

                LaunchedEffect(s) {
                    detailViewModel.updateStrings(s)
                }

                val detailSnackbar = remember { SnackbarHostState() }
                LaunchedEffect(detailViewModel) {
                    detailViewModel.messages.collect { msg ->
                        detailSnackbar.showSnackbar(msg)
                    }
                }

                val detailDeviceState by detailViewModel.deviceState.collectAsStateWithLifecycle()
                val detailRepairsState by detailViewModel.repairsState.collectAsStateWithLifecycle()
                val detailNotesState by detailViewModel.notesState.collectAsStateWithLifecycle()
                val detailIsSaving by detailViewModel.isSaving.collectAsStateWithLifecycle()

                DeviceDetailScreen(
                    deviceState = detailDeviceState,
                    repairsState = detailRepairsState,
                    notesState = detailNotesState,
                    settings = settings,
                    isSaving = detailIsSaving,
                    snackbarHostState = detailSnackbar,
                    onBack = { activeDeviceId = null },
                    onEditDevice = { editingDevice = it },
                    onDeleteDevice = { dev ->
                        detailViewModel.deleteDevice(dev) {
                            activeDeviceId = null
                        }
                    },
                    onSaveRepair = { log, existing, onDone ->
                        detailViewModel.saveRepair(log, existing, onDone)
                    },
                    onDeleteRepair = { log, count, totalCost ->
                        detailViewModel.deleteRepair(log, count, totalCost)
                    },
                    onSaveNote = { note, existing, onDone ->
                        detailViewModel.saveNote(note, existing, onDone)
                    },
                    onDeleteNote = { noteId, count ->
                        detailViewModel.deleteNote(noteId, count)
                    },
                    onUpdatePhoto = { isReceipt, fileName ->
                        detailViewModel.updatePhoto(isReceipt, fileName)
                    },
                    onCompleteMaintenance = { dev, notes, cost, day ->
                        detailViewModel.completeMaintenance(dev, notes, cost, day)
                    },
                    onShowMessage = { msg -> detailViewModel.emitMessage(msg) }
                )
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    floatingActionButton = {
                        if (selectedTab == MainTab.DEVICES) {
                            ExtendedFloatingActionButton(
                                onClick = { showCreateEditor = true },
                                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                                text = { Text(s.addDevice) },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("add_device_fab")
                            )
                        }
                    },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                MainTab.entries.forEach { tab ->
                                    val isSelected = selectedTab == tab
                                    NavigationBarItem(
                                        selected = isSelected,
                                        onClick = { selectedTab = tab },
                                        icon = { TabIcon(tab, isSelected, alerts.size) },
                                        label = { Text(tabLabel(tab)) },
                                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { padding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        if (useRail) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                MainTab.entries.forEach { tab ->
                                    val isSelected = selectedTab == tab
                                    NavigationRailItem(
                                        selected = isSelected,
                                        onClick = { selectedTab = tab },
                                        icon = { TabIcon(tab, isSelected, alerts.size) },
                                        label = { Text(tabLabel(tab)) }
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            Crossfade(
                                targetState = selectedTab,
                                label = "main_tab_crossfade",
                                modifier = Modifier.widthIn(max = 760.dp)
                            ) { tab ->
                                when (tab) {
                                    MainTab.DEVICES -> HomeScreen(
                                        devicesState = devicesState,
                                        filteredDevicesState = filteredDevicesState,
                                        summary = summary,
                                        settings = settings,
                                        filter = filter,
                                        userName = displayName.substringBefore(" "),
                                        onSearchChange = mainViewModel::updateSearchQuery,
                                        onCategoryClick = mainViewModel::selectCategory,
                                        onStatusClick = mainViewModel::selectStatusFilter,
                                        onClearFilters = mainViewModel::clearFilters,
                                        onAddDeviceClick = { showCreateEditor = true },
                                        onDeviceClick = { dev -> activeDeviceId = dev.id }
                                    )

                                    MainTab.ALERTS -> AlertsScreen(
                                        alerts = alerts,
                                        settings = settings,
                                        hasNotificationPermission = hasNotifPermission,
                                        onRequestNotificationPermission = requestNotifPermission,
                                        onDeviceClick = { dev -> activeDeviceId = dev.id },
                                        onCompleteMaintenance = { dev, notes, cost, day ->
                                            mainViewModel.completeMaintenance(dev, notes, cost, day)
                                        }
                                    )

                                    MainTab.SETTINGS -> SettingsScreen(
                                        displayName = displayName,
                                        email = email,
                                        summary = summary,
                                        settings = settings,
                                        currentLanguage = currentLanguage,
                                        hasNotificationPermission = hasNotifPermission,
                                        onLanguageSelected = onLanguageSelected,
                                        onRequestNotificationPermission = requestNotifPermission,
                                        onSaveSettings = mainViewModel::saveSettings,
                                        onSendTestNotification = {
                                            if (!hasNotifPermission) {
                                                requestNotifPermission()
                                            } else {
                                                ReminderScheduler.showNotification(
                                                    context = context,
                                                    id = 9999,
                                                    title = s.testNotifTitle,
                                                    body = s.testNotifBody
                                                )
                                                mainViewModel.emitMessage(s.testNotifSentMsg)
                                            }
                                        },
                                        onSignOut = {
                                            signOutUser(credentialManager, scope)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // In-window full-screen overlays keep edge-to-edge navigationBars + IME insets intact
        if (showCreateEditor) {
            DeviceEditorScreen(
                existingDevice = null,
                isSaving = isSaving,
                onDismiss = { showCreateEditor = false },
                onSave = { newDevice ->
                    mainViewModel.createDevice(newDevice) { newId ->
                        showCreateEditor = false
                        activeDeviceId = newId
                    }
                }
            )
        }

        editingDevice?.let { dev ->
            DeviceEditorScreen(
                existingDevice = dev,
                isSaving = isSaving,
                onDismiss = { editingDevice = null },
                onSave = { updated ->
                    mainViewModel.updateDevice(updated) {
                        editingDevice = null
                    }
                }
            )
        }
    }
}

@Composable
private fun tabLabel(tab: MainTab): String {
    val s = LocalAppStrings.current
    return when (tab) {
        MainTab.DEVICES -> s.navDevices
        MainTab.ALERTS -> s.navAlerts
        MainTab.SETTINGS -> s.navSettings
    }
}

@Composable
private fun TabIcon(tab: MainTab, selected: Boolean, alertCount: Int) {
    val icon = when (tab) {
        MainTab.DEVICES -> if (selected) Icons.Rounded.DevicesOther else Icons.Outlined.DevicesOther
        MainTab.ALERTS -> if (selected) Icons.Rounded.Notifications else Icons.Outlined.Notifications
        MainTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
    }
    if (tab == MainTab.ALERTS && alertCount > 0) {
        BadgedBox(
            badge = {
                Badge { Text(if (alertCount > 99) "99+" else alertCount.toString()) }
            }
        ) {
            Icon(imageVector = icon, contentDescription = tabLabel(tab))
        }
    } else {
        Icon(imageVector = icon, contentDescription = tabLabel(tab))
    }
}
