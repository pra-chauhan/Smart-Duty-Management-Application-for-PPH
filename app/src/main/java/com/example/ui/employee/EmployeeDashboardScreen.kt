package com.example.ui.employee

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OnShiftAmberContainer
import com.example.ui.theme.ShiftAmberContainer
import com.example.ui.theme.SurfaceWhite

enum class EmployeeTab(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
) {
    TODAY("Today", Icons.Default.Today, "emp_tab_today"),
    HISTORY("History", Icons.Default.History, "emp_tab_history"),
    OVERTIME("OT", Icons.Default.MoreTime, "emp_tab_ot"),
    ANALYSIS("Analysis", Icons.Default.Analytics, "emp_tab_analysis"),
    PROFILE("Profile", Icons.Default.Person, "emp_tab_profile"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmployeeDashboardScreen(
    state: EmployeeDashboardUiState,
    onSelectMonth: (String) -> Unit,
    onSelectYear: (String) -> Unit,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(EmployeeTab.TODAY) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyPrimary,
                    titleContentColor = Color.White,
                ),
                title = {
                    Column {
                        Text(
                            text = state.displayName.ifBlank { "Employee Portal" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            text = "${state.employeeId} • Duty Register",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f),
                        )
                    }
                },
                actions = {
                    val isOffline = (state.loadState as? EmployeeLoadState.Ready)?.isOfflineCache == true
                    if (isOffline) {
                        Surface(
                            color = ShiftAmberContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.padding(end = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Default.CloudOff, contentDescription = "Offline cached data", tint = OnShiftAmberContainer, modifier = Modifier.size(14.dp))
                                Text("Cached", style = MaterialTheme.typography.labelSmall, color = OnShiftAmberContainer, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Surface(
                            color = NavyContainer.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.padding(end = 12.dp),
                        ) {
                            Text(
                                "LIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = SurfaceWhite) {
                EmployeeTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1) },
                        modifier = Modifier.testTag(tab.testTag),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
            ) {
                when (val load = state.loadState) {
                    EmployeeLoadState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                CircularProgressIndicator(color = NavyPrimary)
                                Text("Loading your duty schedule…", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    is EmployeeLoadState.Error -> {
                        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Unable to load duty data", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(load.message, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                                Button(onClick = onRetry) { Text("Retry") }
                            }
                        }
                    }

                    is EmployeeLoadState.Ready -> {
                        when (activeTab) {
                            EmployeeTab.TODAY -> TodayDutyTab(state)
                            EmployeeTab.HISTORY -> DutyHistoryTab(state)
                            EmployeeTab.OVERTIME -> MyOvertimeTab(state)
                            EmployeeTab.ANALYSIS -> MyAnalysisTab(state, onSelectMonth, onSelectYear)
                            EmployeeTab.PROFILE -> MyProfileTab(state, onSignOut)
                        }
                    }
                }
            }
        }
    }
}
