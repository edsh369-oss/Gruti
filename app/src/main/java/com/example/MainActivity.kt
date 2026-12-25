package com.example

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.CommissionMath
import com.example.data.CommissionRepository
import com.example.data.JobRecord
import com.example.data.UiState
import com.example.data.UserRole
import com.example.data.Workspace
import com.example.notifications.JobNotificationHelper
import com.example.notifications.NotificationPreferences
import com.example.ui.MainViewModel
import com.example.ui.components.AppWallpaperBackground
import com.example.ui.components.BossAuthDialog
import com.example.ui.components.CalculatorSheet
import com.example.ui.components.ExportSheet
import com.example.ui.components.FloatingLiquidGlassNavBar
import com.example.ui.components.JobFormSheet
import com.example.ui.components.LiquidGlassIconBox
import com.example.ui.components.WallpaperPickerSheet
import com.example.ui.components.liquidGlass
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.JobsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SummaryScreen
import com.example.ui.screens.TeamScreen
import com.example.ui.screens.WorkspaceSetupScreen
import com.example.ui.theme.AppWallpaper
import com.example.ui.theme.ControlDeComisionesTheme
import com.example.ui.theme.DisplayPreferences
import com.example.ui.theme.DisplaySettings
import com.example.ui.theme.LocalWallpaperActive
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.WallpaperPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    SUMMARY("Resumen", Icons.Filled.Assessment, Icons.Outlined.Assessment),
    JOBS("Trabajos", Icons.Filled.Work, Icons.Outlined.WorkOutline),
    TEAM("Equipo", Icons.Filled.Groups, Icons.Outlined.Groups),
    SETTINGS("Ajustes", Icons.Filled.Settings, Icons.Outlined.Settings),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val displayPrefs = remember(context) { DisplayPreferences(context) }
            var displaySettings by remember { mutableStateOf(displayPrefs.load()) }
            val systemDark = isSystemInDarkTheme()
            val resolvedDarkTheme = when (displaySettings.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            ControlDeComisionesTheme(
                darkTheme = resolvedDarkTheme,
                dynamicColor = displaySettings.dynamicColor,
            ) {
                AppContent(
                    displaySettings = displaySettings,
                    onDisplaySettingsChange = { updated ->
                        displaySettings = updated
                        displayPrefs.save(updated)
                    },
                )
            }
        }
    }
}

@Composable
private fun AppContent(
    displaySettings: DisplaySettings,
    onDisplaySettingsChange: (DisplaySettings) -> Unit,
) {
    var currentUser by remember { mutableStateOf<FirebaseUser?>(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedShell(
                user = user,
                displaySettings = displaySettings,
                onDisplaySettingsChange = onDisplaySettingsChange,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    user: FirebaseUser,
    displaySettings: DisplaySettings,
    onDisplaySettingsChange: (DisplaySettings) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPrefs = remember(context) { NotificationPreferences(context) }
    var notificationsEnabled by remember { mutableStateOf(notificationPrefs.isEnabled()) }
    var pendingToggleFeedback by remember { mutableStateOf(false) }

    val vm: MainViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MainViewModel(
                    repository = CommissionRepository(db),
                    currentUserId = user.uid,
                    currentUserName = user.displayName ?: user.email?.substringBefore('@') ?: "Usuario",
                    currentUserEmail = user.email.orEmpty(),
                    notificationPrefs = NotificationPreferences(app),
                )
            }
        },
    )

    val workspacesState by vm.workspacesState.collectAsStateWithLifecycle()
    val activeWorkspace by vm.activeWorkspace.collectAsStateWithLifecycle()
    val activeRole by vm.activeRole.collectAsStateWithLifecycle()
    val periodFilter by vm.periodFilter.collectAsStateWithLifecycle()
    val periodSummary by vm.periodSummary.collectAsStateWithLifecycle()
    val employeeDailyHistory by vm.employeeDailyHistory.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()

    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        vm.refreshToday()
        notificationsEnabled = notificationPrefs.isEnabled() &&
            JobNotificationHelper.hasNotificationPermission(context)
    }

    val wallpaperPrefs = remember(context) { WallpaperPreferences(context) }
    var wallpaperConfig by remember { mutableStateOf(wallpaperPrefs.load()) }

    var currentTab by remember { mutableStateOf(AppTab.SUMMARY) }
    var showJobSheet by remember { mutableStateOf(false) }
    var editingJob by remember { mutableStateOf<JobRecord?>(null) }
    var showCalculatorSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showBossAuthDialog by remember { mutableStateOf(false) }
    var showWallpaperSheet by remember { mutableStateOf(false) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        val csv = CommissionMath.buildCsvContent(periodSummary)
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(csv.toByteArray(Charsets.UTF_8))
                        } ?: return@withContext false
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
                vm.emitMessage(
                    if (ok) "Archivo CSV guardado correctamente."
                    else "No se pudo guardar el archivo CSV."
                )
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted && pendingToggleFeedback) {
            notificationsEnabled = false
            notificationPrefs.setEnabled(false)
            vm.emitMessage("Permiso de notificaciones denegado en el sistema.")
        }
        pendingToggleFeedback = false
    }

    LaunchedEffect(Unit) {
        JobNotificationHelper.ensureChannel(context)
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            notificationsEnabled &&
            !JobNotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(vm) {
        vm.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(vm) {
        vm.notificationEvents.collect { event ->
            if (notificationPrefs.isEnabled()) {
                JobNotificationHelper.showNotification(context, event)
            }
        }
    }

    val handleSignOut: () -> Unit = {
        try {
            signOut(credentialManager = CredentialManager.create(context), scope = scope)
        } catch (_: Exception) {
            Firebase.auth.signOut()
        }
    }

    when (val wsState = workspacesState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = wsState.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        is UiState.Success -> {
            val workspace = activeWorkspace
            if (workspace == null) {
                WorkspaceSetupScreen(
                    userName = vm.currentUserName,
                    isBusy = isBusy,
                    onCreateWorkspace = { name, role, pct ->
                        vm.createWorkspace(name, role, pct)
                    },
                    onJoinWorkspace = { code -> vm.joinWorkspace(code) },
                    onSignOut = handleSignOut,
                )
            } else {
                val shareSummaryText = remember(workspace.name, periodSummary, activeRole) {
                    CommissionMath.buildShareSummaryText(
                        workspaceName = workspace.name,
                        summary = periodSummary,
                        isBossDailyOnly = activeRole == UserRole.BOSS,
                    )
                }
                val canReview = workspace.canUserReview(vm.currentUserId)

                CompositionLocalProvider(LocalWallpaperActive provides wallpaperConfig.isCustomActive) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AppWallpaperBackground(
                            config = wallpaperConfig,
                            modifier = Modifier.fillMaxSize(),
                        )

                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val useRail = maxWidth >= 600.dp

                            Row(modifier = Modifier.fillMaxSize()) {
                                if (useRail) {
                                    NavigationRail(
                                        containerColor = Color.Transparent,
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .windowInsetsPadding(WindowInsets.safeDrawing),
                                    ) {
                                        AppTab.entries.forEach { tab ->
                                            val selected = currentTab == tab
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { currentTab = tab },
                                                icon = {
                                                    LiquidGlassIconBox(
                                                        size = 44.dp,
                                                        shape = CircleShape,
                                                        isAccent = selected,
                                                        elevation = if (selected) 8.dp else 4.dp,
                                                    ) {
                                                        Icon(
                                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                            contentDescription = tab.label,
                                                            tint = if (selected) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.onSurface,
                                                            modifier = Modifier.size(22.dp),
                                                        )
                                                    }
                                                },
                                                label = { Text(tab.label) },
                                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    Scaffold(
                                        containerColor = if (wallpaperConfig.isCustomActive) {
                                            Color.Transparent
                                        } else {
                                            MaterialTheme.colorScheme.background
                                        },
                                        contentWindowInsets = WindowInsets.safeDrawing.only(
                                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                                        ),
                                        snackbarHost = {
                                            SnackbarHost(
                                                hostState = snackbarHostState,
                                                modifier = Modifier
                                                    .windowInsetsPadding(WindowInsets.navigationBars)
                                                    .padding(bottom = if (useRail) 12.dp else 80.dp),
                                            )
                                        },
                                        topBar = {
                                            TopAppBar(
                                                colors = TopAppBarDefaults.topAppBarColors(
                                                    containerColor = if (wallpaperConfig.isCustomActive) {
                                                        Color.Transparent
                                                    } else {
                                                        MaterialTheme.colorScheme.background
                                                    },
                                                ),
                                                title = {
                                                    val scheme = MaterialTheme.colorScheme
                                                    val isDark = scheme.background.luminance() < 0.5f
                                                    val titleBrush = remember(scheme.primary, scheme.tertiary, scheme.secondary, isDark) {
                                                        val colors = if (isDark) {
                                                            listOf(
                                                                scheme.primary,
                                                                Color.White.copy(alpha = 0.94f),
                                                                scheme.tertiary,
                                                                scheme.secondary,
                                                            )
                                                        } else {
                                                            listOf(
                                                                scheme.primary,
                                                                scheme.tertiary,
                                                                scheme.secondary,
                                                            )
                                                        }
                                                        Brush.linearGradient(colors = colors)
                                                    }
                                                    Text(
                                                        text = workspace.name,
                                                        style = MaterialTheme.typography.headlineSmall.merge(
                                                            TextStyle(
                                                                brush = titleBrush,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                letterSpacing = (-0.3).sp,
                                                            )
                                                        ),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.testTag("top_team_name_title"),
                                                    )
                                                },
                                                actions = {
                                                    RoleBadgeButton(
                                                        role = activeRole,
                                                        isInteractive = workspace.isSoloOwner(vm.currentUserId) || activeRole == UserRole.EMPLOYEE,
                                                        onClick = {
                                                            if (activeRole == UserRole.EMPLOYEE) {
                                                                showBossAuthDialog = true
                                                            } else {
                                                                vm.switchRole(UserRole.EMPLOYEE)
                                                            }
                                                        },
                                                    )
                                                },
                                            )
                                        },
                                    ) { innerPadding ->
                                        val contentModifier = Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding)

                                        when (currentTab) {
                                            AppTab.SUMMARY -> SummaryScreen(
                                                summary = periodSummary,
                                                periodFilter = periodFilter,
                                                activeRole = activeRole,
                                                employeeDailyHistory = if (activeRole == UserRole.EMPLOYEE) employeeDailyHistory else emptyList(),
                                                onFilterChange = vm::setPeriodFilter,
                                                onShiftPeriod = vm::shiftPeriod,
                                                onJumpToDay = vm::jumpToDay,
                                                onOpenCalculator = { showCalculatorSheet = true },
                                                onOpenExport = { showExportSheet = true },
                                                onAddJob = {
                                                    editingJob = null
                                                    showJobSheet = true
                                                },
                                                onGoToJobs = { currentTab = AppTab.JOBS },
                                                modifier = contentModifier,
                                            )
                                            AppTab.JOBS -> JobsScreen(
                                                summary = periodSummary,
                                                periodFilter = periodFilter,
                                                activeRole = activeRole,
                                                canReview = canReview,
                                                defaultCommissionPct = workspace.defaultCommissionPct,
                                                isBusy = isBusy,
                                                onFilterChange = vm::setPeriodFilter,
                                                onAddJob = {
                                                    editingJob = null
                                                    showJobSheet = true
                                                },
                                                onEditJob = { job ->
                                                    editingJob = job
                                                    showJobSheet = true
                                                },
                                                onDeleteJob = vm::deleteJob,
                                                onApproveJob = vm::approveJob,
                                                modifier = contentModifier,
                                            )
                                            AppTab.TEAM -> TeamScreen(
                                                workspace = workspace,
                                                currentUserId = vm.currentUserId,
                                                activeRole = activeRole,
                                                isBusy = isBusy,
                                                onSwitchRole = vm::switchRole,
                                                onRequestBossAuth = { showBossAuthDialog = true },
                                                onCopyInviteCode = { code ->
                                                    copyToClipboard(context, "Código de invitación", code)
                                                    scope.launch { snackbarHostState.showSnackbar("Código $code copiado.") }
                                                },
                                                onShareInviteCode = { ws -> shareInvite(context, ws) },
                                                onJoinWorkspace = vm::joinWorkspace,
                                                modifier = contentModifier,
                                            )
                                            AppTab.SETTINGS -> SettingsScreen(
                                                workspace = workspace,
                                                currentUserName = vm.currentUserName,
                                                currentUserEmail = vm.currentUserEmail,
                                                activeRole = activeRole,
                                                isBusy = isBusy,
                                                displaySettings = displaySettings,
                                                wallpaperConfig = wallpaperConfig,
                                                onThemeModeChange = { mode ->
                                                    onDisplaySettingsChange(displaySettings.copy(themeMode = mode))
                                                },
                                                onDynamicColorChange = { enabled ->
                                                    onDisplaySettingsChange(displaySettings.copy(dynamicColor = enabled))
                                                },
                                                onOpenWallpaperPicker = { showWallpaperSheet = true },
                                                onWallpaperIntensityChange = { newIntensity ->
                                                    val updated = wallpaperConfig.copy(intensity = newIntensity)
                                                    wallpaperConfig = updated
                                                    wallpaperPrefs.save(updated)
                                                },
                                                onSaveWorkspaceSettings = vm::updateWorkspaceSettings,
                                                onSignOut = handleSignOut,
                                                notificationsEnabled = notificationsEnabled,
                                                onNotificationsEnabledChange = { enabled ->
                                                    notificationsEnabled = enabled
                                                    notificationPrefs.setEnabled(enabled)
                                                    if (
                                                        enabled &&
                                                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                                        !JobNotificationHelper.hasNotificationPermission(context)
                                                    ) {
                                                        pendingToggleFeedback = true
                                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    }
                                                },
                                                modifier = contentModifier,
                                            )
                                        }
                                    }

                                    // Floating Liquid Glass FAB above individual nav orbs
                                    if (activeRole == UserRole.EMPLOYEE && (currentTab == AppTab.SUMMARY || currentTab == AppTab.JOBS)) {
                                        val fabInteraction = remember { MutableInteractionSource() }
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .windowInsetsPadding(WindowInsets.navigationBars)
                                                .padding(
                                                    end = 16.dp,
                                                    bottom = if (useRail) 20.dp else 86.dp,
                                                )
                                                .height(54.dp)
                                                .liquidGlass(
                                                    shape = RoundedCornerShape(27.dp),
                                                    isAccent = true,
                                                    elevation = 6.dp,
                                                    tintColor = MaterialTheme.colorScheme.primary,
                                                )
                                                .clickable(
                                                    interactionSource = fabInteraction,
                                                    indication = ripple(bounded = true),
                                                    onClick = {
                                                        editingJob = null
                                                        showJobSheet = true
                                                    },
                                                )
                                                .padding(horizontal = 20.dp)
                                                .testTag("fab_add_job"),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Add,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                                Text(
                                                    text = "Registrar",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                )
                                            }
                                        }
                                    }

                                    // Detached individual floating liquid glass navigation orbs
                                    if (!useRail) {
                                        FloatingLiquidGlassNavBar(
                                            currentTab = currentTab,
                                            onSelectTab = { currentTab = it },
                                            modifier = Modifier.align(Alignment.BottomCenter),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showJobSheet) {
                    JobFormSheet(
                        existingJob = editingJob,
                        isBusy = isBusy,
                        onDismiss = {
                            showJobSheet = false
                            editingJob = null
                        },
                        onSave = { dateMillis, description, totalCharged, partCost, photoBase64s ->
                            vm.saveJob(
                                existingJob = editingJob,
                                jobDateMillis = dateMillis,
                                description = description,
                                totalCharged = totalCharged,
                                partCost = partCost,
                                photoBase64s = photoBase64s,
                                onSuccess = {
                                    showJobSheet = false
                                    editingJob = null
                                },
                            )
                        },
                    )
                }

                if (showCalculatorSheet) {
                    CalculatorSheet(
                        defaultRatePct = workspace.defaultCommissionPct,
                        onDismiss = { showCalculatorSheet = false },
                    )
                }

                if (showExportSheet) {
                    ExportSheet(
                        summaryText = shareSummaryText,
                        periodLabel = periodSummary.periodLabel,
                        onShareText = {
                            sharePlainText(context, "Resumen - Control de Comisiones", shareSummaryText)
                        },
                        onCopyText = {
                            copyToClipboard(context, "Corte final", shareSummaryText)
                            vm.emitMessage("Resumen copiado al portapapeles.")
                        },
                        onDownloadCsv = {
                            val suffix = if (activeRole == UserRole.BOSS) "diaria" else periodFilter.name.lowercase()
                            val fileName = "comisiones_$suffix.csv"
                            csvLauncher.launch(fileName)
                        },
                        onDismiss = { showExportSheet = false },
                    )
                }

                if (showBossAuthDialog) {
                    BossAuthDialog(
                        previousUserId = vm.currentUserId,
                        canPreviousUserReview = workspace.canUserReview(vm.currentUserId),
                        onDismiss = { showBossAuthDialog = false },
                        onBossVerifiedSameAccount = {
                            showBossAuthDialog = false
                            vm.confirmBossAccessAfterSignIn()
                        },
                    )
                }

                if (showWallpaperSheet) {
                    WallpaperPickerSheet(
                        config = wallpaperConfig,
                        onSelectWallpaper = { selected ->
                            val updated = wallpaperConfig.copy(wallpaper = selected)
                            wallpaperConfig = updated
                            wallpaperPrefs.save(updated)
                        },
                        onPickCustomPhoto = { uri ->
                            scope.launch {
                                val savedPath = wallpaperPrefs.saveCustomPhoto(
                                    uri = uri,
                                    previousPath = wallpaperConfig.customImagePath,
                                )
                                if (savedPath != null) {
                                    val updated = wallpaperConfig.copy(
                                        wallpaper = AppWallpaper.CUSTOM,
                                        customImagePath = savedPath,
                                    )
                                    wallpaperConfig = updated
                                    wallpaperPrefs.save(updated)
                                    snackbarHostState.showSnackbar("Fondo actualizado con tu foto.")
                                } else {
                                    snackbarHostState.showSnackbar("No se pudo cargar la imagen seleccionada.")
                                }
                            }
                        },
                        onIntensityChange = { newIntensity ->
                            val updated = wallpaperConfig.copy(intensity = newIntensity)
                            wallpaperConfig = updated
                            wallpaperPrefs.save(updated)
                        },
                        onDismiss = { showWallpaperSheet = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun RoleBadgeButton(
    role: UserRole,
    isInteractive: Boolean,
    onClick: () -> Unit,
) {
    val isBoss = role == UserRole.BOSS
    val tintColor = if (isBoss) MaterialTheme.colorScheme.secondaryContainer
    else MaterialTheme.colorScheme.primaryContainer
    val fgColor = if (isBoss) MaterialTheme.colorScheme.onSecondaryContainer
    else MaterialTheme.colorScheme.onPrimaryContainer
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(end = 12.dp)
            .height(48.dp)
            .liquidGlass(
                shape = RoundedCornerShape(24.dp),
                isAccent = true,
                elevation = 5.dp,
                tintColor = tintColor,
            )
            .clickable(
                enabled = isInteractive,
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                onClick = onClick,
            )
            .padding(horizontal = 14.dp)
            .testTag("top_role_badge"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (isBoss) Icons.Outlined.SupervisorAccount else Icons.Outlined.Badge,
                contentDescription = if (isInteractive) "Cambiar rol" else "Rol actual",
                tint = fgColor,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = role.label,
                style = MaterialTheme.typography.labelMedium,
                color = fgColor,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}

private fun sharePlainText(context: Context, subject: String, text: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir resumen"))
    }
}

private fun shareInvite(context: Context, workspace: Workspace) {
    val message = "Únete a '${workspace.name}' en Control de Comisiones usando el código: ${workspace.inviteCode}"
    sharePlainText(context, "Invitación a Control de Comisiones", message)
}
