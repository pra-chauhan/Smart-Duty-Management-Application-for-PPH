package com.example.ui.auth

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.cloud.FirestoreDutyRepository
import com.example.data.cloud.OperationType
import com.example.data.cloud.ResolvedUserRole
import com.example.data.cloud.UserRole
import com.example.data.cloud.handleFirestoreError
import com.example.data.cloud.unwrapFirestoreMessage
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

private const val ROLE_TAG = "RoleRouterVM"

class RoleRouterViewModel(
    private val repository: FirestoreDutyRepository,
    private val user: FirebaseUser,
) : ViewModel() {

    private val _roleState = MutableStateFlow<ResolvedUserRole>(ResolvedUserRole.Loading)
    val roleState: StateFlow<ResolvedUserRole> = _roleState.asStateFlow()

    private var observeJob: Job? = null

    init {
        resolveRole()
    }

    fun resolveRole() {
        observeJob?.cancel()
        _roleState.value = ResolvedUserRole.Loading
        val uid = user.uid
        val email = user.email.orEmpty()
        val displayName = user.displayName?.ifBlank { email.substringBefore("@") } ?: "User"

        observeJob = viewModelScope.launch {
            val isBootstrapAdmin = FirestoreDutyRepository.isBootstrappedAdminUser(user)
            if (isBootstrapAdmin) {
                repository.ensureBootstrappedAdminRecord(user)
                    .onFailure { err ->
                        Log.w(ROLE_TAG, "Admin bootstrap warning: ${err.message}")
                    }
            }

            repository.observeUserAccount(uid)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val rootError = fsError ?: error
                    handleFirestoreError(rootError, OperationType.GET, "users/$uid")
                    if (isBootstrapAdmin) {
                        _roleState.value = ResolvedUserRole.Admin(
                            uid = uid,
                            email = email,
                            displayName = displayName,
                        )
                    } else {
                        _roleState.value = ResolvedUserRole.Error(
                            unwrapFirestoreMessage(rootError, "Could not verify your account role."),
                        )
                    }
                }
                .collect { account ->
                    _roleState.value = when {
                        isBootstrapAdmin -> ResolvedUserRole.Admin(
                            uid = uid,
                            email = email,
                            displayName = account?.displayName?.ifBlank { displayName } ?: displayName,
                        )
                        account?.resolvedRole == UserRole.ADMIN -> ResolvedUserRole.Admin(
                            uid = uid,
                            email = account.email.ifBlank { email },
                            displayName = account.displayName.ifBlank { displayName },
                        )
                        account?.resolvedRole == UserRole.EMPLOYEE && !account.employeeId.isNullOrBlank() ->
                            ResolvedUserRole.Employee(
                                uid = uid,
                                email = account.email.ifBlank { email },
                                displayName = account.displayName.ifBlank { displayName },
                                employeeId = account.employeeId,
                            )
                        else -> ResolvedUserRole.Unassigned(
                            uid = uid,
                            email = email,
                            displayName = displayName,
                        )
                    }
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        observeJob?.cancel()
    }
}
