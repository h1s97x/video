package com.zenkit.video.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** 视频重命名规则单测：扩展名拆分、长度与非法字符校验、重复扩展名剥离与未改动判断。 */
class VideoRenameTest {

    @Test
    fun extensionAndBaseNameSplitCommonCases() {
        assertEquals(".mp4", VideoRename.extensionOf("movie.mp4"))
        assertEquals("movie", VideoRename.baseNameOf("movie.mp4"))
        assertEquals(".mkv", VideoRename.extensionOf("archive.backup.mkv"))
        assertEquals("archive.backup", VideoRename.baseNameOf("archive.backup.mkv"))
        assertEquals(".mp4", VideoRename.extensionOf("  spaced.mp4  "))
        assertEquals("spaced", VideoRename.baseNameOf("  spaced.mp4  "))

        // 无扩展名 / 以点开头的隐藏文件 / 末尾点 / 空串
        assertEquals("", VideoRename.extensionOf("noext"))
        assertEquals("noext", VideoRename.baseNameOf("noext"))
        assertEquals("", VideoRename.extensionOf(".hidden"))
        assertEquals(".hidden", VideoRename.baseNameOf(".hidden"))
        assertEquals("", VideoRename.extensionOf("trailing."))
        assertEquals("trailing.", VideoRename.baseNameOf("trailing."))
        assertEquals("", VideoRename.extensionOf(""))
        assertEquals("", VideoRename.baseNameOf(""))
    }

    @Test
    fun checkAcceptsValidNamesAndKeepsExtension() {
        assertEquals(
            RenameCheck.Valid(baseName = "旅行", displayName = "旅行.mp4"),
            VideoRename.check("旅行", "视频1.mp4"),
        )
        assertEquals(
            RenameCheck.Valid(baseName = "旅行", displayName = "旅行.mp4"),
            VideoRename.check(" 旅行 ", "视频1.mp4"),
        )
        // 用户把扩展名一起输入时剥掉再拼，大小写不同也按扩展名处理
        assertEquals(
            RenameCheck.Valid(baseName = "旅行", displayName = "旅行.mp4"),
            VideoRename.check("旅行.mp4", "视频1.mp4"),
        )
        assertEquals(
            RenameCheck.Valid(baseName = "旅行", displayName = "旅行.mp4"),
            VideoRename.check("旅行.MP4", "视频1.mp4"),
        )
        // 名称里允许出现中间的点（不当作扩展名）
        assertEquals(
            RenameCheck.Valid(baseName = "v1.2 最终", displayName = "v1.2 最终.mp4"),
            VideoRename.check("v1.2 最终", "视频1.mp4"),
        )
        // 原文件没有扩展名时原样保留输入
        assertEquals(
            RenameCheck.Valid(baseName = "新名字", displayName = "新名字"),
            VideoRename.check("新名字", "clip"),
        )
        assertEquals(
            RenameCheck.Valid(baseName = "其他.avi", displayName = "其他.avi"),
            VideoRename.check("其他.avi", "clip"),
        )
        // 最大长度边界：120 个字符合法
        val maxName = "a".repeat(VideoRename.MAX_BASE_LENGTH)
        assertEquals(
            RenameCheck.Valid(baseName = maxName, displayName = "$maxName.mp4"),
            VideoRename.check(maxName, "视频1.mp4"),
        )
    }

    @Test
    fun checkRejectsEmptyIllegalTooLongAndDotEdges() {
        assertEquals(RenameCheck.Invalid(VideoRename.ERROR_EMPTY), VideoRename.check("", "视频1.mp4"))
        assertEquals(RenameCheck.Invalid(VideoRename.ERROR_EMPTY), VideoRename.check("   ", "视频1.mp4"))

        val illegalInputs = listOf("a/b", "a\\b", "a:b", "a*b", "a?b", "a\"b", "a<b", "a>b", "a|b", "a\tb")
        for (input in illegalInputs) {
            val result = VideoRename.check(input, "视频1.mp4")
            assertEquals(RenameCheck.Invalid(VideoRename.ERROR_ILLEGAL), result, "输入 [$input] 应被拒绝")
        }

        val tooLong = "a".repeat(VideoRename.MAX_BASE_LENGTH + 1)
        assertEquals(
            RenameCheck.Invalid(VideoRename.ERROR_TOO_LONG),
            VideoRename.check(tooLong, "视频1.mp4"),
        )

        // 首尾点、仅输入扩展名、仅空白 + 扩展名都被拒绝
        assertEquals(RenameCheck.Invalid(VideoRename.ERROR_DOT), VideoRename.check(".hidden", "视频1.mp4"))
        assertEquals(RenameCheck.Invalid(VideoRename.ERROR_DOT), VideoRename.check("名字.", "视频1.mp4"))
        assertEquals(RenameCheck.Invalid(VideoRename.ERROR_DOT), VideoRename.check(".mp4", "视频1.mp4"))
        assertEquals(RenameCheck.Invalid(VideoRename.ERROR_DOT), VideoRename.check(" .mp4", "视频1.mp4"))
    }

    @Test
    fun checkReportsUnchangedForSameNameWithOrWithoutExtension() {
        assertEquals(RenameCheck.Unchanged, VideoRename.check("视频1", "视频1.mp4"))
        assertEquals(RenameCheck.Unchanged, VideoRename.check("视频1.mp4", "视频1.mp4"))
        assertEquals(RenameCheck.Unchanged, VideoRename.check(" 视频1 ", "视频1.mp4"))
        assertEquals(RenameCheck.Unchanged, VideoRename.check("视频1.MP4", "视频1.mp4"))
        assertEquals(RenameCheck.Unchanged, VideoRename.check("clip", "clip"))
    }

    @Test
    fun checkAllowsDifferentNameThatMerelyStartsWithOldName() {
        val result = VideoRename.check("视频10", "视频1.mp4")
        val valid = assertIs<RenameCheck.Valid>(result)
        assertEquals("视频10", valid.baseName)
        assertEquals("视频10.mp4", valid.displayName)
        assertTrue(valid.displayName.endsWith(".mp4"))
    }
}
