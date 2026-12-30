package com.zenkit.video.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 手写矢量图标（24dp 视口，1.9 描边 / 纯填充两种风格）。
 * 不依赖 material-icons 扩展包，保持依赖精简；着色统一走 Icon(tint = ...)。
 */
object VideoIcons {

    private fun strokeIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }.build()

    private fun fillIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathBuilder = block,
            )
        }.build()

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx, cy - r)
        arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, cx, cy + r)
        arcTo(r, r, 0f, isMoreThanHalf = false, isPositiveArc = true, cx, cy - r)
        close()
    }

    val Back: ImageVector by lazy {
        strokeIcon("Back") {
            moveTo(15f, 5f)
            lineTo(8f, 12f)
            lineTo(15f, 19f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("ChevronRight") {
            moveTo(9f, 5f)
            lineTo(16f, 12f)
            lineTo(9f, 19f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("Close") {
            moveTo(6f, 6f)
            lineTo(18f, 18f)
            moveTo(18f, 6f)
            lineTo(6f, 18f)
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("Check") {
            moveTo(5f, 12.5f)
            lineTo(10f, 17.5f)
            lineTo(19f, 7f)
        }
    }

    /** 放大镜：搜索入口。 */
    val Search: ImageVector by lazy {
        strokeIcon("Search") {
            moveTo(10.5f, 4f)
            arcTo(6.5f, 6.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.5f, 17f)
            arcTo(6.5f, 6.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 10.5f, 4f)
            close()
            moveTo(15.4f, 15.4f)
            lineTo(20f, 20f)
        }
    }

    /** 顺时针环形箭头：刷新 / 重试。 */
    val Refresh: ImageVector by lazy {
        strokeIcon("Refresh") {
            // 以 (12,12) 为圆心、半径 7.5 的 270° 圆弧，缺口留在右上
            moveTo(17.3f, 17.3f)
            arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 17.3f, 6.7f)
            moveTo(13.6f, 6.2f)
            lineTo(17.3f, 6.7f)
            lineTo(17.0f, 10.4f)
        }
    }

    /** 文件夹：目录页签与空状态。 */
    val Folder: ImageVector by lazy {
        strokeIcon("Folder") {
            moveTo(3.5f, 18.2f)
            lineTo(3.5f, 6.8f)
            curveTo(3.5f, 6.0f, 4.1f, 5.4f, 4.9f, 5.4f)
            lineTo(9.0f, 5.4f)
            curveTo(9.4f, 5.4f, 9.8f, 5.6f, 10.0f, 5.9f)
            lineTo(11.4f, 8.0f)
            lineTo(19.1f, 8.0f)
            curveTo(19.9f, 8.0f, 20.5f, 8.6f, 20.5f, 9.4f)
            lineTo(20.5f, 18.2f)
            curveTo(20.5f, 19.0f, 19.9f, 19.6f, 19.1f, 19.6f)
            lineTo(4.9f, 19.6f)
            curveTo(4.1f, 19.6f, 3.5f, 19.0f, 3.5f, 18.2f)
            close()
        }
    }

    /** 时钟：最近播放页签。 */
    val Clock: ImageVector by lazy {
        strokeIcon("Clock") {
            circle(12f, 12f, 8.5f)
            moveTo(12f, 7.5f)
            lineTo(12f, 12f)
            lineTo(15.5f, 14f)
        }
    }

    /** 秒表轮廓 + 顶部按键 + 表针：睡眠定时入口。 */
    val Timer: ImageVector by lazy {
        strokeIcon("Timer") {
            circle(12f, 13.2f, 8f)
            moveTo(12f, 9.2f)
            lineTo(12f, 13.2f)
            lineTo(15f, 15f)
            moveTo(9.5f, 3f)
            lineTo(14.5f, 3f)
        }
    }

    /** 影片框 + 播放三角：全部页签与视频占位。 */
    val Film: ImageVector by lazy {
        strokeIcon("Film") {
            moveTo(6.5f, 4.5f)
            lineTo(17.5f, 4.5f)
            curveTo(18.9f, 4.5f, 20f, 5.6f, 20f, 7f)
            lineTo(20f, 17f)
            curveTo(20f, 18.4f, 18.9f, 19.5f, 17.5f, 19.5f)
            lineTo(6.5f, 19.5f)
            curveTo(5.1f, 19.5f, 4f, 18.4f, 4f, 17f)
            lineTo(4f, 7f)
            curveTo(4f, 5.6f, 5.1f, 4.5f, 6.5f, 4.5f)
            close()
            moveTo(10.3f, 9.3f)
            lineTo(15.6f, 12f)
            lineTo(10.3f, 14.7f)
            close()
        }
    }

    val Play: ImageVector by lazy {
        fillIcon("Play") {
            moveTo(8f, 5f)
            lineTo(19f, 12f)
            lineTo(8f, 19f)
            close()
        }
    }

    val Pause: ImageVector by lazy {
        fillIcon("Pause") {
            moveTo(7f, 5f)
            lineTo(10.4f, 5f)
            lineTo(10.4f, 19f)
            lineTo(7f, 19f)
            close()
            moveTo(13.6f, 5f)
            lineTo(17f, 5f)
            lineTo(17f, 19f)
            lineTo(13.6f, 19f)
            close()
        }
    }

    val SkipNext: ImageVector by lazy {
        fillIcon("SkipNext") {
            moveTo(6f, 5.5f)
            lineTo(15f, 12f)
            lineTo(6f, 18.5f)
            close()
            moveTo(16.4f, 5.6f)
            lineTo(18.8f, 5.6f)
            lineTo(18.8f, 18.4f)
            lineTo(16.4f, 18.4f)
            close()
        }
    }

    val SkipPrevious: ImageVector by lazy {
        fillIcon("SkipPrevious") {
            moveTo(18f, 5.5f)
            lineTo(9f, 12f)
            lineTo(18f, 18.5f)
            close()
            moveTo(7.6f, 5.6f)
            lineTo(5.2f, 5.6f)
            lineTo(5.2f, 18.4f)
            lineTo(7.6f, 18.4f)
            close()
        }
    }

    /** 屏幕旋转：环形箭头 + 中间的小屏幕。 */
    val Rotate: ImageVector by lazy {
        strokeIcon("Rotate") {
            moveTo(17.3f, 17.3f)
            arcTo(7.5f, 7.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 17.3f, 6.7f)
            moveTo(13.6f, 6.2f)
            lineTo(17.3f, 6.7f)
            lineTo(17.0f, 10.4f)
            moveTo(9.9f, 10.1f)
            lineTo(14.1f, 10.1f)
            lineTo(14.1f, 13.9f)
            lineTo(9.9f, 13.9f)
            close()
        }
    }

    /** 画中画：大圆角框 + 右下角小窗口。 */
    val Pip: ImageVector by lazy {
        strokeIcon("Pip") {
            moveTo(6.5f, 4f)
            lineTo(17.5f, 4f)
            curveTo(18.9f, 4f, 20f, 5.1f, 20f, 6.5f)
            lineTo(20f, 17.5f)
            curveTo(20f, 18.9f, 18.9f, 20f, 17.5f, 20f)
            lineTo(6.5f, 20f)
            curveTo(5.1f, 20f, 4f, 18.9f, 4f, 17.5f)
            lineTo(4f, 6.5f)
            curveTo(4f, 5.1f, 5.1f, 4f, 6.5f, 4f)
            close()
            moveTo(12.6f, 12.6f)
            lineTo(17f, 12.6f)
            lineTo(17f, 16.2f)
            lineTo(12.6f, 16.2f)
            close()
        }
    }

    /** 字幕：圆角框 + 两行文字线。 */
    val Caption: ImageVector by lazy {
        strokeIcon("Caption") {
            moveTo(6.5f, 5f)
            lineTo(17.5f, 5f)
            curveTo(18.9f, 5f, 20f, 6.1f, 20f, 7.5f)
            lineTo(20f, 16.5f)
            curveTo(20f, 17.9f, 18.9f, 19f, 17.5f, 19f)
            lineTo(6.5f, 19f)
            curveTo(5.1f, 19f, 4f, 17.9f, 4f, 16.5f)
            lineTo(4f, 7.5f)
            curveTo(4f, 6.1f, 5.1f, 5f, 6.5f, 5f)
            close()
            moveTo(7.5f, 11.3f)
            lineTo(16.5f, 11.3f)
            moveTo(7.5f, 14.7f)
            lineTo(12.8f, 14.7f)
        }
    }

    /** 播放队列：三行列表 + 圆点。 */
    val Queue: ImageVector by lazy {
        strokeIcon("Queue") {
            moveTo(8.5f, 6.5f)
            lineTo(20f, 6.5f)
            moveTo(8.5f, 12f)
            lineTo(20f, 12f)
            moveTo(8.5f, 17.5f)
            lineTo(20f, 17.5f)
            moveTo(4.1f, 6.5f)
            lineTo(4.5f, 6.5f)
            moveTo(4.1f, 12f)
            lineTo(4.5f, 12f)
            moveTo(4.1f, 17.5f)
            lineTo(4.5f, 17.5f)
        }
    }

    /** 列表循环：上下两条带箭头的回环。 */
    val RepeatAll: ImageVector by lazy {
        strokeIcon("RepeatAll") {
            moveTo(4.5f, 11.5f)
            lineTo(4.5f, 9.5f)
            curveTo(4.5f, 8.4f, 5.4f, 7.5f, 6.5f, 7.5f)
            lineTo(17f, 7.5f)
            moveTo(14.6f, 5.1f)
            lineTo(17.2f, 7.5f)
            lineTo(14.6f, 9.9f)
            moveTo(19.5f, 12.5f)
            lineTo(19.5f, 14.5f)
            curveTo(19.5f, 15.6f, 18.6f, 16.5f, 17.5f, 16.5f)
            lineTo(7f, 16.5f)
            moveTo(9.4f, 14.1f)
            lineTo(6.8f, 16.5f)
            lineTo(9.4f, 18.9f)
        }
    }

    /** 单曲循环：列表循环 + 中间的数字 1。 */
    val RepeatOne: ImageVector by lazy {
        strokeIcon("RepeatOne") {
            moveTo(4.5f, 11.5f)
            lineTo(4.5f, 9.5f)
            curveTo(4.5f, 8.4f, 5.4f, 7.5f, 6.5f, 7.5f)
            lineTo(17f, 7.5f)
            moveTo(14.6f, 5.1f)
            lineTo(17.2f, 7.5f)
            lineTo(14.6f, 9.9f)
            moveTo(19.5f, 12.5f)
            lineTo(19.5f, 14.5f)
            curveTo(19.5f, 15.6f, 18.6f, 16.5f, 17.5f, 16.5f)
            lineTo(7f, 16.5f)
            moveTo(9.4f, 14.1f)
            lineTo(6.8f, 16.5f)
            lineTo(9.4f, 18.9f)
            moveTo(11.2f, 11.6f)
            lineTo(12.4f, 10.7f)
            lineTo(12.4f, 14.3f)
        }
    }

    /** 扬声器：音量。 */
    val Speaker: ImageVector by lazy {
        strokeIcon("Speaker") {
            moveTo(4f, 9.5f)
            lineTo(7.2f, 9.5f)
            lineTo(11.5f, 6f)
            lineTo(11.5f, 18f)
            lineTo(7.2f, 14.5f)
            lineTo(4f, 14.5f)
            close()
            moveTo(15f, 9.2f)
            curveTo(16.4f, 10.2f, 16.4f, 13.8f, 15f, 14.8f)
            moveTo(17.6f, 6.8f)
            curveTo(20.2f, 9f, 20.2f, 15f, 17.6f, 17.2f)
        }
    }

    /** 挂锁：锁定触控（防误触）与目录加锁入口。 */
    val Lock: ImageVector by lazy {
        strokeIcon("Lock") {
            // 锁体
            moveTo(6f, 11f)
            lineTo(18f, 11f)
            lineTo(18f, 20f)
            lineTo(6f, 20f)
            close()
            // 锁梁
            moveTo(8.5f, 11f)
            lineTo(8.5f, 8f)
            arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.5f, 8f)
            lineTo(15.5f, 11f)
            // 钥匙孔
            moveTo(12f, 14.5f)
            lineTo(12f, 16.5f)
        }
    }

    /** 开锁：目录已加锁且本次会话已解锁时的解除加锁按钮。 */
    val Unlock: ImageVector by lazy {
        strokeIcon("Unlock") {
            // 锁体
            moveTo(6f, 11f)
            lineTo(18f, 11f)
            lineTo(18f, 20f)
            lineTo(6f, 20f)
            close()
            // 打开的锁梁：右柱连在锁体上，左端抬起留出缺口
            moveTo(8.5f, 8.5f)
            lineTo(8.5f, 7.5f)
            arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.5f, 7.5f)
            lineTo(15.5f, 11f)
            // 钥匙孔
            moveTo(12f, 14.5f)
            lineTo(12f, 16.5f)
        }
    }

    /** 铅笔：重命名。 */
    val Edit: ImageVector by lazy {
        strokeIcon("Edit") {
            moveTo(4.5f, 19.5f)
            lineTo(5.2f, 15.6f)
            lineTo(15.6f, 5.2f)
            lineTo(18.8f, 8.4f)
            lineTo(8.4f, 18.8f)
            close()
            moveTo(13.6f, 7.2f)
            lineTo(16.8f, 10.4f)
        }
    }

    /** 垃圾桶：删除。 */
    val Delete: ImageVector by lazy {
        strokeIcon("Delete") {
            moveTo(4.5f, 7f)
            lineTo(19.5f, 7f)
            moveTo(9.2f, 7f)
            lineTo(9.2f, 4.8f)
            lineTo(14.8f, 4.8f)
            lineTo(14.8f, 7f)
            moveTo(6.5f, 7f)
            lineTo(7.4f, 19.2f)
            lineTo(16.6f, 19.2f)
            lineTo(17.5f, 7f)
            moveTo(10.2f, 10.4f)
            lineTo(10.2f, 15.8f)
            moveTo(13.8f, 10.4f)
            lineTo(13.8f, 15.8f)
        }
    }

    /** 多选管理：两条带勾选标记的列表项。 */
    val Manage: ImageVector by lazy {
        strokeIcon("Manage") {
            moveTo(4.5f, 7f)
            lineTo(6f, 8.5f)
            lineTo(8.6f, 5.6f)
            moveTo(11.5f, 7f)
            lineTo(19.5f, 7f)
            moveTo(4.5f, 16.5f)
            lineTo(6f, 18f)
            lineTo(8.6f, 15.1f)
            moveTo(11.5f, 16.5f)
            lineTo(19.5f, 16.5f)
        }
    }

    /** 太阳：亮度。 */
    val Sun: ImageVector by lazy {
        strokeIcon("Sun") {
            circle(12f, 12f, 4f)
            moveTo(12f, 2.6f)
            lineTo(12f, 4.8f)
            moveTo(12f, 19.2f)
            lineTo(12f, 21.4f)
            moveTo(2.6f, 12f)
            lineTo(4.8f, 12f)
            moveTo(19.2f, 12f)
            lineTo(21.4f, 12f)
            moveTo(5.3f, 5.3f)
            lineTo(6.9f, 6.9f)
            moveTo(17.1f, 17.1f)
            lineTo(18.7f, 18.7f)
            moveTo(18.7f, 5.3f)
            lineTo(17.1f, 6.9f)
            moveTo(6.9f, 17.1f)
            lineTo(5.3f, 18.7f)
        }
    }
}
