package com.zenkit.video.domain

import java.security.MessageDigest
import java.util.UUID

/**
 * 视频目录单独加锁的纯计算规则：
 * - 访问密码固定 4 位数字，每个目录独立随机盐后做 SHA-256 摘要，持久化里不保存明文密码；
 * - 目录 key → 密码记录（`盐:摘要`）的纯文本编解码（带版本头），存进 SharedPreferences；
 * - 密码格式不符、记录损坏或版本不匹配都按校验失败 / 跳过处理，不抛异常。
 */
object FolderLockPolicy {
    const val PIN_LENGTH = 4
    const val VERSION_HEADER = "video-folder-locks-v1"
    private const val RECORD_SEPARATOR = '\n'
    private const val FIELD_SEPARATOR = '|'
    private const val SALT_SEPARATOR = ':'

    /** 密码必须是 4 位半角数字。 */
    fun isValidPin(pin: String): Boolean =
        pin.length == PIN_LENGTH && pin.all { it in '0'..'9' }

    /** 生成一个随机盐（32 位十六进制，不含分隔符）。 */
    fun newSalt(): String = UUID.randomUUID().toString().replace("-", "")

    /** 生成密码记录（`盐:摘要`）；密码格式不符或盐为空 / 含分隔符时返回 null。 */
    fun create(pin: String, salt: String = newSalt()): String? {
        if (!isValidPin(pin) || !isUsableSalt(salt)) return null
        return salt + SALT_SEPARATOR + digest(pin, salt)
    }

    /** 校验密码与密码记录是否匹配；记录 / 密码格式不符一律返回 false。 */
    fun verify(pin: String, record: String?): Boolean {
        if (record == null || !isValidPin(pin)) return false
        val separator = record.indexOf(SALT_SEPARATOR)
        if (separator <= 0 || separator == record.lastIndex) return false
        val salt = record.substring(0, separator)
        val expected = record.substring(separator + 1)
        val actual = digest(pin, salt)
        return MessageDigest.isEqual(actual.toByteArray(Charsets.UTF_8), expected.toByteArray(Charsets.UTF_8))
    }

    /** 编码全部加锁目录：首行为版本头，其后每行 `目录key|密码记录`，按 key 升序；空 map 只输出版本头。 */
    fun encode(locks: Map<Long, String>): String {
        val sb = StringBuilder(VERSION_HEADER)
        for ((key, record) in locks.toSortedMap()) {
            if (!isUsableRecord(record)) continue
            sb.append(RECORD_SEPARATOR).append(key).append(FIELD_SEPARATOR).append(record)
        }
        return sb.toString()
    }

    /** 解码全部加锁目录；空值 / 版本不匹配返回空 map，损坏行跳过不影响其余目录。 */
    fun decode(text: String?): Map<Long, String> {
        if (text.isNullOrBlank()) return emptyMap()
        val lines = text.split(RECORD_SEPARATOR).map { it.trimEnd('\r') }
        if (lines.firstOrNull()?.trim() != VERSION_HEADER) return emptyMap()
        val result = LinkedHashMap<Long, String>()
        for (line in lines.drop(1)) {
            if (line.isBlank()) continue
            val separator = line.indexOf(FIELD_SEPARATOR)
            if (separator <= 0 || separator == line.lastIndex) continue
            val key = line.substring(0, separator).trim().toLongOrNull() ?: continue
            val record = line.substring(separator + 1).trim()
            if (!isUsableRecord(record)) continue
            result[key] = record
        }
        return result
    }

    private fun isUsableSalt(salt: String): Boolean =
        salt.isNotBlank() &&
            salt.none { it == SALT_SEPARATOR || it == FIELD_SEPARATOR || it == RECORD_SEPARATOR || it.isWhitespace() }

    private fun isUsableRecord(record: String): Boolean {
        val separator = record.indexOf(SALT_SEPARATOR)
        if (separator <= 0 || separator == record.lastIndex) return false
        return record.indexOf(SALT_SEPARATOR, separator + 1) < 0
    }

    private fun digest(pin: String, salt: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest((salt + SALT_SEPARATOR + pin).toByteArray(Charsets.UTF_8))
        return bytes.joinToString(separator = "") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
    }
}
