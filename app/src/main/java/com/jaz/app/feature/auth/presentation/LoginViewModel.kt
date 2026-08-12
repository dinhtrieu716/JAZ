package com.jaz.app.feature.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.auth.domain.repository.AuthRepository
import com.jaz.app.feature.auth.domain.usecase.SignInUseCase
import com.jaz.app.feature.onboarding.domain.usecase.CheckOnboardingUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val needsMfaChallenge: Boolean = false,
    val mfaFactorId: String? = null,
    val mfaTotpInput: String = "",
    val mfaError: String? = null,
    val isMfaVerifying: Boolean = false
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val signInUseCase: SignInUseCase,
    private val checkOnboardingUseCase: CheckOnboardingUseCase,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onEmailChange(email: String) {
        _uiState.update { it.copy(email = email, error = null) }
    }

    fun onPasswordChange(password: String) {
        _uiState.update { it.copy(password = password, error = null) }
    }

    /** [onSuccess] nhận `true` nếu cần onboarding, `false` nếu đi thẳng vào Home. */
    fun signIn(onSuccess: (needsOnboarding: Boolean) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val result = signInUseCase(_uiState.value.email, _uiState.value.password)) {
                is Resource.Success -> {
                    val needsMfa = authRepository.needsMfaChallenge()
                    if (needsMfa) {
                        val factors = authRepository.getMfaFactors()
                        val factorId = (factors as? Resource.Success)?.data?.firstOrNull { it.isVerified }?.id
                        _uiState.update { it.copy(isLoading = false, needsMfaChallenge = true, mfaFactorId = factorId) }
                    } else {
                        val needsOnboarding = !checkOnboardingUseCase()
                        _uiState.update { it.copy(isLoading = false) }
                        onSuccess(needsOnboarding)
                    }
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isLoading = false, error = result.message) }
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun onMfaTotpChange(code: String) {
        if (code.length <= 6) {
            _uiState.update { it.copy(mfaTotpInput = code, mfaError = null) }
        }
    }

    fun submitMfaChallenge(onSuccess: (needsOnboarding: Boolean) -> Unit) {
        val state = _uiState.value
        val factorId = state.mfaFactorId ?: return
        if (state.mfaTotpInput.length != 6 || state.isMfaVerifying) return

        viewModelScope.launch {
            _uiState.update { it.copy(isMfaVerifying = true, mfaError = null) }
            when (val result = authRepository.verifyMfaChallenge(factorId, state.mfaTotpInput)) {
                is Resource.Success -> {
                    val needsOnboarding = !checkOnboardingUseCase()
                    _uiState.update { it.copy(isMfaVerifying = false, needsMfaChallenge = false) }
                    onSuccess(needsOnboarding)
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isMfaVerifying = false, mfaError = result.message) }
                }
                else -> Unit
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}
