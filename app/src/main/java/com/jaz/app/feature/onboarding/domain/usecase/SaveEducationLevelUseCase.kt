package com.jaz.app.feature.onboarding.domain.usecase

import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.auth.domain.model.EducationLevel
import com.jaz.app.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject

class SaveEducationLevelUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(level: EducationLevel): Resource<Unit> {
        return repository.saveEducationLevel(level)
    }
}
