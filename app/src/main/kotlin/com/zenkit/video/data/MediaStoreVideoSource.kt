package com.zenkit.video.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import com.zenkit.video.domain.VideoEditOutcome
import com.zenkit.video.domain.VideoItem
import com.zenkit.video.domain.VideoRepository
import com.zenkit.video.domain.VideoTitles
import com.zenkit.video.domain.VideoVisibility
import com.zenkit.video.domain.subtitle.SidecarQuery
import com.zenkit.video.domain.subtitle.SubtitleDecoder
import com.zenkit.video.domain.subtitle.SubtitleFile
import com.zenkit.video.domain.subtitle.SubtitleFormat
import com.zenkit.video.domain.subtitle.SubtitleMatcher
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

/**
 * 基于 MediaStore.Video 的本地视频数据源。
 * - 视频列表：一次查询全部视频，按 `date_added DESC, _id DESC` 排序
 * - 外挂字幕：在 MediaStore.Files 里找前缀相同的 `.srt` / `.vtt` / `.ass` / `.ssa`（同名与语言后缀），再用 [SubtitleMatcher] 过滤
 * - 字幕文本：content URI 读流（限 2 MB）后交给 [SubtitleDecoder]
 * 所有查询都吞掉 SecurityException / IllegalArgumentException，返回空结果而不是崩溃。
 */
class MediaStoreVideoSource(
    private val resolver: ContentResolver,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
) : VideoRepository {

    override fun loadVideos(): List<VideoItem> {
        val collection = MediaStore.Video.Media.getContentUri(VOLUME_EXTERNAL)
        val sort = "date_added DESC, _id DESC"
        val cursor = try {
            resolver.query(collection, videoProjection(), null, null, sort)
        } catch (_: SecurityException) {
            return emptyList()
        } catch (_: IllegalArgumentException) {
            // 个别 ROM 缺少 bucket 列：退回不带 bucket 的查询
            try {
                resolver.query(collection, baseVideoProjection(), null, null, sort)
            } catch (_: RuntimeException) {
                return emptyList()
            }
        } ?: return emptyList()
        return cursor.use { VideoVisibility.filterVisible(readVideos(it)) }
    }

    private fun baseVideoProjection(): Array<String> {
        val columns = ArrayList<String>(12)
        columns += MediaStore.MediaColumns._ID
        columns += MediaStore.MediaColumns.DISPLAY_NAME
        columns += MediaStore.MediaColumns.TITLE
        columns += MediaStore.MediaColumns.MIME_TYPE
        columns += MediaStore.MediaColumns.DATE_ADDED
        columns += MediaStore.MediaColumns.DATE_MODIFIED
        columns += MediaStore.MediaColumns.SIZE
        columns += MediaStore.MediaColumns.WIDTH
        columns += MediaStore.MediaColumns.HEIGHT
        columns += MediaStore.Video.VideoColumns.DURATION
        if (sdkInt >= Build.VERSION_CODES.Q) {
            columns += MediaStore.MediaColumns.RELATIVE_PATH
        } else {
            @Suppress("DEPRECATION")
            columns += MediaStore.MediaColumns.DATA
        }
        return columns.toTypedArray()
    }

    private fun videoProjection(): Array<String> = baseVideoProjection() + arrayOf(
        MediaStore.Video.VideoColumns.BUCKET_ID,
        MediaStore.Video.VideoColumns.BUCKET_DISPLAY_NAME,
    )

    private fun readVideos(cursor: Cursor): List<VideoItem> {
        val idCol = cursor.getColumnIndex(MediaStore.MediaColumns._ID)
        val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
        val titleCol = cursor.getColumnIndex(MediaStore.MediaColumns.TITLE)
        val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
        val dateAddedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
        val dateModifiedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
        val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
        val widthCol = cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH)
        val heightCol = cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
        val durationCol = cursor.getColumnIndex(MediaStore.Video.VideoColumns.DURATION)
        val bucketIdCol = cursor.getColumnIndex("bucket_id")
        val bucketNameCol = cursor.getColumnIndex("bucket_display_name")
        val pathCol = cursor.getColumnIndex(if (sdkInt >= Build.VERSION_CODES.Q) MediaStore.MediaColumns.RELATIVE_PATH else "_data")

        val items = ArrayList<VideoItem>(cursor.count)
        while (cursor.moveToNext()) {
            val id = cursor.longAt(idCol, -1L)
            if (id <= 0L) continue
            val displayName = cursor.stringAt(nameCol, "")
            val rawPath = cursor.stringAt(pathCol, "")
            val relativePath = if (sdkInt >= Build.VERSION_CODES.Q) rawPath else legacyRelativePath(rawPath)
            items += VideoItem(
                id = id,
                displayName = displayName,
                title = cursor.stringAt(titleCol, ""),
                mimeType = cursor.stringAt(mimeCol, "").ifBlank { "video/*" },
                dateAddedSec = cursor.longAt(dateAddedCol, 0L),
                dateModifiedSec = cursor.longAt(dateModifiedCol, 0L),
                sizeBytes = cursor.longAt(sizeCol, 0L),
                width = cursor.intAt(widthCol, 0),
                height = cursor.intAt(heightCol, 0),
                durationMs = cursor.longAt(durationCol, 0L),
                bucketId = cursor.longAt(bucketIdCol, 0L),
                bucketName = cursor.stringAt(bucketNameCol, ""),
                relativePath = relativePath,
            )
        }
        return items
    }

    private fun legacyRelativePath(filePath: String): String {
        if (filePath.isBlank()) return ""
        val parent = File(filePath).parent ?: return ""
        val relative = parent.removePrefix("/storage/emulated/0/")
            .removePrefix("/sdcard/")
            .trim('/')
        return if (relative.isEmpty()) "" else "$relative/"
    }

    override fun findSidecarSubtitles(video: VideoItem): List<SubtitleFile> {
        val base = SubtitleMatcher.baseName(video.displayName)
        if (base.isEmpty()) return emptyList()
        // .srt 被系统识别为字幕（media_type=5），.vtt/.ass/.ssa 是普通文件（media_type=0），两者都要查
        val extensions = SubtitleFormat.EXTENSIONS.sorted()
        val selection = SidecarQuery.selection(extensions)
        val args = SidecarQuery.args(base, extensions)
        val collection = MediaStore.Files.getContentUri(VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            if (sdkInt >= Build.VERSION_CODES.Q) MediaStore.MediaColumns.RELATIVE_PATH else "_data",
        )
        val cursor = try {
            resolver.query(collection, projection, selection, args, null)
        } catch (e: SecurityException) {
            Log.w(TAG, "字幕查询被拒绝 base=$base", e)
            return emptyList()
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "字幕查询参数被拒绝 base=$base", e)
            return emptyList()
        } ?: run {
            Log.w(TAG, "字幕查询返回空游标 base=$base")
            return emptyList()
        }
        val files = cursor.use { c ->
            val idCol = c.getColumnIndex(MediaStore.MediaColumns._ID)
            val nameCol = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
            val pathCol = c.getColumnIndex(if (sdkInt >= Build.VERSION_CODES.Q) MediaStore.MediaColumns.RELATIVE_PATH else "_data")
            val result = ArrayList<SubtitleFile>()
            while (c.moveToNext()) {
                val id = c.longAt(idCol, -1L)
                if (id <= 0L) continue
                val name = c.stringAt(nameCol, "")
                if (name.isEmpty()) continue
                val rawPath = c.stringAt(pathCol, "")
                val relativePath = if (sdkInt >= Build.VERSION_CODES.Q) rawPath else legacyRelativePath(rawPath)
                result += SubtitleFile(
                    displayName = name,
                    relativePath = relativePath,
                    uri = "${MediaStore.Files.getContentUri(VOLUME_EXTERNAL)}/$id",
                )
            }
            result
        }
        val videoBase = SubtitleMatcher.baseName(video.displayName)
        val matched = files.filter { SubtitleMatcher.matches(video.displayName, it.displayName) }
        // 同名视频可能散落多个目录：优先只取与视频同目录的字幕，避免串用其它目录的同名字幕；
        // 同目录没有候选（或系统未给出目录）时退回仅按文件名匹配。
        val sameFolder = matched.filter { SubtitleMatcher.isSameFolder(video.relativePath, it.relativePath) }
        val candidates = if (sameFolder.isNotEmpty()) sameFolder else matched
        return candidates.sortedWith(
            compareBy<SubtitleFile> { SubtitleMatcher.baseName(it.displayName) != videoBase }
                .thenBy { it.displayName.lowercase() },
        )
    }

    override fun loadSubtitleText(uri: String): String? {
        if (uri.isBlank()) return null
        val bytes = try {
            resolver.openInputStream(Uri.parse(uri))?.use { readLimited(it, MAX_SUBTITLE_BYTES) }
        } catch (e: SecurityException) {
            Log.w(TAG, "读取字幕被拒绝 uri=$uri", e)
            null
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "读取字幕参数错误 uri=$uri", e)
            null
        } catch (e: java.io.IOException) {
            Log.w(TAG, "读取字幕失败 uri=$uri", e)
            null
        } ?: return null
        return SubtitleDecoder.decode(bytes)
    }

    override fun requestDeleteVideos(ids: List<Long>): VideoEditOutcome {
        val validIds = ids.filter { it > 0L }.distinct()
        if (validIds.isEmpty()) return VideoEditOutcome.Failed("没有选择要删除的视频")
        val uris = validIds.map { videoUri(it) }
        if (sdkInt >= Build.VERSION_CODES.R) {
            return try {
                // Android 11+ 修改/删除其它应用写入的媒体必须由系统弹窗让用户确认，确认后系统直接完成删除
                VideoEditOutcome.ConfirmationRequired(MediaStore.createDeleteRequest(resolver, uris))
            } catch (e: SecurityException) {
                Log.w(TAG, "创建删除请求被拒绝 ids=$validIds", e)
                VideoEditOutcome.Failed("无法请求删除：系统未授权")
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "创建删除请求参数错误 ids=$validIds", e)
                VideoEditOutcome.Failed("无法请求删除：视频记录无效")
            }
        }
        val deleted = try {
            uris.count { resolver.delete(it, null, null) > 0 }
        } catch (e: SecurityException) {
            Log.w(TAG, "删除视频被拒绝 ids=$validIds", e)
            0
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "删除视频参数错误 ids=$validIds", e)
            0
        }
        return if (deleted == uris.size) {
            VideoEditOutcome.Completed
        } else {
            VideoEditOutcome.Failed("删除失败：系统未授权或文件不可删除")
        }
    }

    override fun requestRenameVideo(id: Long, newDisplayName: String): VideoEditOutcome {
        if (id <= 0L || newDisplayName.isBlank()) return VideoEditOutcome.Failed("名称不能为空")
        val uri = videoUri(id)
        if (sdkInt >= Build.VERSION_CODES.R) {
            return try {
                // Android 11+ 先向系统申请该视频的写权限，用户确认后再由 applyRename 写入新文件名
                VideoEditOutcome.ConfirmationRequired(MediaStore.createWriteRequest(resolver, listOf(uri)))
            } catch (e: SecurityException) {
                Log.w(TAG, "创建重命名请求被拒绝 id=$id", e)
                VideoEditOutcome.Failed("无法请求重命名：系统未授权")
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "创建重命名请求参数错误 id=$id", e)
                VideoEditOutcome.Failed("无法请求重命名：视频记录无效")
            }
        }
        return if (applyRename(id, newDisplayName)) {
            VideoEditOutcome.Completed
        } else {
            VideoEditOutcome.Failed("重命名失败：系统未授权或文件不存在")
        }
    }

    override fun applyRename(id: Long, newDisplayName: String): Boolean {
        if (id <= 0L || newDisplayName.isBlank()) return false
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, newDisplayName)
            put(MediaStore.MediaColumns.TITLE, VideoTitles.fromDisplayName(newDisplayName))
        }
        return try {
            resolver.update(videoUri(id), values, null, null) > 0
        } catch (e: SecurityException) {
            Log.w(TAG, "写入新文件名被拒绝 id=$id", e)
            false
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "写入新文件名参数错误 id=$id", e)
            false
        }
    }

    private fun videoUri(id: Long): Uri = ContentUris.withAppendedId(
        MediaStore.Video.Media.getContentUri(VOLUME_EXTERNAL),
        id,
    )

    private fun readLimited(stream: InputStream, limit: Int): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private companion object {
        const val TAG = "ZenKitVideo"
        const val VOLUME_EXTERNAL = "external"
        const val MAX_SUBTITLE_BYTES = 2 * 1024 * 1024
    }
}

private fun Cursor.stringAt(index: Int, fallback: String): String =
    if (index >= 0 && !isNull(index)) getString(index) ?: fallback else fallback

private fun Cursor.longAt(index: Int, fallback: Long): Long =
    if (index >= 0 && !isNull(index)) getLong(index) else fallback

private fun Cursor.intAt(index: Int, fallback: Int): Int =
    if (index >= 0 && !isNull(index)) getInt(index) else fallback
