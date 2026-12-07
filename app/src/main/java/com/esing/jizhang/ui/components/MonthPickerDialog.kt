package com.esing.jizhang.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.esing.jizhang.ui.theme.AppTheme
import java.time.YearMonth

/** 快速选择月份，避免一个月一个月翻 */
@Composable
fun MonthPickerDialog(
    selected: YearMonth,
    onDismiss: () -> Unit,
    onSelect: (YearMonth) -> Unit
) {
    val palette = AppTheme.colors
    var displayedYear by remember(selected) { mutableIntStateOf(selected.year) }
    val currentMonth = remember { YearMonth.now() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp),
                shape = RoundedCornerShape(26.dp),
                color = Color.White,
                shadowElevation = 24.dp
            ) {
                Column(Modifier.padding(20.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "选择月份",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                            modifier = Modifier.weight(1f)
                        )
                        SheetCloseButton(onClick = onDismiss)
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconCircleButton(
                            icon = Icons.Filled.ChevronLeft,
                            contentDescription = "上一年",
                            onClick = { displayedYear -= 1 },
                            tint = palette.muted
                        )
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(
                                "${displayedYear}年",
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.ink
                            )
                        }
                        IconCircleButton(
                            icon = Icons.Filled.ChevronRight,
                            contentDescription = "下一年",
                            onClick = { displayedYear += 1 },
                            tint = palette.muted
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    for (row in 0 until 3) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (column in 0 until 4) {
                                val monthValue = row * 4 + column + 1
                                val target = YearMonth.of(displayedYear, monthValue)
                                val isSelected = target == selected
                                val isCurrent = target == currentMonth
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isSelected) palette.brand else Color(0xFFF5F7F9)
                                        )
                                        .border(
                                            width = if (isCurrent && !isSelected) 1.dp else 0.dp,
                                            color = if (isCurrent && !isSelected) {
                                                palette.brand.copy(alpha = 0.55f)
                                            } else {
                                                Color.Transparent
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable {
                                            onSelect(target)
                                            onDismiss()
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "${monthValue}月",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isSelected) Color.White else palette.ink,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }

                    if (selected != currentMonth || displayedYear != currentMonth.year) {
                        Text(
                            "回到本月 · ${currentMonth.year}年${currentMonth.monthValue}月",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.brand,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onSelect(currentMonth)
                                    onDismiss()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}
