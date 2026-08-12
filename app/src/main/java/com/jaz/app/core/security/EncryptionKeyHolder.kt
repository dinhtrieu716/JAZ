package com.jaz.app.core.security

import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Giữ khóa mã hóa AES (đã dẫn xuất từ mật khẩu) trong RAM cho suốt session đăng nhập.
 * KHÔNG lưu khóa ra đĩa. Khóa bị xóa khi đăng xuất ([clear]).
 *
 * Vì khóa chỉ tồn tại trong RAM, sau khi khởi động lại app (process bị kill), khóa sẽ
 * là null cho tới khi người dùng đăng nhập lại — các thao tác đọc dữ liệu mã hóa cần xử lý
 * trường hợp [key] là null (session đã đăng nhập nhưng khóa mất do restart process).
 */
@Singleton
class EncryptionKeyHolder @Inject constructor() {
    @Volatile
    var key: SecretKey? = null
        private set

    fun set(newKey: SecretKey) {
        key = newKey
    }

    fun clear() {
        key = null
    }
}
