package com.jaz.app.feature.learning.domain.repository

import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.learning.domain.model.LearningContent
import com.jaz.app.feature.learning.domain.model.Progress

interface LearningRepository {
    suspend fun getLearningContents(subject: String? = null): Resource<List<LearningContent>>
    suspend fun getLearningContentById(id: String): Resource<LearningContent>
    suspend fun getUserProgress(userId: String): Resource<List<Progress>>
    suspend fun saveProgress(progress: Progress): Resource<Progress>
}
