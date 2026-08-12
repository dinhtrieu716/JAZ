package com.jaz.app.feature.profile.presentation

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.auth.domain.repository.AuthRepository
import com.jaz.app.feature.auth.domain.usecase.SignOutUseCase
import com.jaz.app.feature.gamification.domain.model.GamificationStats
import com.jaz.app.feature.gamification.domain.model.LeaderboardResult
import com.jaz.app.feature.gamification.domain.repository.GamificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val displayName: String = "",
    val email: String = "",
    val avatarUrl: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val gamificationStats: GamificationStats? = null,
    val leaderboard: LeaderboardResult? = null,
    val isLoadingGamification: Boolean = false,
    val gamificationError: String? = null,
    val currentLocale: String = readCurrentLocale()
)

private fun readCurrentLocale(): String {
    val locales = AppCompatDelegate.getApplicationLocales()
    return if (!locales.isEmpty && locales[0]?.language == "en") "en" else "vi"
}

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val signOutUseCase: SignOutUseCase,
    private val authRepository: AuthRepository,
    private val gamificationRepository: GamificationRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        loadProfile()
    }

    fun loadProfile() {
        viewModelScope.launch {
            val user = authRepository.getCurrentUser().first()
            _uiState.update {
                it.copy(
                    displayName = user?.displayName.orEmpty(),
                    email = user?.email.orEmpty(),
                    avatarUrl = user?.avatarUrl.orEmpty()
                )
            }
            if (user != null) loadGamification(user.id)
        }
    }

    private fun loadGamification(userId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingGamification = true, gamificationError = null) }
            val statsResult = gamificationRepository.getStats(userId)
            val leaderboardResult = gamificationRepository.getLeaderboard(userId)
            val firstError = (statsResult as? Resource.Error)?.message
                ?: (leaderboardResult as? Resource.Error)?.message
            _uiState.update {
                it.copy(
                    isLoadingGamification = false,
                    gamificationStats = (statsResult as? Resource.Success)?.data ?: it.gamificationStats,
                    leaderboard = (leaderboardResult as? Resource.Success)?.data ?: it.leaderboard,
                    gamificationError = firstError
                )
            }
        }
    }

    fun saveLanguage(locale: String) {
        _uiState.update { it.copy(currentLocale = locale) }
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(locale))
    }

    fun signOut(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val result = signOutUseCase()) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    onSignedOut()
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
