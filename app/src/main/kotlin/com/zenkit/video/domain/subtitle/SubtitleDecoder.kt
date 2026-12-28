package com.zenkit.video.domain.subtitle

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * 字幕文件字节 → 文本的解码。
 * 顺序：BOM（UTF-8 / UTF-16LE / UTF-16BE）→ UTF-8 严格解码 → GBK 严格解码（国内字幕常见）。
 * 全部失败返回 null，由界面提示“无法识别字幕编码”。
 */
object SubtitleDecoder {
    private const val MAX_BYTES = 2 * 1024 * 1024

    private val UTF8 = Charsets.UTF_8
    private val UTF16LE = Charsets.UTF_16LE
    private val UTF16BE = Charsets.UTF_16BE
    private val GBK: Charset = Charset.forName("GBK")

    fun decode(bytes: ByteArray): String? {
        if (bytes.isEmpty() || bytes.size > MAX_BYTES) return null
        if (startsWith(bytes, 0xEF, 0xBB, 0xBF)) {
            return decodeStrict(bytes, 3, UTF8) ?: decodeLossy(bytes, 3, UTF8)
        }
        if (startsWith(bytes, 0xFF, 0xFE)) {
            return decodeStrict(bytes, 2, UTF16LE) ?: decodeLossy(bytes, 2, UTF16LE)
        }
        if (startsWith(bytes, 0xFE, 0xFF)) {
            return decodeStrict(bytes, 2, UTF16BE) ?: decodeLossy(bytes, 2, UTF16BE)
        }
        return decodeStrict(bytes, 0, UTF8)
            ?: decodeStrict(bytes, 0, GBK)
    }

    private fun startsWith(bytes: ByteArray, vararg prefix: Int): Boolean {
        if (bytes.size < prefix.size) return false
        for (i in prefix.indices) {
            if ((bytes[i].toInt() and 0xFF) != prefix[i]) return false
        }
        return true
    }

    private fun decodeStrict(bytes: ByteArray, offset: Int, charset: Charset): String? {
        val decoder = charset.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(bytes, offset, bytes.size - offset)).toString()
        } catch (_: CharacterCodingException) {
            null
        }
    }

    private fun decodeLossy(bytes: ByteArray, offset: Int, charset: Charset): String? =
        try {
            String(bytes, offset, bytes.size - offset, charset).takeIf { it.isNotBlank() }
        } catch (_: RuntimeException) {
            null
        }
}
