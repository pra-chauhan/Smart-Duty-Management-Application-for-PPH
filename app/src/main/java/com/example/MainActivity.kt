package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.AppScreen
import com.example.ui.DutyViewModel
import com.example.ui.screens.DutyAllocationScreen
import com.example.ui.screens.DutyPreviewScreen
import com.example.ui.screens.EmployeesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OvertimeScreen
import com.example.ui.screens.PreviousRecordsScreen
import com.example.ui.theme.DutyRegisterTheme

class MainActivity : ComponentActivity() {
    private val viewModel: DutyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DutyRegisterTheme {
                val screen by viewModel.currentScreen.collectAsStateWithLifecycle()
                val todayIso by viewModel.todayIso.collectAsStateWithLifecycle()
                val todaySummary by viewModel.todaySummary.collectAsStateWithLifecycle()
                val activeDutyState by viewModel.activeDutyState.collectAsStateWithLifecycle()
                val employees by viewModel.employees.collectAsStateWithLifecycle()
                val allRecords by viewModel.allRecords.collectAsStateWithLifecycle()
                val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(Unit) {
                    viewModel.messages.collect { message ->
                        snackbarHostState.showSnackbar(message)
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    Crossfade(
                        targetState = screen,
                        animationSpec = tween(durationMillis = 180),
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
                            )

                            AppScreen.DutyAllocation -> DutyAllocationScreen(
                                state = activeDutyState,
                                onShiftSelected = { alloc, shift -> viewModel.setEmployeeShift(alloc, shift) },
                                onLocationSelected = { alloc, loc -> viewModel.setEmployeeLocation(alloc, loc) },
                                onCopyPreviousDay = { viewModel.copyFromPreviousDay() },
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
                                onOpenPdf = { ctx -> viewModel.openPdfPreview(ctx) },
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
                                onBack = { viewModel.navigateBack() },
                            )
                        }
                    }

                    // Overlay snackbar cleanly at top-bottom edge without interfering with screen bottom bars
                    Scaffold(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent,
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    ) { inner ->
                        Box(modifier = Modifier.padding(inner))
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshTodayDateIfChanged()
    }
}
