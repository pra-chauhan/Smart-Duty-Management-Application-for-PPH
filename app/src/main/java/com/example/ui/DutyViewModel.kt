package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.DutyAllocationEntity
import com.example.data.DutyRegisterEntity
import com.example.data.DutyRegisterSummaryRow
import com.example.data.DutyRepository
import com.example.data.EmployeeEntity
import com.example.data.OvertimeEntryEntity
import com.example.data.cloud.FirestoreDutyRepository
import com.example.data.cloud.SyncState
import com.example.data.cloud.SyncStatusUi
import com.example.data.cloud.unwrapFirestoreMessage
import com.example.domain.DutySummaryCounts
import com.example.domain.DutyTimeUtils
import com.example.domain.OverlapWarning
import com.example.domain.RegisterStatus
import com.example.domain.ShiftType
import com.example.pdf.DutyPdfGenerator
import com.example.pdf.DutyShareUtils
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AppScreen {
    data object Home : AppScreen
    data object DutyAllocation : AppScreen
    data object Overtime : AppScreen
    data object DutyPreview : AppScreen
    data object PreviousRecords : AppScreen
    data object Employees : AppScreen
}

data class ActiveDutyUiState(
    val dateIso: String = DutyTimeUtils.todayIso(),
    val register: DutyRegisterEntity? = null,
    val allocations: List<DutyAllocationEntity> = emptyList(),
    val overtimeEntries: List<OvertimeEntryEntity> = emptyList(),
    val overlapWarnings: List<OverlapWarning> = emptyList(),
    val summary: DutySummaryCounts = DutySummaryCounts(),
    val isLoading: Boolean = true,
) {
    val status: RegisterStatus
        get() = RegisterStatus.fromCode(register?.status ?: RegisterStatus.DRAFT.code)

    val isPublished: Boolean
        get() = status == RegisterStatus.PUBLISHED
}

class DutyViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val repository: DutyRepository = DutyRepository(AppDatabase.getInstance(application).dutyDao())

    private var cloudRepository: FirestoreDutyRepository? = null

    private val _syncStatus = MutableStateFlow(SyncStatusUi())
    val syncStatus: StateFlow<SyncStatusUi> = _syncStatus.asStateFlow()

    private val _backStack = MutableStateFlow<List<AppScreen>>(listOf(AppScreen.Home))
    val currentScreen: StateFlow<AppScreen> = _backStack
        .map { it.lastOrNull() ?: AppScreen.Home }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppScreen.Home)

    private val _todayIso = MutableStateFlow(DutyTimeUtils.todayIso())
    val todayIso: StateFlow<String> = _todayIso.asStateFlow()

    private val _selectedDateIso = MutableStateFlow(DutyTimeUtils.todayIso())
    val selectedDateIso: StateFlow<String> = _selectedDateIso.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val employees: StateFlow<List<EmployeeEntity>> = repository.observeEmployees()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRecords: StateFlow<List<DutyRegisterSummaryRow>> = repository.observeAllRegisterSummaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val todaySummary: StateFlow<ActiveDutyUiState> = _todayIso
        .flatMapLatest { date ->
            combine(
                repository.observeRegister(date),
                repository.observeAllocations(date),
                repository.observeOvertime(date),
            ) { reg, allocs, ots ->
                val warnings = DutyRepository.computeOverlapWarnings(allocs, ots)
                ActiveDutyUiState(
                    dateIso = date,
                    register = reg,
                    allocations = allocs,
                    overtimeEntries = ots,
                    overlapWarnings = warnings,
                    summary = DutyRepository.computeSummary(allocs, ots, warnings),
                    isLoading = false,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ActiveDutyUiState())

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeDutyState: StateFlow<ActiveDutyUiState> = _selectedDateIso
        .flatMapLatest { date ->
            combine(
                repository.observeRegister(date),
                repository.observeAllocations(date),
                repository.observeOvertime(date),
            ) { reg, allocs, ots ->
                val warnings = DutyRepository.computeOverlapWarnings(allocs, ots)
                ActiveDutyUiState(
                    dateIso = date,
                    register = reg,
                    allocations = allocs,
                    overtimeEntries = ots,
                    overlapWarnings = warnings,
                    summary = DutyRepository.computeSummary(allocs, ots, warnings),
                    isLoading = false,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ActiveDutyUiState())

    init {
        viewModelScope.launch {
            try {
                repository.ensureDefaultEmployeesSeeded()
            } catch (e: Exception) {
                _messages.emit("Database error: ${e.message ?: "could not load employees"}")
            }
        }
    }

    fun attachCloudRepository(repo: FirestoreDutyRepository) {
        if (cloudRepository === repo) return
        cloudRepository = repo
        syncAllToCloud(showSuccessToast = false)
    }

    fun syncAllToCloud(showSuccessToast: Boolean = true) {
        val cloud = cloudRepository ?: return
        viewModelScope.launch {
            _syncStatus.value = _syncStatus.value.copy(
                state = SyncState.SYNCING,
                message = "Syncing to Firestore…",
            )
            try {
                repository.ensureDefaultEmployeesSeeded()
                val allEmployees = repository.getAllEmployeesOnce()
                val allRegs = repository.getAllRegistersOnce()
                val allAllocs = repository.getAllAllocationsOnce()
                val allOts = repository.getAllOvertimeOnce()

                val result = cloud.syncAllLocalDataToCloud(allEmployees, allRegs, allAllocs, allOts)
                result.fold(
                    onSuccess = { syncedDates ->
                        val now = System.currentTimeMillis()
                        _syncStatus.value = SyncStatusUi(
                            state = SyncState.SYNCED,
                            message = "Cloud synced (${allEmployees.count { it.isActive }} staff, $syncedDates dates)",
                            lastSyncedEpochMs = now,
                        )
                        if (showSuccessToast) {
                            _messages.emit("Synced to cloud ($syncedDates registers)")
                        }
                    },
                    onFailure = { err ->
                        val msg = unwrapFirestoreMessage(err, "Cloud sync failed")
                        _syncStatus.value = _syncStatus.value.copy(
                            state = SyncState.ERROR,
                            message = msg,
                        )
                        if (showSuccessToast) {
                            _messages.emit("Saved locally. Cloud sync failed: $msg")
                        }
                    },
                )
            } catch (e: Exception) {
                val msg = unwrapFirestoreMessage(e, "Cloud sync failed")
                _syncStatus.value = _syncStatus.value.copy(state = SyncState.ERROR, message = msg)
                if (showSuccessToast) {
                    _messages.emit("Saved locally. Cloud sync failed: $msg")
                }
            }
        }
    }

    private suspend fun pushDateToCloudSilently(dateIso: String): Boolean {
        val cloud = cloudRepository ?: return false
        _syncStatus.value = _syncStatus.value.copy(state = SyncState.SYNCING, message = "Syncing $dateIso…")
        val reg = repository.getRegisterOnce(dateIso) ?: return false
        val allocs = repository.getAllocationsForDateOnce(dateIso)
        val ots = repository.getOvertimeForDateOnce(dateIso)
        val empMap = repository.getAllEmployeesOnce().associateBy { it.id }
        val result = cloud.syncRegisterBundleToCloud(reg, allocs, ots, empMap)
        return result.fold(
            onSuccess = {
                _syncStatus.value = SyncStatusUi(
                    state = SyncState.SYNCED,
                    message = "Synced ${DutyTimeUtils.formatShortDisplayDate(dateIso)}",
                    lastSyncedEpochMs = System.currentTimeMillis(),
                )
                true
            },
            onFailure = { err ->
                _syncStatus.value = _syncStatus.value.copy(
                    state = SyncState.ERROR,
                    message = unwrapFirestoreMessage(err, "Cloud sync pending"),
                )
                false
            },
        )
    }

    private suspend fun pushEmployeesToCloudSilently() {
        val cloud = cloudRepository ?: return
        _syncStatus.value = _syncStatus.value.copy(state = SyncState.SYNCING, message = "Syncing staff…")
        val result = cloud.syncEmployeesToCloud(repository.getAllEmployeesOnce())
        result.fold(
            onSuccess = {
                _syncStatus.value = SyncStatusUi(
                    state = SyncState.SYNCED,
                    message = "Staff synced to cloud",
                    lastSyncedEpochMs = System.currentTimeMillis(),
                )
            },
            onFailure = { err ->
                _syncStatus.value = _syncStatus.value.copy(
                    state = SyncState.ERROR,
                    message = unwrapFirestoreMessage(err, "Staff sync failed"),
                )
            },
        )
    }

    fun refreshTodayDateIfChanged() {
        val actualToday = DutyTimeUtils.todayIso()
        if (actualToday != _todayIso.value) {
            _todayIso.value = actualToday
        }
    }

    fun navigateTo(screen: AppScreen) {
        val stack = _backStack.value
        if (stack.lastOrNull() == screen) return
        _backStack.value = stack + screen
    }

    fun navigateBack() {
        val stack = _backStack.value
        if (stack.size > 1) {
            _backStack.value = stack.dropLast(1)
        }
    }

    fun createOrOpenTodayDuty() {
        val date = DutyTimeUtils.todayIso()
        _todayIso.value = date
        _selectedDateIso.value = date
        viewModelScope.launch {
            try {
                repository.ensureRegisterForDate(date)
                navigateTo(AppScreen.DutyAllocation)
            } catch (e: Exception) {
                _messages.emit("Could not open today's duty: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun viewTodayDuty() {
        val date = DutyTimeUtils.todayIso()
        _todayIso.value = date
        _selectedDateIso.value = date
        viewModelScope.launch {
            try {
                repository.ensureRegisterForDate(date)
                navigateTo(AppScreen.DutyPreview)
            } catch (e: Exception) {
                _messages.emit("Could not load today's duty: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun openRecordForDate(dateIso: String, forEditing: Boolean = false) {
        _selectedDateIso.value = dateIso
        viewModelScope.launch {
            try {
                repository.ensureRegisterForDate(dateIso)
                navigateTo(if (forEditing) AppScreen.DutyAllocation else AppScreen.DutyPreview)
            } catch (e: Exception) {
                _messages.emit("Could not open date: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun openDutyAllocationForCurrentDate() {
        viewModelScope.launch {
            try {
                repository.ensureRegisterForDate(_selectedDateIso.value)
                navigateTo(AppScreen.DutyAllocation)
            } catch (e: Exception) {
                _messages.emit("Could not open editor: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun openOvertimeForCurrentDate() {
        viewModelScope.launch {
            try {
                repository.ensureRegisterForDate(_selectedDateIso.value)
                navigateTo(AppScreen.Overtime)
            } catch (e: Exception) {
                _messages.emit("Could not open OT screen: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun openPreviewForCurrentDate() {
        viewModelScope.launch {
            try {
                repository.ensureRegisterForDate(_selectedDateIso.value)
                navigateTo(AppScreen.DutyPreview)
            } catch (e: Exception) {
                _messages.emit("Could not open preview: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun saveCurrentDraft() {
        val dateIso = _selectedDateIso.value
        viewModelScope.launch {
            try {
                repository.saveDraft(dateIso)
                val synced = pushDateToCloudSilently(dateIso)
                val summary = activeDutyState.value.summary
                val syncSuffix = when {
                    cloudRepository == null -> ""
                    synced -> " • Synced"
                    else -> " • Saved locally (sync pending)"
                }
                _messages.emit(
                    "Draft saved for ${DutyTimeUtils.formatShortDisplayDate(dateIso)} (${summary.assignedCount}/${summary.totalEmployees} assigned)$syncSuffix",
                )
            } catch (e: Exception) {
                _messages.emit("Could not save draft: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun setEmployeeShift(allocation: DutyAllocationEntity, shift: ShiftType) {
        viewModelScope.launch {
            try {
                repository.updateAllocationShift(allocation, shift)
            } catch (e: Exception) {
                _messages.emit("Could not update shift: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun setEmployeeLocation(allocation: DutyAllocationEntity, location: String) {
        viewModelScope.launch {
            try {
                repository.updateAllocationLocation(allocation, location)
            } catch (e: Exception) {
                _messages.emit("Could not update location: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun copyFromPreviousDay() {
        val targetDate = _selectedDateIso.value
        viewModelScope.launch {
            try {
                val copiedFrom = repository.copyPreviousDayInto(targetDate)
                if (copiedFrom != null) {
                    _messages.emit("Copied shifts from ${DutyTimeUtils.formatShortDisplayDate(copiedFrom)}")
                } else {
                    _messages.emit("No previous day record found to copy")
                }
            } catch (e: Exception) {
                _messages.emit("Could not copy previous day: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun addOvertime(
        employee: EmployeeEntity,
        startMinutes: Int,
        endMinutes: Int,
        location: String,
        notes: String = "",
    ) {
        val dateIso = _selectedDateIso.value
        viewModelScope.launch {
            try {
                repository.addOvertimeEntry(dateIso, employee, startMinutes, endMinutes, location, notes)
                _messages.emit("OT duty added for ${employee.name}")
            } catch (e: Exception) {
                _messages.emit("Could not save OT: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun updateOvertime(
        existing: OvertimeEntryEntity,
        employee: EmployeeEntity,
        startMinutes: Int,
        endMinutes: Int,
        location: String,
        notes: String = "",
    ) {
        viewModelScope.launch {
            try {
                repository.updateOvertimeEntry(existing, employee, startMinutes, endMinutes, location, notes)
                _messages.emit("OT duty updated for ${employee.name}")
            } catch (e: Exception) {
                _messages.emit("Could not update OT: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun deleteOvertime(entry: OvertimeEntryEntity) {
        viewModelScope.launch {
            try {
                repository.deleteOvertimeEntry(entry)
                _messages.emit("OT duty removed")
            } catch (e: Exception) {
                _messages.emit("Could not remove OT: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun updateEmployee(employee: EmployeeEntity) {
        viewModelScope.launch {
            try {
                repository.updateEmployee(employee, activeDateIsoForDraftSync = _selectedDateIso.value)
                pushEmployeesToCloudSilently()
                _messages.emit("Updated ${employee.name}")
            } catch (e: Exception) {
                _messages.emit("Could not update employee: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun addEmployee(serialNumber: Int, name: String, designation: String) {
        viewModelScope.launch {
            try {
                repository.addEmployee(serialNumber, name, designation, activeDateIsoForDraftSync = _selectedDateIso.value)
                pushEmployeesToCloudSilently()
                _messages.emit("Added $name")
            } catch (e: Exception) {
                _messages.emit("Could not add employee: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun deleteEmployee(employee: EmployeeEntity) {
        viewModelScope.launch {
            try {
                repository.deleteEmployee(employee, activeDateIsoForDraftSync = _selectedDateIso.value)
                pushEmployeesToCloudSilently()
                _messages.emit("Deleted ${employee.name}")
            } catch (e: Exception) {
                _messages.emit("Could not delete employee: ${e.message ?: "unknown error"}")
            }
        }
    }

    fun linkEmployeeAccount(employee: EmployeeEntity, uid: String, email: String) {
        val cloud = cloudRepository
        if (cloud == null) {
            viewModelScope.launch { _messages.emit("Sign in as Admin to link cloud accounts") }
            return
        }
        viewModelScope.launch {
            _syncStatus.value = _syncStatus.value.copy(state = SyncState.SYNCING, message = "Linking ${employee.resolvedCode}…")
            cloud.linkEmployeeToUid(employee, uid, email).fold(
                onSuccess = {
                    repository.updateEmployeeLink(employee.id, uid, email)
                    _syncStatus.value = SyncStatusUi(
                        state = SyncState.SYNCED,
                        message = "Linked ${employee.resolvedCode}",
                        lastSyncedEpochMs = System.currentTimeMillis(),
                    )
                    _messages.emit("Linked ${employee.name} (${employee.resolvedCode}) to $email")
                },
                onFailure = { err ->
                    val msg = unwrapFirestoreMessage(err, "Could not link account")
                    _syncStatus.value = _syncStatus.value.copy(state = SyncState.ERROR, message = msg)
                    _messages.emit("Link failed: $msg")
                },
            )
        }
    }

    fun unlinkEmployeeAccount(employee: EmployeeEntity) {
        val cloud = cloudRepository
        if (cloud == null) {
            viewModelScope.launch { _messages.emit("Sign in as Admin to unlink cloud accounts") }
            return
        }
        viewModelScope.launch {
            _syncStatus.value = _syncStatus.value.copy(state = SyncState.SYNCING, message = "Unlinking ${employee.resolvedCode}…")
            cloud.unlinkEmployeeAccount(employee).fold(
                onSuccess = {
                    repository.updateEmployeeLink(employee.id, null, null)
                    _syncStatus.value = SyncStatusUi(
                        state = SyncState.SYNCED,
                        message = "Unlinked ${employee.resolvedCode}",
                        lastSyncedEpochMs = System.currentTimeMillis(),
                    )
                    _messages.emit("Unlinked Google account from ${employee.name}")
                },
                onFailure = { err ->
                    val msg = unwrapFirestoreMessage(err, "Could not unlink account")
                    _syncStatus.value = _syncStatus.value.copy(state = SyncState.ERROR, message = msg)
                    _messages.emit("Unlink failed: $msg")
                },
            )
        }
    }

    fun publishAndShareOnWhatsApp(context: Context, onPublished: (() -> Unit)? = null) {
        val state = activeDutyState.value
        if (state.summary.hasWarnings) {
            viewModelScope.launch {
                _messages.emit("Fix pending shifts, locations, or OT overlaps before publishing")
            }
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.publishRegister(state.dateIso)
                val synced = pushDateToCloudSilently(state.dateIso)
                val updatedReg = state.register?.copy(
                    status = RegisterStatus.PUBLISHED.code,
                    publishedAt = System.currentTimeMillis(),
                ) ?: DutyRegisterEntity(
                    dateIso = state.dateIso,
                    status = RegisterStatus.PUBLISHED.code,
                    createdAt = System.currentTimeMillis(),
                    updatedAt = System.currentTimeMillis(),
                    publishedAt = System.currentTimeMillis(),
                )
                val pdfFile = generatePdfFile(context, state.dateIso, updatedReg, state)
                val cloudNote = when {
                    cloudRepository == null -> ""
                    synced -> " & synced to employees"
                    else -> " (saved locally; cloud sync pending)"
                }
                _messages.emit("Published$cloudNote • ${pdfFile.name}")
                onPublished?.invoke()
                DutyShareUtils.shareOnWhatsApp(context, pdfFile, state.dateIso, state.summary)
            } catch (e: Exception) {
                _messages.emit("Could not create PDF: ${e.message ?: "unknown error"}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun shareExistingOnWhatsApp(context: Context) {
        val state = activeDutyState.value
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val pdfFile = generatePdfFile(context, state.dateIso, state.register, state)
                DutyShareUtils.shareOnWhatsApp(context, pdfFile, state.dateIso, state.summary)
            } catch (e: Exception) {
                _messages.emit("Could not share PDF: ${e.message ?: "unknown error"}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun sharePdfGeneric(context: Context) {
        val state = activeDutyState.value
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val pdfFile = generatePdfFile(context, state.dateIso, state.register, state)
                DutyShareUtils.sharePdfGeneric(context, pdfFile, state.dateIso, state.summary)
            } catch (e: Exception) {
                _messages.emit("Could not share PDF: ${e.message ?: "unknown error"}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun openPdfPreview(context: Context) {
        val state = activeDutyState.value
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val pdfFile = generatePdfFile(context, state.dateIso, state.register, state)
                _messages.emit("Generated PDF: ${pdfFile.name}")
                DutyShareUtils.openPdf(context, pdfFile)
            } catch (e: Exception) {
                _messages.emit("Could not generate PDF: ${e.message ?: "unknown error"}")
            } finally {
                _isBusy.value = false
            }
        }
    }

    private suspend fun generatePdfFile(
        context: Context,
        dateIso: String,
        register: DutyRegisterEntity?,
        state: ActiveDutyUiState,
    ): File = withContext(Dispatchers.IO) {
        DutyPdfGenerator.generateDutyPdf(
            context = context,
            dateIso = dateIso,
            register = register,
            allocations = state.allocations,
            overtimeEntries = state.overtimeEntries,
            summary = state.summary,
        )
    }
}
