package com.zenkit.video.domain

/** 常见英文目录名到中文名的映射；未命中的保留原名，空名归为「其他」。 */
object VideoFolderLabels {
    const val OTHER = "其他"

    private val labels: Map<String, String> = mapOf(
        "camera" to "相机",
        "dcim" to "相机",
        "screenshots" to "截图",
        "screenshot" to "截图",
        "screenrecord" to "录屏",
        "screenrecords" to "录屏",
        "screenrecorder" to "录屏",
        "screen_recorder" to "录屏",
        "movies" to "电影",
        "movie" to "电影",
        "video" to "视频",
        "videos" to "视频",
        "download" to "下载",
        "downloads" to "下载",
        "weixin" to "微信",
        "wechat" to "微信",
        "micromsg" to "微信",
        "qq" to "QQ",
        "tencent" to "腾讯",
        "com.tencent.mm" to "微信",
        "douyin" to "抖音",
        "aweme" to "抖音",
        "bilibili" to "哔哩哔哩",
        "iqiyi" to "爱奇艺",
        "youku" to "优酷",
        "kuaishou" to "快手",
        "gifshow" to "快手",
        "xiaohongshu" to "小红书",
        "telegram" to "Telegram",
        "whatsapp" to "WhatsApp",
        "recordings" to "录音/录屏",
    )

    fun displayName(rawName: String?): String {
        val name = rawName?.trim().orEmpty()
        if (name.isEmpty()) return OTHER
        return labels[name.lowercase()] ?: name
    }
}
