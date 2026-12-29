package com.zenkit.video.domain.subtitle

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * 字幕文件字节 → 文本的解码。
 * 顺序：BOM（UTF-8 / UTF-16LE / UTF-16BE）→ 无 BOM UTF-16（按 NUL 字节分布识别）→ UTF-8 严格解码 → GBK 严格解码。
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
        decodeBomlessUtf16(bytes)?.let { return it }
        return decodeStrict(bytes, 0, UTF8)
            ?: decodeStrict(bytes, 0, GBK)
    }

    /**
     * 没有 BOM 的 UTF-16：字幕里的时间轴、换行都是 ASCII 字符，在 UTF-16 中每隔一个字节就是 0x00。
     * 统计偶数位 / 奇数位的 0 字节比例判断端序（LE 的 ASCII 高位字节在奇数位，BE 在偶数位），
     * 仅在严格解码成功且结果不含 NUL 时采用，避免误判普通 UTF-8 / GBK 文本。
     * 注意必须放在 UTF-8 严格解码之前：UTF-16 字节里的 0x00 是合法 UTF-8，先试 UTF-8 会得到带 NUL 的乱码。
     */
    private fun decodeBomlessUtf16(bytes: ByteArray): String? {
        if (bytes.size < 4 || bytes.size % 2 != 0) return null
        val pairs = bytes.size / 2
        var evenZeros = 0
        var oddZeros = 0
        var i = 0
        while (i < bytes.size) {
            if (bytes[i].toInt() == 0) evenZeros++
            if (bytes[i + 1].toInt() == 0) oddZeros++
            i += 2
        }
        // 只有少量 0 字节可能只是二进制噪声，要求至少 1/8 的码元在固定一侧含 0
        val threshold = maxOf(1, pairs / 8)
        val looksLe = oddZeros >= threshold && oddZeros >= evenZeros * 4
        val looksBe = evenZeros >= threshold && evenZeros >= oddZeros * 4
        val charset = when {
            looksLe -> UTF16LE
            looksBe -> UTF16BE
            else -> return null
        }
        return decodeStrict(bytes, 0, charset)?.takeIf { '\u0000' !in it }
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
