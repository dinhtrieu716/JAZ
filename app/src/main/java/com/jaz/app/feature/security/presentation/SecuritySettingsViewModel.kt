package com.jaz.app.feature.security.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.auth.domain.model.MfaEnrollResult
import com.jaz.app.feature.auth.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class TotpStatus { NONE, LOADING, ENROLLING, ACTIVE }

data class SecurityUiState(
    val totpStatus: TotpStatus = TotpStatus.LOADING,
    val enrollResult: MfaEnrollResult? = null,
    val verifyInput: String = "",
    val activeFactorId: String? = null,
    val isVerifying: Boolean = false,
    val isUnenrolling: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null
)

@HiltViewModel
class SecuritySettingsViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SecurityUiState())
    val uiState: StateFlow<SecurityUiState> = _uiState.asStateFlow()

    init {
        checkStatus()
    }

    fun checkStatus() {
        viewModelScope.launch {
            _uiState.update { it.copy(totpStatus = TotpStatus.LOADING, error = null) }
            when (val result = authRepository.getMfaFactors()) {
                is Resource.Success -> {
                    val verified = result.data?.firstOrNull { it.isVerified }
                    if (verified != null) {
                        _uiState.update { it.copy(totpStatus = TotpStatus.ACTIVE, activeFactorId = verified.id) }
                    } else {
                        _uiState.update { it.copy(totpStatus = TotpStatus.NONE, activeFactorId = null) }
                    }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(totpStatus = TotpStatus.NONE, error = result.message) }
                }
                else -> Unit
            }
        }
    }

    fun startEnroll() {
        viewModelScope.launch {
            _uiState.update { it.copy(totpStatus = TotpStatus.LOADING, error = null) }
            when (val result = authRepository.enrollMfa()) {
                is Resource.Success -> {
                    _uiState.update { it.copy(totpStatus = TotpStatus.ENROLLING, enrollResult = result.data) }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(totpStatus = TotpStatus.NONE, error = result.message) }
                }
                else -> Unit
            }
        }
    }

    fun onVerifyInputChange(code: String) {
        if (code.length <= 6) {
            _uiState.update { it.copy(verifyInput = code, error = null) }
        }
    }

    fun verifyEnrollment() {
        val state = _uiState.value
        val factorId = state.enrollResult?.factorId ?: return
        if (state.verifyInput.length != 6 || state.isVerifying) return

        viewModelScope.launch {
            _uiState.update { it.copy(isVerifying = true, error = null) }
            when (val result = authRepository.verifyMfaEnrollment(factorId, state.verifyInput)) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            isVerifying = false,
                            totpStatus = TotpStatus.ACTIVE,
                            activeFactorId = factorId,
                            enrollResult = null,
                            verifyInput = "",
                            successMessage = "Bật xác thực 2 yếu tố thành công!"
                        )
                    }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isVerifying = false, error = result.message) }
                }
                else -> Unit
            }
        }
    }

    fun unenroll() {
        val factorId = _uiState.value.activeFactorId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isUnenrolling = true, error = null) }
            when (val result = authRepository.unenrollMfa(factorId)) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(
                            isUnenrolling = false,
                            totpStatus = TotpStatus.NONE,
                            activeFactorId = null,
                            successMessage = "Đã tắt xác thực 2 yếu tố."
                        )
                    }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isUnenrolling = false, error = result.message) }
                }
                else -> Unit
            }
        }
    }

    fun cancelEnroll() {
        _uiState.update { it.copy(totpStatus = TotpStatus.NONE, enrollResult = null, verifyInput = "", error = null) }
    }

    fun clearError() = _uiState.update { it.copy(error = null) }
    fun clearSuccess() = _uiState.update { it.copy(successMessage = null) }
}
