package com.jaz.app.feature.auth.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.jaz.app.core.security.CryptoManager
import com.jaz.app.core.security.EncryptionKeyHolder
import com.jaz.app.core.utils.Constants
import com.jaz.app.core.utils.Resource
import com.jaz.app.feature.auth.data.dto.UserDto
import com.jaz.app.feature.auth.domain.model.EducationLevel
import com.jaz.app.feature.auth.domain.model.MfaEnrollResult
import com.jaz.app.feature.auth.domain.model.MfaFactorInfo
import com.jaz.app.feature.auth.domain.model.User
import com.jaz.app.feature.auth.domain.repository.AuthRepository
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.mfa.AuthenticatorAssuranceLevel
import io.github.jan.supabase.auth.mfa.FactorType
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val supabase: SupabaseClient,
    private val dataStore: DataStore<Preferences>,
    private val cryptoManager: CryptoManager,
    private val encryptionKeyHolder: EncryptionKeyHolder
) : AuthRepository {

    private val keyIsLoggedIn = booleanPreferencesKey(Constants.PREF_IS_LOGGED_IN)
    private val keyUserId = stringPreferencesKey(Constants.PREF_USER_ID)
    private val keyUserEmail = stringPreferencesKey(Constants.PREF_USER_EMAIL)
    private val keyDisplayName = stringPreferencesKey(Constants.PREF_DISPLAY_NAME)
    private val keyOnboardingCompleted = booleanPreferencesKey(Constants.PREF_ONBOARDING_COMPLETED)
    private val keyEducationLevel = stringPreferencesKey(Constants.PREF_EDUCATION_LEVEL)

    override suspend fun signIn(email: String, password: String): Resource<User> {
        return try {
            supabase.auth.signInWith(Email) {
                this.email = email
                this.password = password
            }
            val session = supabase.auth.currentSessionOrNull()
                ?: return Resource.Error("Không thể lấy session sau khi đăng nhập")

            val userId = session.user?.id ?: return Resource.Error("User ID không hợp lệ")
            val userEmail = session.user?.email ?: email

            var userDto = supabase.from(Constants.TABLE_USERS)
                .select { filter { eq("id", userId) } }
                .decodeSingleOrNull<UserDto>()
                ?: UserDto(id = userId, email = userEmail)

            // Tài khoản cũ (tạo trước khi có tính năng mã hóa) có thể chưa có salt.
            // Tạo salt mới ngay lúc này để các dữ liệu lưu từ giờ được mã hóa.
            if (userDto.encryptionSalt.isNullOrBlank()) {
                val newSalt = cryptoManager.generateSalt()
                supabase.from(Constants.TABLE_USERS).update(
                    { set("encryption_salt", newSalt) }
                ) {
                    filter { eq("id", userId) }
                }
                userDto = userDto.copy(encryptionSalt = newSalt)
            }
            encryptionKeyHolder.set(cryptoManager.deriveKey(password, userDto.encryptionSalt!!))

            val user = userDto.toDomain()
            val isOnboarded = userDto.educationLevel != null

            dataStore.edit { prefs ->
                prefs[keyIsLoggedIn] = true
                prefs[keyUserId] = user.id
                prefs[keyUserEmail] = user.email
                prefs[keyDisplayName] = user.displayName
                prefs[keyOnboardingCompleted] = isOnboarded
                if (isOnboarded) {
                    prefs[keyEducationLevel] = userDto.educationLevel!!
                }
            }

            Resource.Success(user)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Đăng nhập thất bại")
        }
    }

    override suspend fun signUp(email: String, password: String, displayName: String): Resource<User> {
        return try {
            supabase.auth.signUpWith(Email) {
                this.email = email
                this.password = password
            }
            val session = supabase.auth.currentSessionOrNull()
                ?: return Resource.Error("Không thể lấy session sau khi đăng ký")

            val userId = session.user?.id ?: return Resource.Error("User ID không hợp lệ")

            val salt = cryptoManager.generateSalt()
            val userDto = UserDto(
                id = userId,
                email = email,
                displayName = displayName,
                createdAt = System.currentTimeMillis(),
                encryptionSalt = salt
            )
            supabase.from(Constants.TABLE_USERS).insert(userDto)
            encryptionKeyHolder.set(cryptoManager.deriveKey(password, salt))

            val user = userDto.toDomain()

            dataStore.edit { prefs ->
                prefs[keyIsLoggedIn] = true
                prefs[keyUserId] = user.id
                prefs[keyUserEmail] = user.email
                prefs[keyDisplayName] = user.displayName
                prefs[keyOnboardingCompleted] = false  // Tài khoản mới luôn cần onboarding
            }

            Resource.Success(user)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Đăng ký thất bại")
        }
    }

    override suspend fun signOut(): Resource<Unit> {
        return try {
            supabase.auth.signOut()
            encryptionKeyHolder.clear()
            dataStore.edit { prefs ->
                prefs[keyIsLoggedIn] = false
                prefs[keyOnboardingCompleted] = false
                prefs.remove(keyUserId)
                prefs.remove(keyUserEmail)
                prefs.remove(keyEducationLevel)
            }
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Đăng xuất thất bại")
        }
    }

    override fun getCurrentUser(): Flow<User?> = dataStore.data.map { prefs ->
        val isLoggedIn = prefs[keyIsLoggedIn] ?: false
        if (isLoggedIn) {
            val userId = prefs[keyUserId] ?: return@map null
            val email = prefs[keyUserEmail] ?: return@map null
            val displayName = prefs[keyDisplayName].orEmpty()
            val level = EducationLevel.fromString(prefs[keyEducationLevel])
            User(id = userId, email = email, displayName = displayName, educationLevel = level)
        } else null
    }

    override suspend fun isLoggedIn(): Boolean =
        dataStore.data.first()[keyIsLoggedIn] ?: false

    override suspend fun isOnboardingCompleted(): Boolean =
        dataStore.data.first()[keyOnboardingCompleted] ?: false

    override suspend fun saveEducationLevel(level: EducationLevel): Resource<Unit> {
        return try {
            val userId = dataStore.data.first()[keyUserId]
                ?: return Resource.Error("Chưa đăng nhập")

            // Cập nhật lên Supabase
            supabase.from(Constants.TABLE_USERS).update(
                { set("education_level", level.name) }
            ) {
                filter { eq("id", userId) }
            }

            // Lưu cục bộ
            dataStore.edit { prefs ->
                prefs[keyEducationLevel] = level.name
                prefs[keyOnboardingCompleted] = true
            }

            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể lưu trình độ học vấn")
        }
    }

    private fun UserDto.toDomain() = User(
        id = id,
        email = email,
        displayName = displayName,
        avatarUrl = avatarUrl,
        educationLevel = EducationLevel.fromString(educationLevel),
        createdAt = createdAt
    )

    // --- 2FA (TOTP) ---

    override suspend fun needsMfaChallenge(): Boolean {
        val level = supabase.auth.mfa.getAuthenticatorAssuranceLevel()
        return level.next == AuthenticatorAssuranceLevel.AAL2 && level.current != AuthenticatorAssuranceLevel.AAL2
    }

    override suspend fun getMfaFactors(): Resource<List<MfaFactorInfo>> {
        return try {
            val factors = supabase.auth.mfa.retrieveFactorsForCurrentUser()
            Resource.Success(
                factors.map { MfaFactorInfo(id = it.id, friendlyName = it.friendlyName ?: "", isVerified = it.isVerified) }
            )
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể tải trạng thái 2FA")
        }
    }

    override suspend fun enrollMfa(): Resource<MfaEnrollResult> {
        return try {
            val factor = supabase.auth.mfa.enroll(FactorType.TOTP, friendlyName = "JAZ Authenticator") {
                issuer = "JAZ"
            }
            Resource.Success(
                MfaEnrollResult(
                    factorId = factor.id,
                    secret = factor.data.secret,
                    otpAuthUri = factor.data.uri
                )
            )
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể bắt đầu thiết lập 2FA")
        }
    }

    override suspend fun verifyMfaEnrollment(factorId: String, code: String): Resource<Unit> {
        return try {
            val challenge = supabase.auth.mfa.createChallenge(factorId)
            supabase.auth.mfa.verifyChallenge(factorId = factorId, challengeId = challenge.id, code = code)
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Mã xác thực không đúng")
        }
    }

    override suspend fun verifyMfaChallenge(factorId: String, code: String): Resource<Unit> {
        return try {
            val challenge = supabase.auth.mfa.createChallenge(factorId)
            supabase.auth.mfa.verifyChallenge(factorId = factorId, challengeId = challenge.id, code = code)
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Mã xác thực không đúng")
        }
    }

    override suspend fun unenrollMfa(factorId: String): Resource<Unit> {
        return try {
            supabase.auth.mfa.unenroll(factorId)
            Resource.Success(Unit)
        } catch (e: Exception) {
            Resource.Error(e.message ?: "Không thể tắt 2FA")
        }
    }
}
