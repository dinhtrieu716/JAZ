package com.jaz.app.feature.onboarding.domain.usecase

import com.jaz.app.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject

class CheckOnboardingUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(): Boolean = repository.isOnboardingCompleted()
}
