package com.jaz.app.feature.chat.domain.model

import android.net.Uri
import androidx.annotation.StringRes
import com.jaz.app.R

enum class ExplanationStyle(val label: String, @StringRes val labelRes: Int) {
    SHORT("Short", R.string.style_short),
    DETAILED("Detailed", R.string.style_detailed),
    STEP_BY_STEP("Step-by-step", R.string.style_step_by_step)
}

enum class Subject(val label: String, @StringRes val labelRes: Int) {
    MATHEMATICS("Mathematics", R.string.subject_mathematics),
    ENGLISH("English", R.string.subject_english),
    HISTORY("History", R.string.subject_history)
}

enum class EducationLevel(val label: String, @StringRes val labelRes: Int) {
    ELEMENTARY("Elementary", R.string.edu_level_elementary),
    MIDDLE_SCHOOL("Middle School", R.string.edu_level_middle_school),
    HIGH_SCHOOL("High School", R.string.edu_level_high_school),
    UNIVERSITY("University", R.string.edu_level_university)
}

data class AiQuestion(
    val text: String,
    val imageUri: Uri? = null,
    val subject: Subject = Subject.MATHEMATICS,
    val educationLevel: EducationLevel = EducationLevel.HIGH_SCHOOL,
    val explanationStyle: ExplanationStyle = ExplanationStyle.DETAILED
)
