package com.zenkit.video.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class VideoFolderLabelsTest {

    @Test
    fun mapsCommonEnglishFolderNames() {
        assertEquals("相机", VideoFolderLabels.displayName("Camera"))
        assertEquals("截图", VideoFolderLabels.displayName("Screenshots"))
        assertEquals("录屏", VideoFolderLabels.displayName("ScreenRecord"))
        assertEquals("电影", VideoFolderLabels.displayName("Movies"))
        assertEquals("下载", VideoFolderLabels.displayName("Download"))
        assertEquals("微信", VideoFolderLabels.displayName("WeiXin"))
        assertEquals("微信", VideoFolderLabels.displayName("MicroMsg"))
        assertEquals("QQ", VideoFolderLabels.displayName("QQ"))
        assertEquals("抖音", VideoFolderLabels.displayName("douyin"))
        assertEquals("哔哩哔哩", VideoFolderLabels.displayName("bilibili"))
    }

    @Test
    fun keepsUnknownNamesAndFallsBackForBlank() {
        assertEquals("MyTrip2026", VideoFolderLabels.displayName("MyTrip2026"))
        assertEquals("其他", VideoFolderLabels.displayName(""))
        assertEquals("其他", VideoFolderLabels.displayName("   "))
        assertEquals("其他", VideoFolderLabels.displayName(null))
    }

    @Test
    fun mapsAdditionalPlatformFoldersCaseInsensitively() {
        assertEquals("相机", VideoFolderLabels.displayName("  DCIM  "))
        assertEquals("录屏", VideoFolderLabels.displayName("screen_recorder"))
        assertEquals("视频", VideoFolderLabels.displayName("Videos"))
        assertEquals("电影", VideoFolderLabels.displayName("MOVIE"))
        assertEquals("微信", VideoFolderLabels.displayName("com.tencent.mm"))
        assertEquals("腾讯", VideoFolderLabels.displayName("Tencent"))
        assertEquals("抖音", VideoFolderLabels.displayName("Aweme"))
        assertEquals("快手", VideoFolderLabels.displayName("GifShow"))
        assertEquals("小红书", VideoFolderLabels.displayName("Xiaohongshu"))
        assertEquals("爱奇艺", VideoFolderLabels.displayName("iQiyi"))
        assertEquals("优酷", VideoFolderLabels.displayName("youku"))
        assertEquals("Telegram", VideoFolderLabels.displayName("telegram"))
        assertEquals("WhatsApp", VideoFolderLabels.displayName("WHATSAPP"))
        assertEquals("录音/录屏", VideoFolderLabels.displayName("Recordings"))
    }
}
