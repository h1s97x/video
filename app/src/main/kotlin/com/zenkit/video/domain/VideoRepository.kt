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
}
