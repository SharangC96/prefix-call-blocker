package com.prefixguard.app.ui

import android.Manifest
import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.prefixguard.app.data.db.BlockRule
import com.prefixguard.app.ui.screens.BlockedLogScreen
import com.prefixguard.app.ui.screens.RuleEditorDialog
import com.prefixguard.app.ui.screens.RulesScreen
import com.prefixguard.app.ui.screens.SettingsScreen
import com.prefixguard.app.ui.screens.StatsScreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrefixGuardRoot(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showRuleDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<BlockRule?>(null) }

    // Refresh permissions whenever returning to the app
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshPermissions()
        val roleManager = context.getSystemService(RoleManager::class.java)
        val granted = roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        if (!granted) {
            coroutineScope.launch {
                val action = snackbarHostState.showSnackbar(
                    message = "Call Screening role not granted yet",
                    actionLabel = "Open Settings"
                )
                if (action == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                    }
                }
            }
        }
    }

    val contactsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    val notificationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                runCatching {
                    val json = viewModel.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(json.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar("Rules exported successfully")
                }.onFailure {
                    snackbarHostState.showSnackbar("Could not export backup")
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes().toString(Charsets.UTF_8)
                    } ?: error("Empty file")
                }.onSuccess { json ->
                    viewModel.importBackupJson(json)
                }.onFailure {
                    snackbarHostState.showSnackbar("Could not read backup file")
                }
            }
        }
    }

    val requestCallScreeningRole: () -> Unit = {
        val roleManager = context.getSystemService(RoleManager::class.java)
        if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            if (roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                }
            } else {
                runCatching {
                    val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
                    roleLauncher.launch(intent)
                }.onFailure {
                    coroutineScope.launch {
                        val action = snackbarHostState.showSnackbar(
                            message = "Could not open role prompt",
                            actionLabel = "Open Settings"
                        )
                        if (action == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                            }
                        }
                    }
                }
            }
        } else {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Call screening role is unavailable on this device")
            }
        }
    }

    val requestContacts = {
        contactsLauncher.launch(Manifest.permission.READ_CONTACTS)
    }

    val requestNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (state.activeTab) {
                            MainTab.RULES -> "PrefixGuard"
                            MainTab.BLOCKED -> "Blocked Log"
                            MainTab.STATS -> "Statistics"
                            MainTab.SETTINGS -> "Settings"
                        }
                    )
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (state.activeTab == MainTab.RULES) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingRule = null
                        showRuleDialog = true
                    },
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text("Add Rule") }
                )
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = state.activeTab == MainTab.RULES,
                    onClick = { viewModel.selectTab(MainTab.RULES) },
                    icon = { Icon(Icons.Rounded.Shield, contentDescription = null) },
                    label = { Text(MainTab.RULES.label) }
                )
                NavigationBarItem(
                    selected = state.activeTab == MainTab.BLOCKED,
                    onClick = { viewModel.selectTab(MainTab.BLOCKED) },
                    icon = { Icon(Icons.Rounded.History, contentDescription = null) },
                    label = { Text(MainTab.BLOCKED.label) }
                )
                NavigationBarItem(
                    selected = state.activeTab == MainTab.STATS,
                    onClick = { viewModel.selectTab(MainTab.STATS) },
                    icon = { Icon(Icons.Rounded.BarChart, contentDescription = null) },
                    label = { Text(MainTab.STATS.label) }
                )
                NavigationBarItem(
                    selected = state.activeTab == MainTab.SETTINGS,
                    onClick = { viewModel.selectTab(MainTab.SETTINGS) },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text(MainTab.SETTINGS.label) }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (state.activeTab) {
                MainTab.RULES -> RulesScreen(
                    state = state,
                    onRequestRole = requestCallScreeningRole,
                    onRequestContacts = requestContacts,
                    onToggleProtection = viewModel::setProtectionEnabled,
                    onToggleRule = viewModel::toggleRule,
                    onEditRule = { rule ->
                        editingRule = rule
                        showRuleDialog = true
                    },
                    onDeleteRule = viewModel::deleteRule,
                    onAddPreset = viewModel::addPresetRule
                )

                MainTab.BLOCKED -> BlockedLogScreen(
                    state = state,
                    onSearchChange = viewModel::setBlockedSearchQuery,
                    onClearRuleFilter = viewModel::clearBlockedRuleFilter,
                    onAllowNumber = { number -> viewModel.allowNumber(number) },
                    onDeleteLog = viewModel::deleteLog
                )

                MainTab.STATS -> StatsScreen(
                    state = state,
                    onGranularityChange = viewModel::setStatsGranularity,
                    onTimeframeChange = viewModel::setStatsTimeframe,
                    onRuleStatClick = { stat ->
                        viewModel.openBlockedLogsForRule(stat.matchType, stat.pattern, stat.label)
                    }
                )

                MainTab.SETTINGS -> SettingsScreen(
                    state = state,
                    onRequestRole = requestCallScreeningRole,
                    onRequestContacts = requestContacts,
                    onRequestNotifications = requestNotifications,
                    onToggleAlwaysAllowContacts = viewModel::setAlwaysAllowContacts,
                    onSaveCountryCode = viewModel::setDefaultCountryCode,
                    onDefaultActionChange = viewModel::setDefaultAction,
                    onToggleSkipSystemNotification = viewModel::setSkipSystemNotification,
                    onToggleLocalNotification = viewModel::setPostLocalNotification,
                    onRetentionChange = viewModel::setRetentionPolicy,
                    onAddAllowEntry = viewModel::allowNumber,
                    onDeleteAllowEntry = viewModel::deleteAllowEntry,
                    onExportJson = { exportLauncher.launch("prefixguard-backup.json") },
                    onImportJson = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                    onClearHistory = viewModel::clearAllLogs
                )
            }
        }
    }

    if (showRuleDialog) {
        RuleEditorDialog(
            existingRule = editingRule,
            defaultAction = state.settings.defaultAction,
            defaultCountryCode = state.settings.defaultCountryCode,
            decisionEngine = viewModel.decisionEngine,
            onDismiss = { showRuleDialog = false },
            onSave = { existingId, label, pattern, matchType, action, isEnabled, onError ->
                viewModel.saveRule(
                    existingId = existingId,
                    label = label,
                    pattern = pattern,
                    matchType = matchType,
                    action = action,
                    isEnabled = isEnabled,
                    onSuccess = { showRuleDialog = false },
                    onError = onError
                )
            }
        )
    }
}
