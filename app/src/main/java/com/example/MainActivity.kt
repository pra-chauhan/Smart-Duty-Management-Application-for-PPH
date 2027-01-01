package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.cloud.AuthRepository
import com.example.data.cloud.FirestoreDutyRepository
import com.example.data.cloud.ResolvedUserRole
import com.example.ui.AppScreen
import com.example.ui.DutyViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.RoleRouterViewModel
import com.example.ui.auth.UnassignedAccountScreen
import com.example.ui.employee.EmployeeDashboardScreen
import com.example.ui.employee.EmployeeDashboardViewModel
import com.example.ui.screens.DutyAllocationScreen
import com.example.ui.screens.DutyPreviewScreen
import com.example.ui.screens.EmployeesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OvertimeScreen
import com.example.ui.screens.PreviousRecordsScreen
import com.example.ui.theme.DutyRegisterTheme
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val adminViewModel: DutyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DutyRegisterTheme {
                val authRepository = remember { AuthRepository() }
                val currentUser by authRepository.observeAuthState()
                    .collectAsStateWithLifecycle(initialValue = authRepository.currentUser)

                val user = currentUser
                if (user == null) {
                    AuthScreen(authRepository = authRepository)
                } else {
                    // Key composition and ViewModels by uid so signing out or switching accounts
                    // tears down old Firestore listeners cleanly with zero cross-user leaks.
                    key(user.uid) {
                        AuthenticatedAppRouter(
                            user = user,
                            authRepository = authRepository,
                            adminViewModel = adminViewModel,
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        adminViewModel.refreshTodayDateIfChanged()
    }
}

@Composable
private fun AuthenticatedAppRouter(
    user: FirebaseUser,
    authRepository: AuthRepository,
    adminViewModel: DutyViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val cloudRepository = remember(user.uid) {
        FirestoreDutyRepository(
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id),
            ),
        )
    }

    val roleViewModel: RoleRouterViewModel = viewModel(
        key = "role_${user.uid}",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                RoleRouterViewModel(
                    repository = FirestoreDutyRepository(FirebaseFirestore.getInstance(dbId)),
                    user = user,
                )
            }
        },
    )

    val roleState by roleViewModel.roleState.collectAsStateWithLifecycle()

    val performSignOut: () -> Unit = {
        scope.launch {
            authRepository.signOut(context)
        }
    }

    when (val role = roleState) {
        ResolvedUserRole.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "Verifying your account role…",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        is ResolvedUserRole.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Could not verify account",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = role.message,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                    Button(onClick = { roleViewModel.resolveRole() }) {
                        Text("Retry")
                    }
                    OutlinedButton(onClick = performSignOut) {
                        Text("Sign Out")
                    }
                }
            }
        }

        is ResolvedUserRole.Unassigned -> {
            UnassignedAccountScreen(
                uid = role.uid,
                email = role.email,
                onRetry = { roleViewModel.resolveRole() },
                onSignOut = performSignOut,
            )
        }

        is ResolvedUserRole.Admin -> {
            LaunchedEffect(cloudRepository) {
                adminViewModel.attachCloudRepository(cloudRepository)
            }
            AdminDutyAppContent(
                viewModel = adminViewModel,
                onSignOut = performSignOut,
            )
        }

        is ResolvedUserRole.Employee -> {
            val empViewModel: EmployeeDashboardViewModel = viewModel(
                key = "emp_${role.uid}_${role.employeeId}",
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val dbId = app.getString(R.string.firestore_database_id)
                        EmployeeDashboardViewModel(
                            repository = FirestoreDutyRepository(FirebaseFirestore.getInstance(dbId)),
                            currentUserId = role.uid,
                            employeeId = role.employeeId,
                            userEmail = role.email,
                            userDisplayName = role.displayName,
                        )
                    }
                },
            )
            val empState by empViewModel.uiState.collectAsStateWithLifecycle()
            EmployeeDashboardScreen(
                state = empState,
                onSelectMonth = { empViewModel.selectMonth(it) },
                onSelectYear = { empViewModel.selectYear(it) },
                onRetry = { empViewModel.clearErrorAndRetry() },
                onSignOut = performSignOut,
            )
        }
    }
}

@Composable
internal fun AdminDutyAppContent(
    viewModel: DutyViewModel,
    onSignOut: () -> Unit = {},
) {
    val screen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val todayIso by viewModel.todayIso.collectAsStateWithLifecycle()
    val todaySummary by viewModel.todaySummary.collectAsStateWithLifecycle()
    val activeDutyState by viewModel.activeDutyState.collectAsStateWithLifecycle()
    val employees by viewModel.employees.collectAsStateWithLifecycle()
    val allRecords by viewModel.allRecords.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(
            targetState = screen,
            animationSpec = tween(durationMillis = 160),
            label = "screen_transition",
        ) { targetScreen ->
            when (targetScreen) {
                AppScreen.Home -> HomeScreen(
                    todayIso = todayIso,
                    todayState = todaySummary,
                    employeeCount = employees.size,
                    onCreateTodayDuty = { viewModel.createOrOpenTodayDuty() },
                    onViewTodayDuty = { viewModel.viewTodayDuty() },
                    onOpenPreviousRecords = { viewModel.navigateTo(AppScreen.PreviousRecords) },
                    onOpenEmployees = { viewModel.navigateTo(AppScreen.Employees) },
                    syncStatus = syncStatus,
                    onSyncNow = { viewModel.syncAllToCloud(showSuccessToast = true) },
                    onSignOut = onSignOut,
                )

                AppScreen.DutyAllocation -> DutyAllocationScreen(
                    state = activeDutyState,
                    onShiftSelected = { alloc, shift -> viewModel.setEmployeeShift(alloc, shift) },
                    onLocationSelected = { alloc, loc -> viewModel.setEmployeeLocation(alloc, loc) },
                    onCopyPreviousDay = { viewModel.copyFromPreviousDay() },
                    onSaveDraft = { viewModel.saveCurrentDraft() },
                    onOpenOvertime = { viewModel.openOvertimeForCurrentDate() },
                    onOpenPreview = { viewModel.openPreviewForCurrentDate() },
                    onBack = { viewModel.navigateBack() },
                )

                AppScreen.Overtime -> OvertimeScreen(
                    state = activeDutyState,
                    employees = employees,
                    onAddOvertime = { emp, start, end, loc, notes ->
                        viewModel.addOvertime(emp, start, end, loc, notes)
                    },
                    onUpdateOvertime = { existing, emp, start, end, loc, notes ->
                        viewModel.updateOvertime(existing, emp, start, end, loc, notes)
                    },
                    onDeleteOvertime = { entry -> viewModel.deleteOvertime(entry) },
                    onOpenPreview = { viewModel.openPreviewForCurrentDate() },
                    onBack = { viewModel.navigateBack() },
                )

                AppScreen.DutyPreview -> DutyPreviewScreen(
                    state = activeDutyState,
                    isBusy = isBusy,
                    onEditRegularDuty = { viewModel.openDutyAllocationForCurrentDate() },
                    onEditOvertime = { viewModel.openOvertimeForCurrentDate() },
                    onPublishAndShare = { ctx -> viewModel.publishAndShareOnWhatsApp(ctx) },
                    onShareWhatsApp = { ctx -> viewModel.shareExistingOnWhatsApp(ctx) },
                    onSharePdfOther = { ctx -> viewModel.sharePdfGeneric(ctx) },
                    onGenerateAndOpenPdf = { ctx -> viewModel.openPdfPreview(ctx) },
                    onBack = { viewModel.navigateBack() },
                )

                AppScreen.PreviousRecords -> PreviousRecordsScreen(
                    records = allRecords,
                    onOpenDate = { dateIso -> viewModel.openRecordForDate(dateIso) },
                    onBack = { viewModel.navigateBack() },
                )

                AppScreen.Employees -> EmployeesScreen(
                    employees = employees,
                    onUpdateEmployee = { emp -> viewModel.updateEmployee(emp) },
                    onAddEmployee = { serial, name, designation ->
                        viewModel.addEmployee(serial, name, designation)
                    },
                    onDeleteEmployee = { emp -> viewModel.deleteEmployee(emp) },
                    onLinkAccount = { emp, uid, email -> viewModel.linkEmployeeAccount(emp, uid, email) },
                    onUnlinkAccount = { emp -> viewModel.unlinkEmployeeAccount(emp) },
                    onBack = { viewModel.navigateBack() },
                )
            }
        }

        // Non-blocking SnackbarHost placed directly in Box so it NEVER intercepts touches behind it
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 86.dp, start = 16.dp, end = 16.dp),
        )
    }
}
