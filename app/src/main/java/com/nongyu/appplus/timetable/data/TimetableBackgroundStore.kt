package com.nongyu.appplus.timetable.data

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import java.io.File

/**
 * 课表背景图片配置：本地图片文件路径 + 遮罩透明度。
 *
 * 选中的图片会复制到应用私有目录，避免依赖外部 URI 的临时授权；
 * 透明度存 SharedPreferences（0f..0.8f）。
 */
data class TimetableBackgroundConfig(
    val imagePath: String? = null,
    val scrimAlpha: Float = 0.35f,
)

class TimetableBackgroundStore(context: Context) {

    private val appCtx = context.applicationContext
    private val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val imageFile = File(appCtx.filesDir, IMAGE_FILE_NAME)

    fun load(): TimetableBackgroundConfig {
        val path = prefs.getString(KEY_IMAGE_PATH, null)
            ?.takeIf { it.isNotBlank() && File(it).exists() }
            ?: imageFile.takeIf { it.exists() }?.absolutePath
        val alpha = prefs.getFloat(KEY_SCRIM_ALPHA, 0.35f).coerceIn(0f, 0.8f)
        return TimetableBackgroundConfig(imagePath = path, scrimAlpha = alpha)
    }

    fun saveImageFromUri(uri: Uri): Boolean {
        return runCatching {
            appCtx.contentResolver.openInputStream(uri)?.use { input ->
                imageFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return false
            prefs.edit().putString(KEY_IMAGE_PATH, imageFile.absolutePath).apply()
            true
        }.getOrDefault(false)
    }

    fun saveScrimAlpha(alpha: Float) {
        prefs.edit().putFloat(KEY_SCRIM_ALPHA, alpha.coerceIn(0f, 0.8f)).apply()
    }

    fun clearImage() {
        imageFile.delete()
        prefs.edit().remove(KEY_IMAGE_PATH).apply()
    }

    private companion object {
        const val PREFS_NAME = "nongyu_timetable_background"
        const val KEY_IMAGE_PATH = "image_path"
        const val KEY_SCRIM_ALPHA = "scrim_alpha"
        const val IMAGE_FILE_NAME = "timetable_background.img"
    }
}

/** 课表背景配置的 Compose 响应式持有者（设置子页写入，课表页订阅）。 */
object TimetableBackgroundHolder {

    private val _config = mutableStateOf(TimetableBackgroundConfig())

    val config: State<TimetableBackgroundConfig> get() = _config

    fun initialize(context: Context) {
        _config.value = TimetableBackgroundStore(context).load()
    }

    fun set(value: TimetableBackgroundConfig) {
        _config.value = value
    }
}
