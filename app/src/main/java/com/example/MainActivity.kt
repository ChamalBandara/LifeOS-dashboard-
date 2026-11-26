package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.LifeModule
import com.example.data.LifeOsRepository
import com.example.firebase.AiAssistantService
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.ui.components.GlobalSearchDialog
import com.example.ui.screens.*
import com.example.ui.theme.LifeOsTheme
import com.example.viewmodel.LifeOsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory App Check configuration with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            LifeOsRootApp()
        }
    }
}

@Composable
fun LifeOsRootApp() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        LifeOsTheme(darkTheme = true) {
            AuthScreen(onAuthSuccess = { /* authStateFlow updates automatically */ })
        }
    } else {
        val uid = user.uid
        key(uid) {
            LifeOsAuthenticatedShell(
                currentUserId = uid,
                userDisplayName = user.displayName ?: "LifeOS User",
                userEmail = user.email ?: ""
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeOsAuthenticatedShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String
) {
    val viewModel: LifeOsViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LifeOsViewModel(
                    repository = LifeOsRepository(db),
                    aiService = AiAssistantService(),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail
                )
            }
        }
    )

    val state by viewModel.state.collectAsStateWithLifecycle()
    var currentModule by remember { mutableStateOf(LifeModule.OVERVIEW) }
    var showSearch by remember { mutableStateOf(false) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    // BackHandler for secondary screens returns to Overview cleanly
    BackHandler(enabled = currentModule != LifeModule.OVERVIEW) {
        currentModule = LifeModule.OVERVIEW
    }

    LifeOsTheme(darkTheme = state.profile.darkMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 840.dp

            val drawerContent: @Composable () -> Unit = {
                ModalDrawerSheet(
                    modifier = Modifier.width(290.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 12.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)) {
                            Text("LifeOS", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                            Text("Personal Operating System", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        val groups = LifeModule.entries.groupBy { it.group }
                        groups.forEach { (groupName, modules) ->
                            Text(
                                text = groupName.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                            )
                            modules.forEach { mod ->
                                NavigationDrawerItem(
                                    label = { Text(mod.title, style = MaterialTheme.typography.labelLarge) },
                                    icon = { Icon(moduleIcon(mod), contentDescription = null, modifier = Modifier.size(20.dp)) },
                                    selected = currentModule == mod,
                                    onClick = {
                                        currentModule = mod
                                        if (!isExpanded) {
                                            scope.launch { drawerState.close() }
                                        }
                                    },
                                    badge = {
                                        if (mod == LifeModule.NOTIFICATIONS && state.unreadNotificationsCount > 0) {
                                            Badge { Text("${state.unreadNotificationsCount}") }
                                        }
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 1.dp)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }
            }

            val mainScaffold: @Composable () -> Unit = {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = currentModule.title,
                                    style = MaterialTheme.typography.titleLarge
                                )
                            },
                            navigationIcon = {
                                if (!isExpanded) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("open_nav_drawer_btn")
                                    ) {
                                        Icon(Icons.Default.Menu, contentDescription = "Open navigation menu")
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { showSearch = true },
                                    modifier = Modifier.testTag("top_search_btn")
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = "Global search")
                                }
                                IconButton(
                                    onClick = { currentModule = LifeModule.NOTIFICATIONS },
                                    modifier = Modifier.testTag("top_notifications_btn")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (state.unreadNotificationsCount > 0) {
                                                Badge { Text("${state.unreadNotificationsCount}") }
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.toggleDarkMode(!state.profile.darkMode) },
                                    modifier = Modifier.testTag("top_theme_toggle_btn")
                                ) {
                                    Icon(
                                        if (state.profile.darkMode) Icons.Default.LightMode else Icons.Default.DarkMode,
                                        contentDescription = "Toggle light or dark theme"
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background
                            )
                        )
                    },
                    bottomBar = {
                        if (!isExpanded) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                val primaryTabs = listOf(
                                    Triple(LifeModule.OVERVIEW, "Overview", Icons.Default.Dashboard),
                                    Triple(LifeModule.DAILY_TASKS, "Tasks", Icons.Default.TaskAlt),
                                    Triple(LifeModule.FINANCES, "Wealth", Icons.Default.AccountBalanceWallet),
                                    Triple(LifeModule.JOB_APPLICATIONS, "Career", Icons.Default.Work),
                                    Triple(LifeModule.AI_ASSISTANT, "Gemini", Icons.Default.AutoAwesome)
                                )
                                primaryTabs.forEach { (mod, label, icon) ->
                                    NavigationBarItem(
                                        selected = currentModule == mod,
                                        onClick = { currentModule = mod },
                                        icon = { Icon(icon, contentDescription = label) },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                        modifier = Modifier.testTag("bottom_tab_${mod.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 960.dp)
                        ) {
                            if (!state.errorMessage.isNullOrBlank()) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = state.errorMessage ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = { viewModel.clearError() }) { Text("Dismiss") }
                                    }
                                }
                            }

                            when (currentModule) {
                                LifeModule.OVERVIEW -> DashboardScreen(state, viewModel) { currentModule = it }
                                LifeModule.MY_PERFORMANCE -> MyPerformanceScreen(state, viewModel)
                                LifeModule.LIFE_GOALS -> LifeGoalsScreen(state, viewModel)
                                LifeModule.CAREER_DEVELOPMENT -> CareerDevelopmentScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    onOpenReadiness = { currentModule = LifeModule.CAREER_READINESS },
                                    onAskAiRoadmap = {
                                        currentModule = LifeModule.AI_ASSISTANT
                                        viewModel.askAiAssistant("Based on my target career roles and current skill proficiency, generate a prioritized career learning roadmap with courses, certifications, and weekly study objectives.")
                                    }
                                )
                                LifeModule.CAREER_READINESS -> CareerReadinessScreen(state, viewModel)
                                LifeModule.EDUCATION -> EducationScreen(state, viewModel)
                                LifeModule.DAILY_TASKS -> DailyTasksScreen(state, viewModel)
                                LifeModule.WORK_HOURS -> WorkHoursScreen(state, viewModel)
                                LifeModule.SLEEP_TRACKER -> SleepTrackerScreen(state, viewModel)
                                LifeModule.FINANCES -> FinancesScreen(state, viewModel)
                                LifeModule.FINANCIAL_INDEPENDENCE -> FinancialIndependenceScreen(state, viewModel)
                                LifeModule.INVESTMENTS -> InvestmentsScreen(state, viewModel)
                                LifeModule.SHOPPING -> ShoppingScreen(state, viewModel)
                                LifeModule.TRAVEL -> TravelScreen(state, viewModel)
                                LifeModule.UK_VISA_TRACKER -> UkVisaTrackerScreen(state, viewModel)
                                LifeModule.JOB_DISCOVERY -> JobDiscoveryScreen(state, viewModel) { currentModule = LifeModule.JOB_APPLICATIONS }
                                LifeModule.JOB_APPLICATIONS -> JobApplicationsScreen(state, viewModel)
                                LifeModule.AI_ASSISTANT -> AiAssistantScreen(state, viewModel)
                                LifeModule.REPORTS -> ReportsScreen(state, viewModel)
                                LifeModule.NOTIFICATIONS -> NotificationsScreen(state, viewModel)
                                LifeModule.SETTINGS -> SettingsScreen(state, viewModel)
                            }
                        }
                    }
                }
            }

            if (isExpanded) {
                PermanentNavigationDrawer(
                    drawerContent = drawerContent,
                    content = mainScaffold
                )
            } else {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = drawerContent,
                    content = mainScaffold
                )
            }
        }

        if (showSearch) {
            GlobalSearchDialog(
                state = state,
                onDismiss = { showSearch = false },
                onNavigate = { currentModule = it }
            )
        }
    }
}

private fun moduleIcon(module: LifeModule): ImageVector = when (module) {
    LifeModule.OVERVIEW -> Icons.Default.Dashboard
    LifeModule.MY_PERFORMANCE -> Icons.Default.Speed
    LifeModule.LIFE_GOALS -> Icons.Default.Flag
    LifeModule.CAREER_DEVELOPMENT -> Icons.Default.WorkspacePremium
    LifeModule.CAREER_READINESS -> Icons.Default.Psychology
    LifeModule.EDUCATION -> Icons.Default.School
    LifeModule.DAILY_TASKS -> Icons.Default.TaskAlt
    LifeModule.WORK_HOURS -> Icons.Default.Schedule
    LifeModule.SLEEP_TRACKER -> Icons.Default.Bedtime
    LifeModule.FINANCES -> Icons.Default.AccountBalanceWallet
    LifeModule.FINANCIAL_INDEPENDENCE -> Icons.Default.Savings
    LifeModule.INVESTMENTS -> Icons.Default.CandlestickChart
    LifeModule.SHOPPING -> Icons.Default.ShoppingBag
    LifeModule.TRAVEL -> Icons.Default.FlightTakeoff
    LifeModule.UK_VISA_TRACKER -> Icons.Default.Public
    LifeModule.JOB_DISCOVERY -> Icons.Default.TravelExplore
    LifeModule.JOB_APPLICATIONS -> Icons.Default.Work
    LifeModule.AI_ASSISTANT -> Icons.Default.AutoAwesome
    LifeModule.REPORTS -> Icons.Default.Assessment
    LifeModule.NOTIFICATIONS -> Icons.Default.Notifications
    LifeModule.SETTINGS -> Icons.Default.Settings
}
