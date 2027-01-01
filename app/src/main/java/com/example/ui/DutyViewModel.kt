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

    private val _backStack = MutableStateFlow<List<AppScreen>>(listOf(AppScreen.Home))
    val currentScreen: StateFlow<AppScreen> = _backStack
        .combine(_backStack) { stack, _ -> stack.lastOrNull() ?: AppScreen.Home }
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
            repository.ensureDefaultEmployeesSeeded()
        }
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

    fun navigateHome() {
        _backStack.value = listOf(AppScreen.Home)
    }

    fun createOrOpenTodayDuty() {
        val date = DutyTimeUtils.todayIso()
        _todayIso.value = date
        _selectedDateIso.value = date
        viewModelScope.launch {
            repository.ensureRegisterForDate(date)
            navigateTo(AppScreen.DutyAllocation)
        }
    }

    fun viewTodayDuty() {
        val date = DutyTimeUtils.todayIso()
        _todayIso.value = date
        _selectedDateIso.value = date
        viewModelScope.launch {
            repository.ensureRegisterForDate(date)
            navigateTo(AppScreen.DutyPreview)
        }
    }

    fun openRecordForDate(dateIso: String, forEditing: Boolean = false) {
        _selectedDateIso.value = dateIso
        viewModelScope.launch {
            repository.ensureRegisterForDate(dateIso)
            navigateTo(if (forEditing) AppScreen.DutyAllocation else AppScreen.DutyPreview)
        }
    }

    fun openDutyAllocationForCurrentDate() {
        viewModelScope.launch {
            repository.ensureRegisterForDate(_selectedDateIso.value)
            navigateTo(AppScreen.DutyAllocation)
        }
    }

    fun openOvertimeForCurrentDate() {
        viewModelScope.launch {
            repository.ensureRegisterForDate(_selectedDateIso.value)
            navigateTo(AppScreen.Overtime)
        }
    }

    fun openPreviewForCurrentDate() {
        viewModelScope.launch {
            repository.ensureRegisterForDate(_selectedDateIso.value)
            navigateTo(AppScreen.DutyPreview)
        }
    }

    fun setEmployeeShift(allocation: DutyAllocationEntity, shift: ShiftType) {
        viewModelScope.launch {
            repository.updateAllocationShift(allocation, shift)
        }
    }

    fun setEmployeeLocation(allocation: DutyAllocationEntity, location: String) {
        viewModelScope.launch {
            repository.updateAllocationLocation(allocation, location)
        }
    }

    fun copyFromPreviousDay() {
        val targetDate = _selectedDateIso.value
        viewModelScope.launch {
            val copiedFrom = repository.copyPreviousDayInto(targetDate)
            if (copiedFrom != null) {
                _messages.emit("Copied shifts from ${DutyTimeUtils.formatShortDisplayDate(copiedFrom)}")
            } else {
                _messages.emit("No previous day record found to copy")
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
            repository.addOvertimeEntry(dateIso, employee, startMinutes, endMinutes, location, notes)
            _messages.emit("OT duty added for ${employee.name}")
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
            repository.updateOvertimeEntry(existing, employee, startMinutes, endMinutes, location, notes)
            _messages.emit("OT duty updated for ${employee.name}")
        }
    }

    fun deleteOvertime(entry: OvertimeEntryEntity) {
        viewModelScope.launch {
            repository.deleteOvertimeEntry(entry)
            _messages.emit("OT duty removed")
        }
    }

    fun updateEmployee(employee: EmployeeEntity) {
        viewModelScope.launch {
            repository.updateEmployee(employee, activeDateIsoForDraftSync = _selectedDateIso.value)
            _messages.emit("Updated ${employee.name}")
        }
    }

    fun addEmployee(serialNumber: Int, name: String, designation: String) {
        viewModelScope.launch {
            repository.addEmployee(serialNumber, name, designation, activeDateIsoForDraftSync = _selectedDateIso.value)
            _messages.emit("Added $name")
        }
    }

    fun publishAndShareOnWhatsApp(context: Context, onPublished: (() -> Unit)? = null) {
        val state = activeDutyState.value
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.publishRegister(state.dateIso)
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
                DutyShareUtils.openPdf(context, pdfFile)
            } catch (e: Exception) {
                _messages.emit("Could not open PDF: ${e.message ?: "unknown error"}")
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
