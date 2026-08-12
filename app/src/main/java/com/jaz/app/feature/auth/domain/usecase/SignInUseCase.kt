package com.jaz.app.feature.auth.domain.usecase

import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.auth.domain.model.User
import com.jaz.app.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject

class SignInUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(email: String, password: String): Resource<User> {
        if (email.isBlank()) return Resource.Error("Email không được để trống")
        if (password.isBlank()) return Resource.Error("Mật khẩu không được để trống")
        return repository.signIn(email.trim(), password)
    }
}
