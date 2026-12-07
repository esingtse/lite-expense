package com.esing.jizhang.util

import android.content.Context
import android.speech.SpeechRecognizer
import com.esing.jizhang.BuildConfig

enum class VoiceEngine(val label: String) {
    SYSTEM("系统语音"),
    IFLYTEK("讯飞在线")
}

object VoiceEnginePrefs {
    private const val PREFS = "voice_prefs"
    private const val KEY_ENGINE = "engine"

    fun get(context: Context): VoiceEngine {
        val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ENGINE, null)
        if (name != null) {
            runCatching { VoiceEngine.valueOf(name) }.getOrNull()?.let { return it }
        }
        // 首次使用：系统识别可用就用系统；否则回落到已配置的讯飞，避免直接报错
        return when {
            SpeechRecognizer.isRecognitionAvailable(context) -> VoiceEngine.SYSTEM
            isIFlytekConfigured() -> VoiceEngine.IFLYTEK
            else -> VoiceEngine.SYSTEM
        }
    }

    fun set(context: Context, engine: VoiceEngine) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ENGINE, engine.name).apply()
    }

    /** 讯飞密钥从本地 local.properties 注入，仓库里默认为空。 */
    fun isIFlytekConfigured(): Boolean =
        BuildConfig.IFLYTEK_APP_ID.isNotBlank() &&
            BuildConfig.IFLYTEK_API_KEY.isNotBlank() &&
            BuildConfig.IFLYTEK_API_SECRET.isNotBlank()
}
