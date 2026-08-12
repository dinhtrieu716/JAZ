package com.jaz.app.feature.learning.domain.usecase

import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.learning.domain.model.Progress
import com.jaz.app.feature.learning.domain.repository.LearningRepository
import javax.inject.Inject

class SaveProgressUseCase @Inject constructor(
    private val repository: LearningRepository
) {
    suspend operator fun invoke(progress: Progress): Resource<Progress> {
        if (progress.completedPercent !in 0..100) {
            return Resource.Error("Phần trăm hoàn thành không hợp lệ")
        }
        return repository.saveProgress(progress)
    }
}
