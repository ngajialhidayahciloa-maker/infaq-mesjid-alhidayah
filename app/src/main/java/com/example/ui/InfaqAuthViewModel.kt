package com.example.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.PinPreferencesRepository
import com.example.data.remote.MasjidWorkspace
import com.example.model.MosqueRole
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PinEntryUiState(
    val role: MosqueRole = MosqueRole.SEKRETARIS,
    val enteredPin: String = "",
    val isError: Boolean = false,
    val shakeTrigger: Int = 0,
    val isUsingDefaultPin: Boolean = true,
    val isVerifying: Boolean = false
)

sealed interface AuthNavigationEvent {
    data class NavigateToWorkspace(val role: MosqueRole) : AuthNavigationEvent
}

class InfaqAuthViewModel(
    private val repository: PinPreferencesRepository,
    private val workspaceFlow: Flow<MasjidWorkspace?> = flowOf(null)
) : ViewModel() {

    private val _pinEntryState = MutableStateFlow(PinEntryUiState())
    val pinEntryState: StateFlow<PinEntryUiState> = _pinEntryState.asStateFlow()

    private val _navigationEvents = MutableSharedFlow<AuthNavigationEvent>()
    val navigationEvents: SharedFlow<AuthNavigationEvent> = _navigationEvents.asSharedFlow()

    private var defaultPinObserverJob: Job? = null

    fun preparePinEntry(role: MosqueRole) {
        _pinEntryState.value = PinEntryUiState(
            role = role,
            enteredPin = "",
            isError = false,
            shakeTrigger = 0,
            isUsingDefaultPin = true,
            isVerifying = false
        )
        defaultPinObserverJob?.cancel()
        defaultPinObserverJob = viewModelScope.launch {
            workspaceFlow.collect { workspace ->
                val isDefault = if (workspace != null) {
                    workspace.resolvePinForRole(role) == role.defaultPin
                } else {
                    repository.isUsingDefaultPin(role).first()
                }
                _pinEntryState.update { it.copy(isUsingDefaultPin = isDefault) }
            }
        }
    }

    fun onDigitPressed(digit: Char) {
        val current = _pinEntryState.value
        if (current.isVerifying || current.enteredPin.length >= PIN_LENGTH) return

        val updatedPin = current.enteredPin + digit
        _pinEntryState.update {
            it.copy(
                enteredPin = updatedPin,
                isError = false
            )
        }

        if (updatedPin.length == PIN_LENGTH) {
            verifyPin(current.role, updatedPin)
        }
    }

    fun onBackspacePressed() {
        val current = _pinEntryState.value
        if (current.isVerifying || current.enteredPin.isEmpty()) return
        _pinEntryState.update {
            it.copy(
                enteredPin = it.enteredPin.dropLast(1),
                isError = false
            )
        }
    }

    fun onClearPinPressed() {
        if (_pinEntryState.value.isVerifying) return
        _pinEntryState.update {
            it.copy(
                enteredPin = "",
                isError = false
            )
        }
    }

    private fun verifyPin(role: MosqueRole, pin: String) {
        viewModelScope.launch {
            _pinEntryState.update { it.copy(isVerifying = true) }
            val workspace = workspaceFlow.first()
            val isValid = if (workspace != null) {
                workspace.resolvePinForRole(role) == pin
            } else {
                repository.verifyPin(role, pin)
            }
            if (isValid) {
                _pinEntryState.update {
                    it.copy(
                        enteredPin = "",
                        isError = false,
                        isVerifying = false
                    )
                }
                _navigationEvents.emit(AuthNavigationEvent.NavigateToWorkspace(role))
            } else {
                _pinEntryState.update {
                    it.copy(
                        isError = true,
                        shakeTrigger = it.shakeTrigger + 1,
                        isVerifying = false
                    )
                }
                delay(450)
                _pinEntryState.update { state ->
                    if (state.isError) state.copy(enteredPin = "") else state
                }
            }
        }
    }

    companion object {
        const val PIN_LENGTH = 4

        fun provideFactory(
            repository: PinPreferencesRepository,
            workspaceFlow: Flow<MasjidWorkspace?> = flowOf(null)
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return InfaqAuthViewModel(repository, workspaceFlow) as T
                }
            }
    }
}
