package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.MainViewModel
import com.example.ui.screens.CheckAndInputScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DatabaseScreen
import com.example.ui.screens.PinLockScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SecurityBackupScreen
import com.example.ui.theme.NikCheckerTheme

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_PROJECTS = "projects"
const val ROUTE_INPUT_CHECK = "input_check"
const val ROUTE_DATABASE = "database"
const val ROUTE_REPORTS = "reports"
const val ROUTE_SECURITY = "security"

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TopLevelDestinations = listOf(
    NavDestinationItem(ROUTE_DASHBOARD, "Beranda", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavDestinationItem(ROUTE_PROJECTS, "Proyek", Icons.Filled.FolderCopy, Icons.Outlined.FolderCopy),
    NavDestinationItem(ROUTE_INPUT_CHECK, "Input & Cek", Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline),
    NavDestinationItem(ROUTE_DATABASE, "Database", Icons.Filled.Storage, Icons.Outlined.Storage),
    NavDestinationItem(ROUTE_REPORTS, "Laporan", Icons.Filled.Assessment, Icons.Outlined.Assessment)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NikCheckerTheme {
                NikCheckerRootApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NikCheckerRootApp(viewModel: MainViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                viewModel.onAppBackgrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (state.isInitialized && state.isLocked) {
        PinLockScreen(
            errorMessage = state.pinError,
            onSubmitPin = viewModel::unlockWithPin
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }
    var inputModeIndex by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    val navigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (currentRoute == ROUTE_SECURITY) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { padding ->
            SecurityBackupScreen(
                state = state,
                onBack = { navController.popBackStack() },
                onSetPin = viewModel::setPin,
                onDisablePin = viewModel::disablePin,
                onLockNow = viewModel::lockNow,
                onUpdateSettings = viewModel::updateSecuritySettings,
                onRunRetentionCleanup = viewModel::runRetentionCleanup,
                onExportBackup = viewModel::exportEncryptedBackupToUri,
                onRestoreBackup = viewModel::restoreEncryptedBackupFromUri,
                modifier = Modifier.padding(padding)
            )
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "NIK CHECKER",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { navController.navigate(ROUTE_SECURITY) },
                            modifier = Modifier.testTag("topbar_security_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shield,
                                contentDescription = "Keamanan & Backup",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_tab_${dest.route}")
                            )
                        }
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD,
                        modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                state = state,
                                onSelectProject = viewModel::activateProject,
                                onCreateProject = viewModel::createProject,
                                onNavigateToInputMode = { mode ->
                                    inputModeIndex = mode
                                    navigateTab(ROUTE_INPUT_CHECK)
                                },
                                onNavigateToProjects = { navigateTab(ROUTE_PROJECTS) },
                                onNavigateToSecurity = { navController.navigate(ROUTE_SECURITY) }
                            )
                        }
                        composable(ROUTE_PROJECTS) {
                            ProjectsScreen(
                                state = state,
                                onCreateProject = viewModel::createProject,
                                onActivateProject = viewModel::activateProject,
                                onUpdateProject = viewModel::updateProject,
                                onUpdateStatus = viewModel::updateProjectStatus,
                                onDeleteProject = viewModel::deleteProject
                            )
                        }
                        composable(ROUTE_INPUT_CHECK) {
                            CheckAndInputScreen(
                                state = state,
                                selectedMode = inputModeIndex,
                                onModeChange = { inputModeIndex = it },
                                onSelectProject = viewModel::activateProject,
                                onCreateProject = viewModel::createProject,
                                onManualNikChanged = viewModel::updateManualLiveCheck,
                                onSubmitManual = viewModel::submitManualNik,
                                onRunQuickCheck = viewModel::runQuickCheck,
                                onClearQuickCheck = viewModel::clearQuickCheck,
                                onInspectUri = viewModel::inspectSpreadsheetUri,
                                onCommitExcel = viewModel::commitExcelPreview,
                                onClearExcel = viewModel::clearExcelPreview,
                                onSaveTemplate = viewModel::writeSampleTemplateToUri
                            )
                        }
                        composable(ROUTE_DATABASE) {
                            DatabaseScreen(
                                state = state,
                                onSelectProject = viewModel::activateProject,
                                onCreateProject = viewModel::createProject,
                                onUpdateRecord = viewModel::updateNikRecord,
                                onDeleteRecord = viewModel::deleteNikRecord,
                                onNavigateToInput = {
                                    inputModeIndex = 0
                                    navigateTab(ROUTE_INPUT_CHECK)
                                }
                            )
                        }
                        composable(ROUTE_REPORTS) {
                            ReportsScreen(
                                state = state,
                                onSelectProject = viewModel::activateProject,
                                onCreateProject = viewModel::createProject,
                                onExportProject = viewModel::exportActiveProjectToUri,
                                onOpenSecurity = { navController.navigate(ROUTE_SECURITY) }
                            )
                        }
                        composable(ROUTE_SECURITY) {
                            SecurityBackupScreen(
                                state = state,
                                onBack = { navController.popBackStack() },
                                onSetPin = viewModel::setPin,
                                onDisablePin = viewModel::disablePin,
                                onLockNow = viewModel::lockNow,
                                onUpdateSettings = viewModel::updateSecuritySettings,
                                onRunRetentionCleanup = viewModel::runRetentionCleanup,
                                onExportBackup = viewModel::exportEncryptedBackupToUri,
                                onRestoreBackup = viewModel::restoreEncryptedBackupFromUri
                            )
                        }
                    }
                }
            }
        }
    }
}
