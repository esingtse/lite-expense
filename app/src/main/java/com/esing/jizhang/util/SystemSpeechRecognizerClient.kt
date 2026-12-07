package com.esing.jizhang.util

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log

interface VoiceRecognizer {
    fun start()
    fun finish()
    fun stop()
}

/**
 * 使用 Android 系统语音识别服务（Google/厂商引擎）。
 * 免费、不需要 API Key；实际效果取决于手机安装的识别引擎。
 */
class SystemSpeechRecognizerClient(
    private val context: Context,
    private val onReady: () -> Unit,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onError: (String) -> Unit
) : VoiceRecognizer {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var stopped = false
    private var finalDelivered = false

    override fun start() {
        stopped = false
        finalDelivered = false
        mainHandler.post {
            if (stopped) return@post
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                deliverError("系统没有可用的语音识别服务，请在「我的 → 语音识别」里切换到讯飞在线")
                return@post
            }
            release()
            val instance = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = instance
            instance.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (!stopped) onReady()
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) = Unit

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() = Unit

                override fun onError(error: Int) {
                    if (stopped) return
                    Log.w(TAG, "system speech error=$error")
                    deliverError(messageFor(error))
                    release()
                }

                override fun onResults(results: Bundle?) {
                    if (stopped) return
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    deliverFinal(text)
                    release()
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    if (stopped) return
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (text.isNotBlank()) onPartial(text)
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-CN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            }
            runCatching { instance.startListening(intent) }
                .onFailure {
                    deliverError("无法启动系统语音识别：${it.message ?: "未知错误"}")
                    release()
                }
        }
    }

    override fun finish() {
        mainHandler.post {
            runCatching { recognizer?.stopListening() }
        }
    }

    override fun stop() {
        stopped = true
        mainHandler.post { release() }
    }

    private fun deliverFinal(text: String) {
        if (finalDelivered) return
        finalDelivered = true
        if (text.isBlank()) onError("没有听清，请再说一次") else onFinal(text)
    }

    private fun deliverError(message: String) {
        if (finalDelivered) return
        stopped = true
        onError(message)
    }

    private fun release() {
        val instance = recognizer ?: return
        recognizer = null
        runCatching { instance.cancel() }
        runCatching { instance.destroy() }
    }

    private fun messageFor(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "录音失败，请检查麦克风"
        SpeechRecognizer.ERROR_CLIENT -> "语音识别已取消"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "需要麦克风权限才能使用语音记账"
        SpeechRecognizer.ERROR_NETWORK -> "网络异常，系统语音识别失败"
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "网络超时，系统语音识别失败"
        SpeechRecognizer.ERROR_NO_MATCH -> "没有听清，请再说一次"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "系统语音识别服务忙，请稍后重试"
        SpeechRecognizer.ERROR_SERVER -> "系统语音服务异常，请稍后重试"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "没有检测到说话，请再说一次"
        else -> "系统语音识别失败（错误码 $error）"
    }

    private companion object {
        const val TAG = "SystemSpeech"
    }
}
