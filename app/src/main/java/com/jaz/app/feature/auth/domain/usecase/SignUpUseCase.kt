package com.jaz.app.feature.auth.domain.usecase

import com.jaz.app.core.utils.Resource
import com.jaz.app.core.utils.isValidEmail
import com.jaz.app.core.utils.isValidPassword
import com.jaz.app.feature.auth.domain.model.User
import com.jaz.app.feature.auth.domain.repository.AuthRepository
import javax.inject.Inject

class SignUpUseCase @Inject constructor(
    private val repository: AuthRepository
) {
    suspend operator fun invoke(
        email: String,
        password: String,
        confirmPassword: String,
        displayName: String
    ): Resource<User> {
        if (displayName.isBlank()) return Resource.Error("Tên hiển thị không được để trống")
        if (!email.trim().isValidEmail()) return Resource.Error("Email không hợp lệ")
        if (!password.isValidPassword()) {
            return Resource.Error(
                "Mật khẩu phải có ít nhất 8 ký tự, gồm chữ hoa, chữ thường và số"
            )
        }
        if (password != confirmPassword) return Resource.Error("Mật khẩu xác nhận không khớp")
        return repository.signUp(email.trim(), password, displayName.trim())
    }
}
