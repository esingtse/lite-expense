package com.esing.jizhang.ui.components

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esing.jizhang.ui.theme.AppTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 左滑露出右侧删除按钮：
 * 第一次点击按钮进入「确认删除」加强提示，第二次点击才真正删除，全程不使用弹窗。
 */
@Composable
fun SwipeToDeleteRow(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RectangleShape,
    stateKey: Any? = null,
    controlledOpen: Boolean? = null,
    onOpenChanged: ((Boolean) -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val palette = AppTheme.colors
    val density = LocalDensity.current
    val actionWidth = 92.dp
    val actionPx = with(density) { actionWidth.toPx() }
    var offsetPx by remember(stateKey) { mutableFloatStateOf(0f) }
    var open by remember(stateKey) { mutableStateOf(false) }
    var armed by remember(stateKey) { mutableStateOf(false) }
    var settleJob by remember(stateKey) { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val barrierInteraction = remember { MutableInteractionSource() }

    fun settleTo(target: Float) {
        settleJob?.cancel()
        settleJob = scope.launch {
            animate(
                initialValue = offsetPx,
                targetValue = target,
                animationSpec = tween(durationMillis = 180)
            ) { value, _ ->
                offsetPx = value
            }
        }
    }

    fun close() {
        if (controlledOpen != null) {
            onOpenChanged?.invoke(false)
        } else {
            open = false
        }
        armed = false
        settleTo(0f)
    }

    val isOpen = controlledOpen ?: open

    LaunchedEffect(isOpen, controlledOpen) {
        if (controlledOpen != null) {
            settleTo(if (isOpen) -actionPx else 0f)
            if (!isOpen) armed = false
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .pointerInput(actionPx) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        settleJob?.cancel()
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        offsetPx = (offsetPx + dragAmount).coerceIn(-actionPx, 0f)
                        if (offsetPx > -actionPx * 0.25f) armed = false
                    },
                    onDragEnd = {
                        val shouldOpen = offsetPx < -actionPx * 0.4f
                        if (controlledOpen != null) {
                            onOpenChanged?.invoke(shouldOpen)
                        } else {
                            open = shouldOpen
                        }
                        if (!shouldOpen) armed = false
                        settleTo(if (shouldOpen) -actionPx else 0f)
                    },
                    onDragCancel = {
                        val shouldOpen = offsetPx < -actionPx * 0.4f
                        if (controlledOpen != null) {
                            onOpenChanged?.invoke(shouldOpen)
                        } else {
                            open = shouldOpen
                        }
                        if (!shouldOpen) armed = false
                        settleTo(if (shouldOpen) -actionPx else 0f)
                    }
                )
            }
    ) {
        // 右侧删除按钮，被内容盖住，左滑后露出
        Box(Modifier.matchParentSize()) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(actionWidth)
                    .fillMaxHeight()
                    .background(if (armed) Color(0xFFB3261E) else Color(0xFFE5484D))
                    .clickable {
                        if (armed) {
                            armed = false
                            if (controlledOpen != null) {
                                onOpenChanged?.invoke(false)
                            } else {
                                open = false
                            }
                            onDelete()
                        } else {
                            armed = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
            ) {
                Icon(
                    imageVector = if (armed) Icons.Filled.WarningAmber else Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(if (armed) 19.dp else 20.dp)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (armed) "确认删除" else "删除",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                if (armed) {
                    Text(
                        text = "再次点击",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset(offsetPx.roundToInt(), 0) }
                .fillMaxWidth()
                .background(palette.card)
        ) {
            // 空白区域吸收点击，避免透传到下面的删除按钮
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = barrierInteraction,
                        indication = null,
                        onClick = {}
                    )
            )
            content()
            if (isOpen) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { close() }
                        )
                )
            }
        }
    }
}
