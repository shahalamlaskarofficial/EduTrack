package com.edutrack.app.ui.navigation

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.edutrack.app.data.backup.BackupValidationResult
import com.edutrack.app.data.local.AcademicJourneyEntity
import com.edutrack.app.data.local.ThemePreference
import com.edutrack.app.data.preferences.AppPreferences
import com.edutrack.app.data.repository.EduTrackRepository
import com.edutrack.app.notifications.StudyReminderWorker
import com.edutrack.app.ui.components.AppTutorialDialog
import com.edutrack.app.ui.components.TermsAndConditionsDialog
import com.edutrack.app.ui.dashboard.DashboardScreen
import com.edutrack.app.ui.dashboard.DashboardViewModel
import com.edutrack.app.ui.planner.PlannerScreen
import com.edutrack.app.ui.planner.PlannerViewModel
import com.edutrack.app.ui.roadmap.RoadmapScreen
import com.edutrack.app.ui.roadmap.RoadmapViewModel
import com.edutrack.app.ui.statistics.StatisticsScreen
import com.edutrack.app.ui.statistics.StatisticsViewModel
import com.edutrack.app.ui.syllabus.SyllabusScreen
import com.edutrack.app.ui.syllabus.SyllabusViewModel
import com.edutrack.app.ui.theme.SuccessGreen
import com.edutrack.app.ui.theme.WarningAmber
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home),
    SYLLABUS("syllabus", "Syllabus", Icons.Rounded.MenuBook),
    ROADMAP("roadmap", "Roadmap", Icons.Rounded.Timeline),
    PLANNER("planner", "Planner", Icons.Rounded.CalendarMonth),
    STATISTICS("statistics", "Stats", Icons.Rounded.BarChart),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EduTrackMainShell(
    repository: EduTrackRepository,
    preferences: AppPreferences,
    onAddNewJourney: () -> Unit
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val journeys by repository.allJourneysFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val activeJourney = journeys.firstOrNull { it.id == preferences.activeJourneyId } ?: journeys.firstOrNull()

    var pendingBackupRestore by remember { mutableStateOf<BackupValidationResult?>(null) }
    var showTutorialDialog by remember { mutableStateOf(false) }
    var showTermsDialog by remember { mutableStateOf(false) }
    var autoTutorialChecked by remember { mutableStateOf(false) }

    LaunchedEffect(preferences.tutorialSeen, activeJourney?.id) {
        if (!autoTutorialChecked && activeJourney != null) {
            autoTutorialChecked = true
            if (!preferences.tutorialSeen) {
                showTutorialDialog = true
            }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Offline permission handled gracefully */ }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = repository.exportBackupToUri(context, uri)
                val msg = res.fold(
                    onSuccess = { count -> "JSON backup exported ($count journey${if (count == 1) "" else "s"})." },
                    onFailure = { err -> "Backup export failed: ${err.localizedMessage}" }
                )
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val validation = repository.validateBackupFromUri(context, uri)
                if (validation.isValid) {
                    pendingBackupRestore = validation
                } else {
                    snackbarHostState.showSnackbar(validation.errorMessage ?: "Invalid backup file.")
                }
            }
        }
    }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val jId = activeJourney?.id ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val res = repository.exportPdfReportToUri(context, uri, jId)
                val msg = res.fold(
                    onSuccess = { "PDF progress report saved to device storage." },
                    onFailure = { err -> "PDF export failed: ${err.localizedMessage}" }
                )
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    fun triggerPdfExport() {
        val dateStamp = LocalDate.now().toString()
        exportPdfLauncher.launch("EduTrack_Report_$dateStamp.pdf")
    }

    fun triggerJsonExport() {
        val dateStamp = LocalDate.now().toString()
        exportJsonLauncher.launch("EduTrack_Backup_$dateStamp.json")
    }

    fun triggerJsonImport() {
        importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }

    LaunchedEffect(activeJourney?.id) {
        activeJourney?.id?.let { repository.ensureOfficialSyllabusLoaded(it) }
    }
    LaunchedEffect(preferences.notificationsEnabled) {
        StudyReminderWorker.syncDailyReminder(context, preferences.notificationsEnabled)
    }

    var showJourneySwitcher by remember { mutableStateOf(false) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: BottomNavTab.HOME.route

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Column {
                        Text(
                            text = "EduTrack",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (activeJourney != null) {
                            Text(
                                text = activeJourney.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showTutorialDialog = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                            contentDescription = "App Tutorial & Guide"
                        )
                    }
                    if (journeys.isNotEmpty()) {
                        IconButton(onClick = { showJourneySwitcher = true }) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Switch Academic Journey"
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                BottomNavTab.entries.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navigateToTab(tab.route) },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                modifier = Modifier.size(21.dp)
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                fontSize = 10.sp,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        val activeId = activeJourney?.id ?: -1L
        NavHost(
            navController = navController,
            startDestination = BottomNavTab.HOME.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(BottomNavTab.HOME.route) {
                val dashboardVm: DashboardViewModel = viewModel(
                    key = "dashboard_$activeId",
                    factory = DashboardViewModel.factory(repository, activeId)
                )
                DashboardScreen(
                    viewModel = dashboardVm,
                    studentName = preferences.studentName,
                    onOpenSyllabus = { navigateToTab(BottomNavTab.SYLLABUS.route) },
                    onOpenRoadmap = { navigateToTab(BottomNavTab.ROADMAP.route) },
                    onOpenPlanner = { navigateToTab(BottomNavTab.PLANNER.route) }
                )
            }
            composable(BottomNavTab.SYLLABUS.route) {
                val syllabusVm: SyllabusViewModel = viewModel(
                    key = "syllabus_$activeId",
                    factory = SyllabusViewModel.factory(repository, activeId)
                )
                SyllabusScreen(viewModel = syllabusVm)
            }
            composable(BottomNavTab.ROADMAP.route) {
                val roadmapVm: RoadmapViewModel = viewModel(
                    key = "roadmap_$activeId",
                    factory = RoadmapViewModel.factory(repository, activeId)
                )
                RoadmapScreen(viewModel = roadmapVm)
            }
            composable(BottomNavTab.PLANNER.route) {
                val plannerVm: PlannerViewModel = viewModel(
                    key = "planner_$activeId",
                    factory = PlannerViewModel.factory(repository, activeId)
                )
                PlannerScreen(viewModel = plannerVm)
            }
            composable(BottomNavTab.STATISTICS.route) {
                val statsVm: StatisticsViewModel = viewModel(
                    key = "stats_$activeId",
                    factory = StatisticsViewModel.factory(repository, activeId)
                )
                StatisticsScreen(
                    viewModel = statsVm,
                    onExportPdfReport = { triggerPdfExport() }
                )
            }
            composable(BottomNavTab.SETTINGS.route) {
                SettingsScreen(
                    preferences = preferences,
                    journeys = journeys,
                    activeJourney = activeJourney,
                    onSelectTheme = { theme -> scope.launch { repository.setTheme(theme) } },
                    onToggleNotifications = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        scope.launch { repository.setNotificationsEnabled(enabled) }
                    },
                    onUpdateStudentName = { newName ->
                        scope.launch {
                            repository.updateStudentName(newName)
                            snackbarHostState.showSnackbar("Student profile name updated.")
                        }
                    },
                    onSelectJourney = { id -> scope.launch { repository.selectActiveJourney(id) } },
                    onDeleteJourney = { journey ->
                        scope.launch { repository.deleteJourney(journey, journeys) }
                    },
                    onAddJourney = onAddNewJourney,
                    onExportJson = { triggerJsonExport() },
                    onImportJson = { triggerJsonImport() },
                    onExportPdf = { triggerPdfExport() },
                    onOpenTutorial = { showTutorialDialog = true },
                    onOpenTerms = { showTermsDialog = true },
                    onResetActiveProgress = {
                        activeJourney?.id?.let { jId ->
                            scope.launch {
                                repository.resetActiveJourneyProgress(jId)
                                snackbarHostState.showSnackbar("Active journey progress reset.")
                            }
                        }
                    },
                    onResetAllData = {
                        scope.launch { repository.resetAllAppData() }
                    }
                )
            }
        }
    }

    if (showTutorialDialog) {
        AppTutorialDialog(
            onDismiss = {
                showTutorialDialog = false
                if (!preferences.tutorialSeen) {
                    scope.launch { repository.setTutorialSeen(true) }
                }
            },
            onOpenTerms = {
                showTutorialDialog = false
                if (!preferences.tutorialSeen) {
                    scope.launch { repository.setTutorialSeen(true) }
                }
                showTermsDialog = true
            }
        )
    }

    if (showTermsDialog) {
        TermsAndConditionsDialog(onDismiss = { showTermsDialog = false })
    }

    pendingBackupRestore?.let { validation ->
        val payload = validation.payload
        if (payload != null) {
            AlertDialog(
                onDismissRequest = { pendingBackupRestore = null },
                title = { Text("Restore Backup?") },
                text = {
                    Text(
                        "Validated EduTrack backup:\n" +
                            "• ${validation.journeyCount} academic journey${if (validation.journeyCount == 1) "" else "s"}\n" +
                            "• ${validation.completedTopics} / ${validation.totalTopics} topics completed\n\n" +
                            "Restoring will replace your current local EduTrack data. Continue?"
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            pendingBackupRestore = null
                            scope.launch {
                                repository.restoreBackupPayload(payload)
                                snackbarHostState.showSnackbar("Backup restored successfully.")
                            }
                        }
                    ) {
                        Text("Restore & Replace", color = MaterialTheme.colorScheme.primary)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { pendingBackupRestore = null }) { Text("Cancel") }
                }
            )
        }
    }

    if (showJourneySwitcher) {
        AlertDialog(
            onDismissRequest = { showJourneySwitcher = false },
            title = { Text("Academic Journeys") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    journeys.forEach { journey ->
                        val isActive = journey.id == activeJourney?.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    scope.launch { repository.selectActiveJourney(journey.id) }
                                    showJourneySwitcher = false
                                },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(journey.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Session: ${journey.academicSession}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isActive) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Active",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showJourneySwitcher = false
                        onAddNewJourney()
                    }
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Journey")
                }
            },
            dismissButton = {
                TextButton(onClick = { showJourneySwitcher = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingsScreen(
    preferences: AppPreferences,
    journeys: List<AcademicJourneyEntity>,
    activeJourney: AcademicJourneyEntity?,
    onSelectTheme: (ThemePreference) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onUpdateStudentName: (String) -> Unit,
    onSelectJourney: (Long) -> Unit,
    onDeleteJourney: (AcademicJourneyEntity) -> Unit,
    onAddJourney: () -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onExportPdf: () -> Unit,
    onOpenTutorial: () -> Unit,
    onOpenTerms: () -> Unit,
    onResetActiveProgress: () -> Unit,
    onResetAllData: () -> Unit
) {
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<AcademicJourneyEntity?>(null) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showResetActiveDialog by remember { mutableStateOf(false) }
    var showResetAllDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text("Settings", style = MaterialTheme.typography.headlineMedium) }

        // Student Profile Name
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showEditNameDialog = true }
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Student Profile", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = preferences.studentName.ifBlank { "Tap to set local display name (optional)" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit Name", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Theme Selector
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePreference.entries.forEach { mode ->
                            val selected = preferences.themePreference == mode
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onSelectTheme(mode) }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = mode.name.lowercase().replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Notifications Toggle
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Local Study Reminders", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Offline WorkManager revision & mission alerts",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.notificationsEnabled,
                        onCheckedChange = onToggleNotifications
                    )
                }
            }
        }

        // App Tutorial & Terms Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Guide & Legal", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenTutorial)
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.AutoMirrored.Rounded.HelpOutline, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("App Tutorial & Feature Guide", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Quick walkthrough of every tab & tool",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenTerms)
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Gavel, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Terms & Conditions", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Open-source syllabus notice & privacy terms",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Backup, Restore & PDF Export
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Backup, Restore & Reports", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Save your complete offline progress as JSON, restore from a verified backup, or export a designed PDF report.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onExportJson,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Backup, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export JSON", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = onImportJson,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.Restore, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore", maxLines = 1, softWrap = false)
                        }
                    }
                    OutlinedButton(
                        onClick = onExportPdf,
                        enabled = activeJourney != null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Academic Progress Report (PDF)")
                    }
                }
            }
        }

        // Syllabus Dataset Info
        activeJourney?.let { journey ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Syllabus Dataset Info", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (journey.isDatasetComplete) "Verified Open Source" else "Incomplete",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (journey.isDatasetComplete) SuccessGreen else WarningAmber
                            )
                        }
                        Text(
                            text = "Source: ${journey.syllabusSourceRef}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Version: ${journey.syllabusDatasetVersion} • Verified: ${journey.syllabusVerifiedDate}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Academic Journeys
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Academic Journeys", style = MaterialTheme.typography.titleMedium)
                TextButton(onClick = onAddJourney) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Track")
                }
            }
        }

        items(journeys, key = { it.id }) { journey ->
            val isActive = journey.id == activeJourney?.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectJourney(journey.id) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(
                    1.dp,
                    if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(journey.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${journey.academicSession} • ${if (isActive) "Active" else "Tap to switch"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { pendingDelete = journey }) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Delete Journey",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Reset Progress Controls
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Reset Progress", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                    OutlinedButton(
                        onClick = { showResetActiveDialog = true },
                        enabled = activeJourney != null,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, null, Modifier.size(16.dp), tint = WarningAmber)
                        Spacer(Modifier.width(8.dp))
                        Text("Reset Active Journey Progress")
                    }
                    OutlinedButton(
                        onClick = { showResetAllDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteForever, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Reset All Local Data", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Developer Info
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Developer Info", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))

                    DeveloperInfoRow(
                        icon = Icons.Rounded.Person,
                        label = "Developer",
                        value = "Shahalam Laskar",
                        onClick = null
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                    DeveloperInfoRow(
                        icon = Icons.Rounded.Email,
                        label = "Email",
                        value = "shahalamlaskar.official@gmail.com",
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:shahalamlaskar.official@gmail.com")
                                putExtra(Intent.EXTRA_SUBJECT, "EduTrack App Feedback")
                            }
                            runCatching { context.startActivity(intent) }
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 8.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    )
                    DeveloperInfoRow(
                        icon = Icons.Rounded.Language,
                        label = "Website",
                        value = "shahalamlaskar.click",
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://shahalamlaskar.click"))
                            runCatching { context.startActivity(intent) }
                        }
                    )
                }
            }
        }

        // About & Privacy
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("About & Privacy", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "EduTrack v1.0.1\nEvery chapter brings you closer.\n\nAll academic records, analytics, study plans, and revisions stay strictly inside your device unless you explicitly export a JSON backup or PDF report. No ads, no tracking SDKs, and no account required.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showEditNameDialog) {
        var nameInput by remember { mutableStateOf(preferences.studentName) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Student Display Name") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateStudentName(nameInput)
                    showEditNameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showResetActiveDialog) {
        AlertDialog(
            onDismissRequest = { showResetActiveDialog = false },
            title = { Text("Reset Active Journey Progress?") },
            text = {
                Text("This resets all topic statuses to \"Not Started\" and clears study missions, revisions, streaks, and badges for \"${activeJourney?.title ?: ""}\". Your syllabus structure remains intact.")
            },
            confirmButton = {
                TextButton(onClick = {
                    onResetActiveProgress()
                    showResetActiveDialog = false
                }) { Text("Reset Progress", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showResetActiveDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showResetAllDialog) {
        AlertDialog(
            onDismissRequest = { showResetAllDialog = false },
            title = { Text("Reset All EduTrack Data?") },
            text = {
                Text("This permanently deletes all academic journeys, custom topics, study plans, and analytics from this device. Export a JSON backup first if you want to keep a copy.")
            },
            confirmButton = {
                TextButton(onClick = {
                    onResetAllData()
                    showResetAllDialog = false
                }) { Text("Erase Everything", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showResetAllDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingDelete?.let { journeyToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Academic Journey?") },
            text = {
                Text("This will permanently remove \"${journeyToDelete.title}\" and all its local progress from this device.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteJourney(journeyToDelete)
                        pendingDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DeveloperInfoRow(
    icon: ImageVector,
    label: String,
    value: String,
    onClick: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = if (onClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
