package com.zenkit.video.domain.subtitle

import java.nio.charset.Charset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SubtitleDecoderTest {

    private val sample = "1\n00:00:01,000 --> 00:00:02,000\n中文字幕测试"

    @Test
    fun decodesPlainUtf8() {
        assertEquals(sample, SubtitleDecoder.decode(sample.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun stripsUtf8Bom() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + sample.toByteArray(Charsets.UTF_8)
        val decoded = SubtitleDecoder.decode(bytes)
        assertEquals(sample, decoded)
    }

    @Test
    fun decodesUtf16WithBom() {
        val le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + sample.toByteArray(Charsets.UTF_16LE)
        val be = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + sample.toByteArray(Charsets.UTF_16BE)
        assertEquals(sample, SubtitleDecoder.decode(le))
        assertEquals(sample, SubtitleDecoder.decode(be))
    }

    @Test
    fun decodesUtf16WithoutBomByZeroBytePattern() {
        // 无 BOM 的 UTF-16：时间轴 / 换行等 ASCII 字符会产生规律分布的 0x00 字节
        val le = sample.toByteArray(Charsets.UTF_16LE)
        val be = sample.toByteArray(Charsets.UTF_16BE)
        assertEquals(sample, SubtitleDecoder.decode(le))
        assertEquals(sample, SubtitleDecoder.decode(be))
        // 纯中文（无 ASCII 0 字节）的短文本不触发 UTF-16 误判
        val chineseOnly = "中文字幕"
        assertEquals(chineseOnly, SubtitleDecoder.decode(chineseOnly.toByteArray(Charsets.UTF_8)))
        assertEquals(chineseOnly, SubtitleDecoder.decode(chineseOnly.toByteArray(Charset.forName("GBK"))))
    }

    @Test
    fun oddLengthIsNotDecodedAsUtf16() {
        // 奇数长度不可能是有意义的 UTF-16；普通奇数长度 UTF-8 照常解码
        assertEquals("abc", SubtitleDecoder.decode("abc".toByteArray()))
        val truncated = sample.toByteArray(Charsets.UTF_16LE).let { it.copyOf(it.size - 1) }
        assertTrue(SubtitleDecoder.decode(truncated) != sample)
        // 普通 ASCII 文本没有 NUL，按 UTF-8 原样返回
        assertEquals("hello subtitle", SubtitleDecoder.decode("hello subtitle".toByteArray()))
    }

    @Test
    fun fallsBackToGbkWhenNotValidUtf8() {
        val gbk = Charset.forName("GBK")
        val bytes = sample.toByteArray(gbk)
        // 确认这批字节确实不是合法 UTF-8（否则测不到回退分支）
        var validUtf8 = true
        try {
            Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(bytes))
        } catch (_: java.nio.charset.CharacterCodingException) {
            validUtf8 = false
        }
        assertTrue(!validUtf8)
        assertEquals(sample, SubtitleDecoder.decode(bytes))
    }

    @Test
    fun returnsNullForEmptyOversizedOrUndecodable() {
        assertNull(SubtitleDecoder.decode(ByteArray(0)))
        assertNull(SubtitleDecoder.decode(ByteArray(2 * 1024 * 1024 + 1) { 'a'.code.toByte() }))
        assertNotNull(SubtitleDecoder.decode("plain ascii".toByteArray()))
        // 0xC3 单独出现：UTF-8 截断、GBK 尾字节缺失，两种严格解码都失败
        assertNull(SubtitleDecoder.decode(byteArrayOf(0xC3.toByte())))
    }

    @Test
    fun acceptsExactMaxSizeAndRejectsOneByteLarger() {
        assertNotNull(SubtitleDecoder.decode(ByteArray(2 * 1024 * 1024) { 'a'.code.toByte() }))
        assertNull(SubtitleDecoder.decode(ByteArray(2 * 1024 * 1024 + 1) { 'a'.code.toByte() }))
    }

    @Test
    fun utf16BomHandlesChineseOnlyContent() {
        val chinese = "中文字幕测试"
        val le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + chinese.toByteArray(Charsets.UTF_16LE)
        val be = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + chinese.toByteArray(Charsets.UTF_16BE)
        assertEquals(chinese, SubtitleDecoder.decode(le))
        assertEquals(chinese, SubtitleDecoder.decode(be))
    }

    @Test
    fun utf8BomWithMalformedBytesFallsBackToLossyDecode() {
        val bytes = byteArrayOf(
            0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte(),
            'A'.code.toByte(), 0xC3.toByte(),
        )
        val decoded = SubtitleDecoder.decode(bytes)
        assertNotNull(decoded)
        assertTrue(decoded.startsWith("A"))
    }

    @Test
    fun binaryNoiseFallsBackInsteadOfCrashing() {
        // 含少量 0 字节、奇数长度且非合法 UTF-8 / GBK 的数据应返回 null 而不是抛异常
        assertNull(SubtitleDecoder.decode(byteArrayOf(0x00, 0xFF.toByte(), 0x7F)))
        val padded = ByteArray(64) { 0x00 } + byteArrayOf(0xFF.toByte())
        val decoded = SubtitleDecoder.decode(padded)
        // 大量 0 字节会被视为 UTF-16 严格解码为 NUL 字符，结果含 NUL 时不采用
        assertTrue(decoded == null || '\u0000' !in decoded)
    }
}
