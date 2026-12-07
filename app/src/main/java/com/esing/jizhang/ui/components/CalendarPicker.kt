package com.esing.jizhang.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.monthTitle
import com.esing.jizhang.util.weekdayTitle
import java.time.LocalDate
import java.time.YearMonth

@Composable
fun CalendarPicker(
    selected: LocalDate,
    markedDates: Set<LocalDate>,
    onSelect: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    today: LocalDate = LocalDate.now()
) {
    val palette = AppTheme.colors
    var visibleMonth by remember { mutableStateOf(YearMonth.from(selected)) }

    LaunchedEffect(selected) {
        if (YearMonth.from(selected) != visibleMonth) visibleMonth = YearMonth.from(selected)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        shadowElevation = 3.dp
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconCircleButton(
                    icon = Icons.Filled.ChevronLeft,
                    contentDescription = "上个月",
                    onClick = { visibleMonth = visibleMonth.minusMonths(1) },
                    size = 34.dp
                )
                Text(
                    text = monthTitle(visibleMonth),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.ink,
                    modifier = Modifier.weight(1f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Text(
                    "今天",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.brand,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            visibleMonth = YearMonth.from(today)
                            onSelect(today)
                        }
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                )
                IconCircleButton(
                    icon = Icons.Filled.ChevronRight,
                    contentDescription = "下个月",
                    onClick = { visibleMonth = visibleMonth.plusMonths(1) },
                    size = 34.dp
                )
            }

            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted,
                        modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(4.dp))

            val first = visibleMonth.atDay(1)
            val offset = (first.dayOfWeek.value + 6) % 7
            val start = first.minusDays(offset.toLong())
            for (row in 0 until 6) {
                Row(Modifier.fillMaxWidth()) {
                    for (column in 0 until 7) {
                        val date = start.plusDays((row * 7 + column).toLong())
                        val inMonth = YearMonth.from(date) == visibleMonth
                        val isSelected = date == selected
                        val isToday = date == today
                        val hasRecords = date in markedDates
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.08f)
                                .clip(CircleShape)
                                .clickable {
                                    if (!inMonth) visibleMonth = YearMonth.from(date)
                                    onSelect(date)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) palette.brand else Color.Transparent),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${date.dayOfMonth}",
                                    fontSize = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = when {
                                        isSelected -> Color.White
                                        !inMonth -> Color(0xFFC7CDD6)
                                        isToday -> palette.brand
                                        else -> palette.ink
                                    }
                                )
                                if (isToday && !isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 3.dp)
                                            .size(3.dp)
                                            .clip(CircleShape)
                                            .background(palette.brand)
                                    )
                                }
                                if (hasRecords && !isSelected && !isToday) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 3.dp)
                                            .size(3.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFB7C0CB))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WeekdayHeaderRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        listOf("一", "二", "三", "四", "五", "六", "日").forEach {
            Text(it, style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.muted)
        }
    }
}

fun weekdayShort(date: LocalDate): String = weekdayTitle(date).removePrefix("周")
