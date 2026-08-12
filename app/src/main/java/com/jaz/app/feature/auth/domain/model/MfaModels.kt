package com.jaz.app.feature.auth.domain.model

/** Kết quả bắt đầu đăng ký 2FA (TOTP): cần hiển thị QR/secret cho người dùng quét bằng app xác thực. */
data class MfaEnrollResult(
    val factorId: String,
    val secret: String,
    val otpAuthUri: String
)

/** Thông tin 1 yếu tố 2FA đã đăng ký (dùng để hiển thị trạng thái + cho phép tắt). */
data class MfaFactorInfo(
    val id: String,
    val friendlyName: String,
    val isVerified: Boolean
)
