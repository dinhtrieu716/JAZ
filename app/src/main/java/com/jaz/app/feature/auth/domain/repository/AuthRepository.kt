package com.jaz.app.feature.auth.domain.repository

import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.auth.domain.model.EducationLevel
import com.jaz.app.feature.auth.domain.model.MfaEnrollResult
import com.jaz.app.feature.auth.domain.model.MfaFactorInfo
import com.jaz.app.feature.auth.domain.model.User
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    /**
     * Đăng nhập. Nếu tài khoản có bật 2FA và chưa xác thực đủ cấp độ (AAL2), trả về
     * [Resource.Success] với [User] bình thường nhưng [needsMfaChallenge] sẽ trả về true
     * ngay sau đó — màn hình đăng nhập cần gọi tiếp bước nhập mã 2FA trước khi vào Home.
     */
    suspend fun signIn(email: String, password: String): Resource<User>
    suspend fun signUp(email: String, password: String, displayName: String): Resource<User>
    suspend fun signOut(): Resource<Unit>
    fun getCurrentUser(): Flow<User?>
    suspend fun isLoggedIn(): Boolean
    suspend fun isOnboardingCompleted(): Boolean
    suspend fun saveEducationLevel(level: EducationLevel): Resource<Unit>

    // --- 2FA (TOTP) ---

    /** true nếu tài khoản hiện tại đã đăng nhập nhưng chưa hoàn tất bước xác thực 2FA (AAL2). */
    suspend fun needsMfaChallenge(): Boolean

    /** Danh sách các yếu tố 2FA đã đăng ký (đã xác thực) của người dùng hiện tại. */
    suspend fun getMfaFactors(): Resource<List<MfaFactorInfo>>

    /** Bắt đầu đăng ký 1 yếu tố TOTP mới, trả về QR/secret để người dùng quét bằng app xác thực. */
    suspend fun enrollMfa(): Resource<MfaEnrollResult>

    /** Xác nhận hoàn tất đăng ký yếu tố TOTP bằng mã 6 số đầu tiên từ app xác thực. */
    suspend fun verifyMfaEnrollment(factorId: String, code: String): Resource<Unit>

    /** Xác thực mã 2FA khi đăng nhập (sau khi [needsMfaChallenge] trả về true). */
    suspend fun verifyMfaChallenge(factorId: String, code: String): Resource<Unit>

    /** Tắt 2FA: hủy đăng ký yếu tố đã xác thực. */
    suspend fun unenrollMfa(factorId: String): Resource<Unit>
}
