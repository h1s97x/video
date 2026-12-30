package com.zenkit.video.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FolderLockPolicyTest {

    @Test
    fun acceptsOnlyFourAsciiDigitsAsPin() {
        assertTrue(FolderLockPolicy.isValidPin("0000"))
        assertTrue(FolderLockPolicy.isValidPin("1234"))
        assertTrue(FolderLockPolicy.isValidPin("9876"))
        assertFalse(FolderLockPolicy.isValidPin(""))
        assertFalse(FolderLockPolicy.isValidPin("123"))
        assertFalse(FolderLockPolicy.isValidPin("12345"))
        assertFalse(FolderLockPolicy.isValidPin("12a4"))
        assertFalse(FolderLockPolicy.isValidPin(" 123"))
        assertFalse(FolderLockPolicy.isValidPin("１２３４"))
    }

    @Test
    fun createsSaltedSha256RecordWithoutPlainPin() {
        val record = assertNotNull(FolderLockPolicy.create("1234", salt = "abc"))
        assertTrue(record.startsWith("abc:"))
        val digestPart = record.substringAfter(':')
        assertEquals(64, digestPart.length)
        assertTrue(digestPart.all { it in '0'..'9' || it in 'a'..'f' })
        assertFalse(record.contains("1234"))
        // 同一密码 + 同一盐结果确定
        assertEquals(record, FolderLockPolicy.create("1234", salt = "abc"))
        // 同一密码不同盐摘要不同
        val otherSalt = assertNotNull(FolderLockPolicy.create("1234", salt = "abd"))
        assertNotEquals(record.substringAfter(':'), otherSalt.substringAfter(':'))
        // 默认随机盐：两次生成互不相同
        val first = assertNotNull(FolderLockPolicy.create("1234"))
        val second = assertNotNull(FolderLockPolicy.create("1234"))
        assertNotEquals(first.substringBefore(':'), second.substringBefore(':'))
        assertTrue(FolderLockPolicy.newSalt().isNotBlank())
        assertFalse(FolderLockPolicy.newSalt().contains(':'))
    }

    @Test
    fun rejectsInvalidPinOrSaltOnCreate() {
        assertNull(FolderLockPolicy.create("123"))
        assertNull(FolderLockPolicy.create("abcd"))
        assertNull(FolderLockPolicy.create("1234", salt = ""))
        assertNull(FolderLockPolicy.create("1234", salt = "   "))
        assertNull(FolderLockPolicy.create("1234", salt = "a:b"))
        assertNull(FolderLockPolicy.create("1234", salt = "a|b"))
        assertNull(FolderLockPolicy.create("1234", salt = "a\nb"))
        assertNull(FolderLockPolicy.create("1234", salt = "a b"))
    }

    @Test
    fun verifiesOnlyMatchingPin() {
        val record = assertNotNull(FolderLockPolicy.create("2468"))
        assertTrue(FolderLockPolicy.verify("2468", record))
        assertFalse(FolderLockPolicy.verify("2469", record))
        assertFalse(FolderLockPolicy.verify("24680", record))
        assertFalse(FolderLockPolicy.verify("abcd", record))
        // 记录为空或损坏一律失败，不抛异常
        assertFalse(FolderLockPolicy.verify("2468", null))
        assertFalse(FolderLockPolicy.verify("2468", ""))
        assertFalse(FolderLockPolicy.verify("2468", ":"))
        assertFalse(FolderLockPolicy.verify("2468", "salt"))
        assertFalse(FolderLockPolicy.verify("2468", "salt:"))
        assertFalse(FolderLockPolicy.verify("2468", ":hash"))
        assertFalse(FolderLockPolicy.verify("2468", "a:b:c"))
        // 另行生成的记录（不同盐）不能拿来校验同一密码的另一个目录
        val other = assertNotNull(FolderLockPolicy.create("2468", salt = "othersalt"))
        assertTrue(FolderLockPolicy.verify("2468", other))
        assertNotEquals(record, other)
    }

    @Test
    fun encodesAndDecodesSortedRecords() {
        val recordA = assertNotNull(FolderLockPolicy.create("1111", salt = "saltA"))
        val recordB = assertNotNull(FolderLockPolicy.create("2222", salt = "saltB"))
        val locks = mapOf(200L to recordB, -5L to recordA)
        val encoded = FolderLockPolicy.encode(locks)
        val lines = encoded.split("\n")
        assertEquals(FolderLockPolicy.VERSION_HEADER, lines[0])
        assertEquals("-5|$recordA", lines[1])
        assertEquals("200|$recordB", lines[2])
        assertEquals(locks, FolderLockPolicy.decode(encoded))
    }

    @Test
    fun encodesEmptyMapAsHeaderOnlyAndDecodesToEmpty() {
        assertEquals(FolderLockPolicy.VERSION_HEADER, FolderLockPolicy.encode(emptyMap()))
        assertTrue(FolderLockPolicy.decode(FolderLockPolicy.VERSION_HEADER).isEmpty())
    }

    @Test
    fun decodeToleratesInvalidTextAndSkipsBrokenLines() {
        assertTrue(FolderLockPolicy.decode(null).isEmpty())
        assertTrue(FolderLockPolicy.decode("").isEmpty())
        assertTrue(FolderLockPolicy.decode("   ").isEmpty())
        assertTrue(FolderLockPolicy.decode("other-version\n1|a:b").isEmpty())
        val valid = assertNotNull(FolderLockPolicy.create("4321", salt = "s1"))
        val text = listOf(
            FolderLockPolicy.VERSION_HEADER,
            "",
            "abc|$valid",
            "10|broken",
            "11|:hash",
            "12|salt:",
            "13|a:b:c",
            "14|",
            "15",
            "|$valid",
            "16|$valid\r",
        ).joinToString("\r\n")
        val decoded = FolderLockPolicy.decode(text)
        assertEquals(mapOf(16L to valid), decoded)
    }

    @Test
    fun encodeSkipsUnusableRecords() {
        val valid = assertNotNull(FolderLockPolicy.create("1357", salt = "s2"))
        val encoded = FolderLockPolicy.encode(mapOf(1L to "broken", 2L to valid, 3L to "a:b:c"))
        assertEquals(listOf(FolderLockPolicy.VERSION_HEADER, "2|$valid"), encoded.split("\n"))
    }
}
