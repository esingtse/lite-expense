package com.esing.jizhang.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.IFlytekIatClient
import kotlinx.coroutines.delay
import java.io.File

/**
 * 讯飞在线语音输入面板。
 * 首次连接会请求麦克风权限，之后持续把 16k PCM 发送到讯飞 WebSocket，
 * 实时显示识别文字，最终结果交给 VoiceParser 解析。
 */
@Composable
fun VoiceInputDialog(
    onDismiss: () -> Unit,
    onRecognized: (String) -> Unit
) {
    val palette = AppTheme.colors
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val clientRef = remember { mutableStateOf<IFlytekIatClient?>(null) }
    var active by remember { mutableStateOf(true) }
    var connecting by remember { mutableStateOf(true) }
    var finishing by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var partialText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var permissionDenied by remember { mutableStateOf(false) }
    var connectedAtLeastOnce by remember { mutableStateOf(false) }

    fun stopClient() {
        clientRef.value?.stop()
        clientRef.value = null
    }

    fun startClient() {
        if (!active) return
        stopClient()
        connecting = true
        finishing = false
        listening = false
        partialText = ""
        error = null
        connectedAtLeastOnce = false
        val client = IFlytekIatClient(
            onReady = {
                mainHandler.post {
                    if (!active) return@post
                    connecting = false
                    connectedAtLeastOnce = true
                    listening = true
                }
            },
            onPartial = { text ->
                mainHandler.post {
                    if (!active) return@post
                    connecting = false
                    listening = true
                    partialText = text
                }
            },
            onFinal = { text ->
                mainHandler.post {
                    if (!active) return@post
                    stopClient()
                    if (text.isNotBlank()) {
                        onRecognized(text)
                        onDismiss()
                    } else {
                        listening = false
                        finishing = false
                        error = "没有听清，请再说一次"
                    }
                }
            },
            onError = { message ->
                mainHandler.post {
                    if (!active) return@post
                    stopClient()
                    connecting = false
                    listening = false
                    finishing = false
                    error = message
                }
            }
        )
        clientRef.value = client
        client.start()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDenied = false
            startClient()
        } else {
            permissionDenied = true
            connecting = false
            error = "需要麦克风权限才能使用语音记账"
        }
    }

    LaunchedEffect(Unit) {
        // 清理旧版 Vosk 离线模型缓存，避免继续占用空间
        runCatching {
            File(context.getExternalFilesDir(null), "vosk-model-cn").deleteRecursively()
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startClient()
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(finishing) {
        if (!finishing) return@LaunchedEffect
        delay(6000)
        if (finishing && error == null) {
            stopClient()
            finishing = false
            listening = false
            error = "识别超时，请检查网络后重试"
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            active = false
            stopClient()
        }
    }

    BackHandler {
        active = false
        stopClient()
        onDismiss()
    }

    fun openSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        )
        runCatching { context.startActivity(intent) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    active = false
                    stopClient()
                    onDismiss()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(26.dp),
            color = Color.White,
            shadowElevation = 24.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFF2F4F7))
                        .clickable {
                            active = false
                            stopClient()
                            onDismiss()
                        }
                        .align(Alignment.End),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "关闭",
                        tint = palette.muted,
                        modifier = Modifier.size(17.dp)
                    )
                }

                if (connecting) {
                    Spacer(Modifier.height(18.dp))
                    CircularProgressIndicator(
                        modifier = Modifier.size(54.dp),
                        color = palette.brand,
                        strokeWidth = 4.dp
                    )
                    Spacer(Modifier.height(18.dp))
                    Text(
                        "正在连接讯飞语音…",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "请保持网络畅通",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                    TextButton(onClick = {
                        active = false
                        stopClient()
                        onDismiss()
                    }) {
                        Text("取消", color = palette.muted)
                    }
                } else if (error != null) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(palette.expense.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = palette.expense,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = if (permissionDenied) "需要麦克风权限" else "语音识别没有完成",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        error ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                error = null
                                permissionDenied = false
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    startClient()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.brand)
                        ) {
                            Text("重试")
                        }
                        if (permissionDenied) {
                            Button(
                                onClick = ::openSettings,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.brandSoft),
                            ) {
                                Text("打开设置", color = palette.brandDeep)
                            }
                        }
                        TextButton(onClick = {
                            active = false
                            stopClient()
                            onDismiss()
                        }) {
                            Text("关闭", color = palette.muted)
                        }
                    }
                } else {
                    val transition = rememberInfiniteTransition(label = "voicePulse")
                    val scale by transition.animateFloat(
                        initialValue = 0.94f,
                        targetValue = 1.06f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(750),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "micScale"
                    )
                    Spacer(Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(CircleShape)
                            .background(palette.brand),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Mic,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(40.dp)
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        when {
                            finishing -> "正在识别…"
                            listening -> "正在聆听…"
                            else -> "准备中…"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.ink
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "试着说：午餐三十五块五",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.muted
                    )
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = Color(0xFFF5F7F9),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = partialText.ifBlank { "请说出金额和用途" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (partialText.isBlank()) palette.muted else palette.ink,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TextButton(
                            onClick = {
                                active = false
                                stopClient()
                                onDismiss()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("取消", color = palette.muted)
                        }
                        Button(
                            onClick = {
                                if (finishing) return@Button
                                finishing = true
                                listening = false
                                clientRef.value?.finish()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.brand),
                            enabled = connectedAtLeastOnce || listening
                        ) {
                            Text("完成", color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
