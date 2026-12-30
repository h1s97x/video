package com.zenkit.video.domain

/** 视频删除 / 重命名的执行结果。 */
sealed interface VideoEditOutcome {
    /** 已直接完成（旧系统或本应用可直接修改的文件）。 */
    data object Completed : VideoEditOutcome

    /**
     * 需要用户通过系统弹窗确认。
     * [token] 为平台确认令牌（Android 11+ 为 PendingIntent），由界面层交给系统弹窗，结果再回传 ViewModel。
     */
    data class ConfirmationRequired(val token: Any) : VideoEditOutcome

    /** 操作失败，[message] 面向用户展示。 */
    data class Failed(val message: String) : VideoEditOutcome
}

/** 重命名输入校验结果。 */
sealed interface RenameCheck {
    /** 名称合法：保留原扩展名后的最终文件名与去空白后的基础名。 */
    data class Valid(val baseName: String, val displayName: String) : RenameCheck

    /** 与当前名称相同，无需修改。 */
    data object Unchanged : RenameCheck

    /** 名称非法，[message] 可直接展示给用户。 */
    data class Invalid(val message: String) : RenameCheck
}

/** 视频重命名规则：只改基础名并保留原扩展名，避免改变 MIME 类型与播放器识别。 */
object VideoRename {
    const val MAX_BASE_LENGTH = 120
    const val ERROR_EMPTY = "名称不能为空"
    const val ERROR_TOO_LONG = "名称不能超过 $MAX_BASE_LENGTH 个字符"
    const val ERROR_ILLEGAL = "名称不能包含 / \\ : * ? \" < > | 或控制字符"
    const val ERROR_DOT = "名称不能以 . 开头或结尾"

    private val illegalChars = charArrayOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')

    /** 取文件扩展名（含点）；没有扩展名或以点开头的隐藏文件返回空串。 */
    fun extensionOf(displayName: String): String {
        val name = displayName.trim()
        val dot = name.lastIndexOf('.')
        return if (dot > 0 && dot < name.length - 1) name.substring(dot) else ""
    }

    /** 取不含扩展名的基础名。 */
    fun baseNameOf(displayName: String): String {
        val name = displayName.trim()
        val ext = extensionOf(name)
        return if (ext.isEmpty()) name else name.dropLast(ext.length)
    }

    /**
     * 校验用户输入的新名称。
     * 若用户把扩展名也一起输入（如 `新名字.mp4`），会先剥掉原扩展名再拼接，避免出现双扩展名。
     */
    fun check(input: String, originalDisplayName: String): RenameCheck {
        val ext = extensionOf(originalDisplayName)
        var base = input.trim()
        if (base.isEmpty()) return RenameCheck.Invalid(ERROR_EMPTY)
        if (base.any { it in illegalChars || it.code < 0x20 }) return RenameCheck.Invalid(ERROR_ILLEGAL)
        if (ext.isNotEmpty() && base.length > ext.length && base.endsWith(ext, ignoreCase = true)) {
            base = base.dropLast(ext.length).trim()
        }
        if (base.isEmpty()) return RenameCheck.Invalid(ERROR_EMPTY)
        if (base.length > MAX_BASE_LENGTH) return RenameCheck.Invalid(ERROR_TOO_LONG)
        if (base.startsWith('.') || base.endsWith('.')) return RenameCheck.Invalid(ERROR_DOT)
        if (base == baseNameOf(originalDisplayName)) return RenameCheck.Unchanged
        return RenameCheck.Valid(baseName = base, displayName = base + ext)
    }
}
