package com.jaz.app.feature.auth.domain.model

import androidx.annotation.StringRes
import com.jaz.app.R

enum class EducationLevel(
    @StringRes val displayNameRes: Int,
    @StringRes val descriptionRes: Int
) {
    MIDDLE_SCHOOL(R.string.edu_level_middle_school, R.string.edu_level_middle_school_desc),
    HIGH_SCHOOL(R.string.edu_level_high_school, R.string.edu_level_high_school_desc),
    UNIVERSITY(R.string.edu_level_university, R.string.edu_level_university_desc);

    companion object {
        fun fromString(value: String?): EducationLevel? {
            return entries.find { it.name == value }
        }
    }
}
