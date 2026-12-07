package com.esing.jizhang.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esing.jizhang.ui.theme.AppTheme

/** 记账计算器键盘，供快速记账和修改金额共用 */
@Composable
fun CalculatorPad(
    onKey: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyHeight: Dp = 46.dp
) {
    val palette = AppTheme.colors
    val rows = listOf(
        listOf("7", "8", "9", "⌫"),
        listOf("4", "5", "6", "+"),
        listOf("1", "2", "3", "-"),
        listOf(".", "0", "C", "=")
    )

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                row.forEach { key ->
                    val isOperator = key in listOf("+", "-")
                    val isAction = key in listOf("⌫", "C")
                    val background = when {
                        key == "=" -> palette.brand
                        isOperator || isAction -> Color(0xFFF2F5F7)
                        else -> Color(0xFFF7F8FA)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 2.dp)
                            .height(keyHeight)
                            .clip(RoundedCornerShape(14.dp))
                            .background(background)
                            .clickable { onKey(key) },
                        contentAlignment = Alignment.Center
                    ) {
                        when (key) {
                            "⌫" -> Icon(
                                Icons.AutoMirrored.Filled.Backspace,
                                contentDescription = "退格",
                                tint = palette.muted,
                                modifier = Modifier.size(21.dp)
                            )
                            else -> Text(
                                text = key,
                                fontSize = if (key == "C") 17.sp else 20.sp,
                                fontWeight = if (key == "=") FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    key == "=" -> Color.White
                                    isOperator -> palette.brand
                                    isAction -> palette.muted
                                    else -> palette.ink
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
