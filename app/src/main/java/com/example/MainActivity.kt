package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.HomeRepairService
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.HomeRepairService
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.model.UiState
import com.example.data.repository.ApnoFixRepository
import com.example.ui.ApnoFixViewModel
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.MyBookingsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.ApnoFixTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.google.firebase.FirebaseApp.initializeApp(this)
        enableEdgeToEdge()
        setContent {
            ApnoFixTheme {
                AppContent()
            }
        }
    }
}

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    EXPLORE("Explore", Icons.Filled.HomeRepairService, Icons.Outlined.HomeRepairService),
    BOOKINGS("Bookings", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    DASHBOARD("Dashboard", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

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
            val viewModel: ApnoFixViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        ApnoFixViewModel(
                            repository = ApnoFixRepository(db),
                            currentUserId = user.uid,
                            currentUserEmail = user.email,
                            isEmailVerified = user.isEmailVerified,
                            currentDisplayName = user.displayName ?: user.email?.substringBefore("@") ?: "Villager"
                        )
                    }
                }
            )
            ApnoFixMainScaffold(viewModel = viewModel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApnoFixMainScaffold(viewModel: ApnoFixViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val workersState by viewModel.workersState.collectAsStateWithLifecycle()
    val offersState by viewModel.offersState.collectAsStateWithLifecycle()
    val bookingsState by viewModel.bookingsState.collectAsStateWithLifecycle()
    val reviewsState by viewModel.reviewsState.collectAsStateWithLifecycle()
    val workerRatings by viewModel.workerRatings.collectAsStateWithLifecycle()
    val isNewCustomer by viewModel.isNewCustomer.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.EXPLORE) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearActionMessage()
    }

    val visibleTabs = remember(isAdmin) {
        if (isAdmin) {
            listOf(MainTab.EXPLORE, MainTab.BOOKINGS, MainTab.DASHBOARD, MainTab.PROFILE)
        } else {
            listOf(MainTab.EXPLORE, MainTab.BOOKINGS, MainTab.PROFILE)
        }
    }

    if (currentTab !in visibleTabs) {
        currentTab = MainTab.EXPLORE
    }

    BackHandler(enabled = currentTab != MainTab.EXPLORE) {
        currentTab = MainTab.EXPLORE
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    actions = {
                        if (isAdmin) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.padding(end = 12.dp)
                            ) {
                                Text(
                                    text = "Owner",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 840.dp)

                    when (currentTab) {
                        MainTab.EXPLORE -> ExploreScreen(
                            workersState = workersState,
                            offersState = offersState,
                            reviewsState = reviewsState,
                            workerRatings = workerRatings,
                            isNewCustomer = isNewCustomer,
                            isAdmin = isAdmin,
                            isSubmitting = isSubmitting,
                            userName = viewModel.currentDisplayName,
                            onCreateBooking = { w, cName, cPhone, addr, task, slot, date, notes, offer ->
                                viewModel.createBooking(w, cName, cPhone, addr, task, slot, date, notes, offer)
                            },
                            onSubmitReview = { wId, rName, rating, comment ->
                                viewModel.submitReview(wId, null, rName, rating, comment)
                            },
                            onOpenAdminDashboard = { currentTab = MainTab.DASHBOARD },
                            modifier = contentModifier
                        )
                        MainTab.BOOKINGS -> MyBookingsScreen(
                            bookingsState = bookingsState,
                            currentUserId = viewModel.currentUserId,
                            userName = viewModel.currentDisplayName,
                            onCancelBooking = viewModel::cancelBooking,
                            onSubmitReview = { wId, bId, rName, rating, comment ->
                                viewModel.submitReview(wId, bId, rName, rating, comment)
                            },
                            onExploreWorkers = { currentTab = MainTab.EXPLORE },
                            modifier = contentModifier
                        )
                        MainTab.DASHBOARD -> AdminDashboardScreen(
                            workersState = workersState,
                            bookingsState = bookingsState,
                            reviewsState = reviewsState,
                            offersState = offersState,
                            workerRatings = workerRatings,
                            isSubmitting = isSubmitting,
                            onSaveWorker = viewModel::saveWorker,
                            onUpdateAvailability = viewModel::updateWorkerAvailability,
                            onDeleteWorker = viewModel::deleteWorker,
                            onUpdateBookingStatus = viewModel::updateBookingStatus,
                            onModerateReview = viewModel::moderateReview,
                            onDeleteReview = viewModel::deleteReview,
                            onSaveOffer = viewModel::saveOffer,
                            onToggleOfferActive = viewModel::toggleOfferActive,
                            onDeleteOffer = viewModel::deleteOffer,
                            onSeedStarterData = viewModel::seedStarterVillageData,
                            modifier = contentModifier
                        )
                        MainTab.PROFILE -> ProfileScreen(
                            displayName = viewModel.currentDisplayName,
                            email = viewModel.currentUserEmail,
                            uid = viewModel.currentUserId,
                            isAdmin = isAdmin,
                            isNewCustomer = isNewCustomer,
                            activeOffers = ((offersState as? UiState.Success)?.data ?: emptyList()).filter { it.active },
                            onSignOut = {
                                signOut(credentialManager = credentialManager, scope = scope)
                            },
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }
}
