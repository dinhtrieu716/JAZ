package com.jaz.app.core.security

import android.util.Base64
import java.security.SecureRandom
import java.security.spec.KeySpec
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Quản lý mã hóa/giải mã nội dung người dùng (câu hỏi, câu trả lời, ảnh) bằng AES-256-GCM.
 *
 * Khóa mã hóa KHÔNG lưu trên thiết bị (không dùng Android Keystore) mà được **dẫn xuất
 * từ mật khẩu tài khoản** bằng PBKDF2WithHmacSHA256, kết hợp với 1 salt ngẫu nhiên lưu
 * trên Supabase (cột `users.encryption_salt`, không cần giữ bí mật).
 *
 * Nhờ vậy, khi người dùng đăng nhập lại trên thiết bị khác bằng đúng mật khẩu, khóa
 * dẫn xuất ra sẽ giống với khóa cũ → giải mã được toàn bộ dữ liệu đã lưu trước đó.
 *
 * Đánh đổi: nếu mật khẩu bị đổi qua luồng không xác minh mật khẩu cũ (VD: reset qua email),
 * khóa cũ sẽ không dẫn xuất lại được và dữ liệu mã hóa trước đó không thể giải mã.
 */
@Singleton
class CryptoManager @Inject constructor() {

    companion object {
        private const val PBKDF2_ITERATIONS = 100_000
        private const val KEY_LENGTH_BITS = 256
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    /** Sinh 1 salt ngẫu nhiên mới (dùng khi tạo tài khoản). Trả về dạng Base64 để lưu DB. */
    fun generateSalt(): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    /** Dẫn xuất khóa AES-256 từ mật khẩu + salt (Base64) bằng PBKDF2WithHmacSHA256. */
    fun deriveKey(password: String, saltBase64: String): SecretKey {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val spec: KeySpec = PBEKeySpec(password.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    /** Mã hóa 1 chuỗi văn bản, trả về dạng Base64 chứa IV + ciphertext + tag. Chuỗi rỗng giữ nguyên. */
    fun encrypt(plainText: String, key: SecretKey): String {
        if (plainText.isEmpty()) return ""
        val encryptedBytes = encryptBytes(plainText.toByteArray(Charsets.UTF_8), key)
        return Base64.encodeToString(encryptedBytes, Base64.NO_WRAP)
    }

    /** Giải mã chuỗi đã mã hóa bởi [encrypt]. Nếu giải mã lỗi (VD: sai khóa), trả về [fallback]. */
    fun decrypt(encryptedBase64: String, key: SecretKey, fallback: String = "[Không thể giải mã]"): String {
        if (encryptedBase64.isEmpty()) return ""
        return try {
            val bytes = Base64.decode(encryptedBase64, Base64.NO_WRAP)
            String(decryptBytes(bytes, key), Charsets.UTF_8)
        } catch (e: Exception) {
            fallback
        }
    }

    /** Mã hóa mảng byte (dùng cho ảnh). Định dạng output: IV (12 byte) || ciphertext+tag. */
    fun encryptBytes(plainBytes: ByteArray, key: SecretKey): ByteArray {
        val iv = ByteArray(GCM_IV_LENGTH_BYTES)
        SecureRandom().nextBytes(iv)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        val cipherBytes = cipher.doFinal(plainBytes)
        return iv + cipherBytes
    }

    /** Giải mã mảng byte được mã hóa bởi [encryptBytes]. */
    fun decryptBytes(encryptedBytes: ByteArray, key: SecretKey): ByteArray {
        val iv = encryptedBytes.copyOfRange(0, GCM_IV_LENGTH_BYTES)
        val cipherBytes = encryptedBytes.copyOfRange(GCM_IV_LENGTH_BYTES, encryptedBytes.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        return cipher.doFinal(cipherBytes)
    }
}
