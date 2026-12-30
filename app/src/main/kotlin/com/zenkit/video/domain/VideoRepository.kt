package com.zenkit.video.domain

import com.zenkit.video.domain.subtitle.SubtitleFile

/** 本地视频数据来源：MediaStore 扫描与字幕读取。实现均为阻塞调用，由调用方切到 IO 线程。 */
interface VideoRepository {
    /** 扫描本地视频，按添加时间倒序；无权限或被系统限制时返回空列表。 */
    fun loadVideos(): List<VideoItem>

    /**
     * 查找与视频同名的外挂字幕（`.srt`），精确同名排在前面。
     * 尽力而为：Android 13+ 受作用域存储限制可能查不到，此时由用户手动选择字幕文件。
     */
    fun findSidecarSubtitles(video: VideoItem): List<SubtitleFile>

    /** 按 URI 读取字幕文本（已按 UTF-8 / GBK 等解码）；读不到或无法识别返回 null。 */
    fun loadSubtitleText(uri: String): String?

    /**
     * 请求删除视频文件。
     * Android 11+ 会返回 [VideoEditOutcome.ConfirmationRequired]（系统删除确认弹窗），用户确认后系统完成删除；
     * 旧系统直接删除并返回 [VideoEditOutcome.Completed] 或 [VideoEditOutcome.Failed]。
     */
    fun requestDeleteVideos(ids: List<Long>): VideoEditOutcome =
        VideoEditOutcome.Failed("当前数据源不支持删除或重命名")

    /**
     * 请求重命名视频文件（保留原扩展名，[newDisplayName] 为完整新文件名）。
     * Android 11+ 返回 [VideoEditOutcome.ConfirmationRequired]，用户确认后调用 [applyRename] 完成修改；
     * 旧系统直接修改并返回 [VideoEditOutcome.Completed] 或 [VideoEditOutcome.Failed]。
     */
    fun requestRenameVideo(id: Long, newDisplayName: String): VideoEditOutcome =
        VideoEditOutcome.Failed("当前数据源不支持删除或重命名")

    /** 在用户通过系统确认后，把新的文件名写入 MediaStore；成功返回 true。 */
    fun applyRename(id: Long, newDisplayName: String): Boolean = false
}
