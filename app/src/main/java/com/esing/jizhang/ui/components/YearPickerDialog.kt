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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import java.time.Year

/** 快速选择年份，年份列表可滚动，打开时定位到当前选中的年份。 */
@Composable
fun YearPickerDialog(
    selectedYear: Int,
    onDismiss: () -> Unit,
    onSelect: (Int) -> Unit
) {
    val palette = AppTheme.colors
    val currentYear = Year.now().value
    val years = (currentYear + 1 downTo 2019).toList()
    val gridState = rememberLazyGridState()

    LaunchedEffect(selectedYear) {
        val index = years.indexOf(selectedYear)
        if (index >= 0) gridState.scrollToItem(index)
    }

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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "选择年份",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                            modifier = Modifier.weight(1f)
                        )
                        SheetCloseButton(onClick = onDismiss)
                    }

                    Spacer(Modifier.height(12.dp))

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        state = gridState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(years) { year ->
                            val isSelected = year == selectedYear
                            val isCurrent = year == currentYear
                            Box(
                                modifier = Modifier
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) palette.brand else Color(0xFFF5F7F9))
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
                                        onSelect(year)
                                        onDismiss()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "${year}年",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isSelected) Color.White else palette.ink,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    if (selectedYear != currentYear) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "回到今年 · ${currentYear}年",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.brand,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onSelect(currentYear)
                                    onDismiss()
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}
