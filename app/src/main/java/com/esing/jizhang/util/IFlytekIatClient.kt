package com.esing.jizhang.util

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Base64
import android.util.Log
import com.esing.jizhang.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.TreeMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * 讯飞流式语音听写（WebSocket）。
 * 负责签名、连接、采集 16k/16bit 单声道 PCM 并按帧发送，汇总动态修正后的文字。
 */
class IFlytekIatClient(
    private val onReady: () -> Unit,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onError: (String) -> Unit
) : VoiceRecognizer {
    companion object {
        private const val TAG = "IFlytekIat"
        private const val HOST = "iat-api.xfyun.cn"
        private val APP_ID = BuildConfig.IFLYTEK_APP_ID
        private val API_KEY = BuildConfig.IFLYTEK_API_KEY
        private val API_SECRET = BuildConfig.IFLYTEK_API_SECRET
        private val client = OkHttpClient.Builder().build()
    }

    private var webSocket: WebSocket? = null
    private var audioRecord: AudioRecord? = null
    private var audioThread: Thread? = null
    private val sentences = TreeMap<Int, String>()
    @Volatile private var stopped = false
    @Volatile private var finalDelivered = false
    private var firstFrame = true

    override fun start() {
        val url = try {
            buildUrl()
        } catch (e: Exception) {
            onError("语音服务初始化失败：${e.message ?: "请重试"}")
            return
        }
        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                startRecording()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMessage(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (stopped) return
                Log.w(TAG, "websocket failure", t)
                onError("语音连接失败：${t.message ?: "请检查网络"}")
                stop()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (stopped || finalDelivered) return
                val text = currentText()
                if (text.isNotBlank()) deliverFinal(text) else onError("语音连接已关闭")
                stop()
            }
        })
    }

    /** 用户主动结束时发送最后一帧，等待服务端返回最终结果。 */
    override fun finish() {
        if (stopped) return
        stopRecording()
        val socket = webSocket ?: return
        socket.send(
            JSONObject().put(
                "data",
                JSONObject()
                    .put("status", 2)
                    .put("format", "audio/L16;rate=16000")
                    .put("encoding", "raw")
                    .put("audio", "")
            ).toString()
        )
    }

    override fun stop() {
        stopped = true
        stopRecording()
        runCatching { webSocket?.close(1000, "close") }
        webSocket = null
    }

    private fun buildUrl(): String {
        val date = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss z", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("GMT")
        }.format(Date())
        val origin = "host: $HOST\ndate: $date\nGET /v2/iat HTTP/1.1"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(API_SECRET.toByteArray(), "HmacSHA256"))
        val signature = Base64.encodeToString(mac.doFinal(origin.toByteArray()), Base64.NO_WRAP)
        val authorization = Base64.encodeToString(
            "api_key=\"$API_KEY\", algorithm=\"hmac-sha256\", headers=\"host date request-line\", signature=\"$signature\""
                .toByteArray(),
            Base64.NO_WRAP
        )
        return "wss://$HOST/v2/iat?authorization=${URLEncoder.encode(authorization, "UTF-8")}" +
            "&date=${URLEncoder.encode(date, "UTF-8")}&host=$HOST"
    }

    private fun startRecording() {
        if (stopped || audioRecord != null) return
        val minBuffer = AudioRecord.getMinBufferSize(
            16000,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuffer <= 0) {
            onError("麦克风不可用")
            stop()
            return
        }
        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                16000,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer, 1280 * 4)
            )
        }.getOrNull()
        if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder?.release() }
            onError("麦克风初始化失败")
            stop()
            return
        }
        audioRecord = recorder
        recorder.startRecording()
        firstFrame = true
        audioThread = Thread {
            val buffer = ByteArray(1280)
            try {
                while (!stopped) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        val bytes = if (read == buffer.size) buffer else buffer.copyOf(read)
                        sendAudio(bytes, if (firstFrame) 0 else 1)
                        firstFrame = false
                    } else if (read < 0) {
                        break
                    }
                }
            } catch (e: Exception) {
                if (!stopped) onError("录音失败：${e.message ?: "请重试"}")
            }
        }.apply { start() }
        Log.d(TAG, "recording started, minBuffer=$minBuffer")
        onReady()
    }

    private fun sendAudio(bytes: ByteArray, status: Int) {
        val socket = webSocket ?: return
        val data = JSONObject()
            .put("status", status)
            .put("format", "audio/L16;rate=16000")
            .put("encoding", "raw")
            .put("audio", Base64.encodeToString(bytes, Base64.NO_WRAP))
        val root = JSONObject().put("data", data)
        if (status == 0) {
        root.put("common", JSONObject().put("app_id", APP_ID))
            root.put(
                "business",
                JSONObject()
                    .put("language", "zh_cn")
                    .put("domain", "iat")
                    .put("accent", "mandarin")
                    .put("vad_eos", 3000)
                    .put("dwa", "wpgs")
            )
            Log.d(TAG, "first audio frame sent")
        }
        socket.send(root.toString())
    }

    private fun handleMessage(text: String) {
        if (stopped) return
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return
        val code = root.optInt("code", -1)
        if (code != 0) {
            onError("讯飞语音错误 $code：${root.optString("message").ifBlank { "请重试" }}")
            stop()
            return
        }
        val data = root.optJSONObject("data") ?: return
        val result = data.optJSONObject("result")
        if (result != null) {
            val sn = result.optInt("sn", sentences.size + 1)
            val pgs = result.optString("pgs")
            val rg = result.optJSONArray("rg")
            if (pgs == "rpl" && rg != null) {
                val start = rg.optInt(0)
                val end = rg.optInt(1)
                sentences.keys.filter { it in start..end }.forEach { sentences.remove(it) }
            }
            val ws = result.optJSONArray("ws")
            if (ws != null && ws.length() > 0) {
                val builder = StringBuilder()
                for (i in 0 until ws.length()) {
                    val word = ws.optJSONObject(i)
                        ?.optJSONArray("cw")
                        ?.optJSONObject(0)
                        ?.optString("w")
                        .orEmpty()
                    builder.append(word)
                }
                if (builder.isNotEmpty()) sentences[sn] = builder.toString()
            }
        }
        val current = currentText()
        if (current.isNotBlank()) onPartial(current)
        Log.d(TAG, "partial=$current status=${data.optInt("status", 0)}")
        if (data.optInt("status", 0) == 2) {
            stopRecording()
            deliverFinal(current)
            stop()
        }
    }

    private fun currentText(): String = sentences.values.joinToString("")

    private fun deliverFinal(text: String) {
        if (finalDelivered) return
        finalDelivered = true
        Log.d(TAG, "final=$text")
        if (text.isBlank()) onError("没有听清，请再说一次") else onFinal(text)
    }

    private fun stopRecording() {
        val recorder = audioRecord
        audioRecord = null
        if (recorder != null) {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
        }
        audioThread?.interrupt()
        audioThread = null
    }
}
