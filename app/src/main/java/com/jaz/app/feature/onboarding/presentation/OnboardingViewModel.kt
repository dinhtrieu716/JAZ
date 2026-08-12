package com.jaz.app.feature.onboarding.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.auth.domain.model.EducationLevel
import com.jaz.app.feature.onboarding.domain.usecase.SaveEducationLevelUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class OnboardingUiState(
    val selectedLevel: EducationLevel? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val saveEducationLevelUseCase: SaveEducationLevelUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun selectLevel(level: EducationLevel) {
        _uiState.update { it.copy(selectedLevel = level, error = null) }
    }

    fun confirm(onSuccess: () -> Unit) {
        val level = _uiState.value.selectedLevel
        if (level == null) {
            _uiState.update { it.copy(error = "Vui lòng chọn trình độ học vấn") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            when (val result = saveEducationLevelUseCase(level)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    onSuccess()
                }
                is Resource.Error -> {
                    _uiState.update { it.copy(isLoading = false, error = result.message) }
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}
