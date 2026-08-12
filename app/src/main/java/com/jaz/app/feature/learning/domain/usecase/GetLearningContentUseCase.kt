package com.jaz.app.feature.learning.domain.usecase

import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.learning.domain.model.LearningContent
import com.jaz.app.feature.learning.domain.repository.LearningRepository
import javax.inject.Inject

class GetLearningContentUseCase @Inject constructor(
    private val repository: LearningRepository
) {
    suspend operator fun invoke(subject: String? = null): Resource<List<LearningContent>> =
        repository.getLearningContents(subject)
}
