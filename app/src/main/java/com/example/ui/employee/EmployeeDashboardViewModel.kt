package com.example.ui.employee

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.CloudDutyAllocation
import com.example.data.cloud.CloudEmployee
import com.example.data.cloud.CloudOvertimeEntry
import com.example.data.cloud.CloudSnapshotBundle
import com.example.data.cloud.FirestoreDutyRepository
import com.example.data.cloud.OperationType
import com.example.data.cloud.handleFirestoreError
import com.example.data.cloud.unwrapFirestoreMessage
import com.example.domain.DailyOtSummary
import com.example.domain.DutyAnalysisSummary
import com.example.domain.DutyTimeUtils
import com.example.domain.EmployeeAnalysisCalculator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

sealed interface EmployeeLoadState {
    data object Loading : EmployeeLoadState
    data class Ready(val isOfflineCache: Boolean, val hasPendingWrites: Boolean) : EmployeeLoadState
    data class Error(val message: String) : EmployeeLoadState
}

data class EmployeeDashboardUiState(
    val loadState: EmployeeLoadState = EmployeeLoadState.Loading,
    val todayIso: String = DutyTimeUtils.todayIso(),
    val employeeId: String = "",
    val email: String = "",
    val displayName: String = "",
    val uid: String = "",
    val profile: CloudEmployee? = null,
    val allocations: List<CloudDutyAllocation> = emptyList(),
    val overtimeEntries: List<CloudOvertimeEntry> = emptyList(),
    val selectedMonth: String = DutyTimeUtils.todayIso().take(7),
    val selectedYear: String = DutyTimeUtils.todayIso().take(4),
) {
    val todayAllocation: CloudDutyAllocation?
        get() = allocations.firstOrNull { it.dateIso == todayIso }

    val todayOvertime: List<CloudOvertimeEntry>
        get() = overtimeEntries.filter { it.dateIso == todayIso }.sortedBy { it.startMinutes }

    val otByDate: List<DailyOtSummary>
        get() = EmployeeAnalysisCalculator.groupOvertimeByDate(overtimeEntries)

    val availableMonths: List<String>
        get() = EmployeeAnalysisCalculator.availableMonths(allocations, overtimeEntries, todayIso)

    val availableYears: List<String>
        get() = EmployeeAnalysisCalculator.availableYears(allocations, overtimeEntries, todayIso)

    val todayOtMinutes: Int
        get() = EmployeeAnalysisCalculator.computeSummary(
            allocations = emptyList(),
            overtimeEntries = overtimeEntries.filter { it.dateIso == todayIso },
        ).totalOtMinutes

    val monthlyAnalysis: DutyAnalysisSummary
        get() = EmployeeAnalysisCalculator.computeSummary(
            allocations = allocations,
            overtimeEntries = overtimeEntries,
            monthPrefix = selectedMonth,
        )

    val yearlyAnalysis: DutyAnalysisSummary
        get() = EmployeeAnalysisCalculator.computeSummary(
            allocations = allocations,
            overtimeEntries = overtimeEntries,
            yearPrefix = selectedYear,
        )

    val allTimeAnalysis: DutyAnalysisSummary
        get() = EmployeeAnalysisCalculator.computeSummary(
            allocations = allocations,
            overtimeEntries = overtimeEntries,
        )
}

class EmployeeDashboardViewModel(
    private val repository: FirestoreDutyRepository,
    private val currentUserId: String,
    private val employeeId: String,
    private val userEmail: String,
    private val userDisplayName: String,
) : ViewModel() {

    private val _todayIso = MutableStateFlow(DutyTimeUtils.todayIso())
    private val _selectedMonth = MutableStateFlow(DutyTimeUtils.todayIso().take(7))
    private val _selectedYear = MutableStateFlow(DutyTimeUtils.todayIso().take(4))
    private val _retryTrigger = MutableStateFlow(0)
    private val _errorMessage = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val profileFlow = _retryTrigger.flatMapLatest {
        repository.observeEmployeeProfile(employeeId)
            .catch { error ->
                unwrapAndLog(error, OperationType.GET, "employees/$employeeId")
                emit(null)
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val allocationsResultFlow = _retryTrigger.flatMapLatest {
        repository.observeMyPublishedAllocations(currentUserId)
            .catch { error ->
                val msg = unwrapAndLog(error, OperationType.LIST, "duty_allocations")
                _errorMessage.value = msg
                emit(CloudSnapshotBundle(emptyList(), isFromCache = false, hasPendingWrites = false))
            }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val overtimeResultFlow = _retryTrigger.flatMapLatest {
        repository.observeMyPublishedOvertime(currentUserId)
            .catch { error ->
                val msg = unwrapAndLog(error, OperationType.LIST, "overtime_entries")
                _errorMessage.value = msg
                emit(CloudSnapshotBundle(emptyList(), isFromCache = false, hasPendingWrites = false))
            }
    }

    val uiState: StateFlow<EmployeeDashboardUiState> = combine(
        profileFlow,
        allocationsResultFlow,
        overtimeResultFlow,
        _selectedMonth,
        _selectedYear,
        _todayIso,
        _errorMessage,
        _retryTrigger,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val profile = values[0] as CloudEmployee?
        @Suppress("UNCHECKED_CAST")
        val allocBundle = values[1] as CloudSnapshotBundle<CloudDutyAllocation>
        @Suppress("UNCHECKED_CAST")
        val otBundle = values[2] as CloudSnapshotBundle<CloudOvertimeEntry>
        val month = values[3] as String
        val year = values[4] as String
        val today = values[5] as String
        val errorMsg = values[6] as String?

        val loadState = when {
            errorMsg != null && allocBundle.items.isEmpty() && otBundle.items.isEmpty() ->
                EmployeeLoadState.Error(errorMsg)
            else -> EmployeeLoadState.Ready(
                isOfflineCache = allocBundle.isFromCache || otBundle.isFromCache,
                hasPendingWrites = allocBundle.hasPendingWrites || otBundle.hasPendingWrites,
            )
        }

        EmployeeDashboardUiState(
            loadState = loadState,
            todayIso = today,
            employeeId = employeeId,
            email = userEmail,
            displayName = profile?.name?.ifBlank { userDisplayName } ?: userDisplayName,
            uid = currentUserId,
            profile = profile,
            allocations = allocBundle.items,
            overtimeEntries = otBundle.items,
            selectedMonth = month,
            selectedYear = year,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = EmployeeDashboardUiState(
            employeeId = employeeId,
            email = userEmail,
            displayName = userDisplayName,
            uid = currentUserId,
        ),
    )

    fun selectMonth(yearMonth: String) {
        _selectedMonth.value = yearMonth
    }

    fun selectYear(year: String) {
        _selectedYear.value = year
    }

    fun refreshTodayIfChanged() {
        val actual = DutyTimeUtils.todayIso()
        if (actual != _todayIso.value) {
            _todayIso.value = actual
        }
    }

    fun clearErrorAndRetry() {
        _errorMessage.value = null
        _retryTrigger.value++
    }

    private fun unwrapAndLog(error: Throwable, op: OperationType, path: String): String {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val rootError = fsError ?: error
        handleFirestoreError(rootError, op, path)
        return unwrapFirestoreMessage(rootError, "Could not load your published duty records.")
    }
}
