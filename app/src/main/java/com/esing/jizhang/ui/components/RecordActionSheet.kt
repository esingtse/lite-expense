package com.esing.jizhang.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.esing.jizhang.data.Category
import com.esing.jizhang.data.LedgerRecord
import com.esing.jizhang.data.TxType
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.formatAmount
import com.esing.jizhang.util.timeOf

/** 长按账单后的操作面板：修改 / 删除 */
@Composable
fun RecordActionSheet(
    record: LedgerRecord,
    category: Category?,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = AppTheme.colors
    val accent = if (record.type == TxType.INCOME) palette.income else palette.expense
    val cardInteraction = remember { MutableInteractionSource() }

    BackHandler(onBack = onDismiss)

    Box(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = Color.White,
            shadowElevation = 24.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(0xFFE4E8ED))
                )

                Row(
                    modifier = Modifier.padding(top = 16.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryAvatar(category?.emoji ?: "🧾", size = 46.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            (category?.name ?: "未分类") + if (record.note.isNotBlank()) " · ${record.note}" else "",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "${record.date.monthValue}月${record.date.dayOfMonth}日 · ${timeOf(record.createdAt)} · ${record.type.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted
                        )
                    }
                    Text(
                        (if (record.type == TxType.INCOME) "+" else "-") + "¥" + formatAmount(record.amount),
                        style = MaterialTheme.typography.titleMedium,
                        color = accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                HorizontalDivider(thickness = 0.6.dp, color = palette.line)

                ActionRow(
                    icon = Icons.Filled.EditNote,
                    title = "修改这笔账单",
                    subtitle = "编辑分类、备注和日期",
                    tint = palette.ink,
                    onClick = {
                        onDismiss()
                        onEdit()
                    }
                )
                ActionRow(
                    icon = Icons.Filled.DeleteOutline,
                    title = "删除这笔账单",
                    subtitle = "删除后不可恢复",
                    tint = palette.expense,
                    onClick = {
                        onDismiss()
                        onDelete()
                    }
                )

                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFFF5F7F9))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "取消",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.muted
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    onClick: () -> Unit
) {
    val palette = AppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(if (tint == palette.expense) palette.expense.copy(alpha = 0.08f) else palette.brandSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = if (tint == palette.expense) palette.expense else palette.brand, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = tint)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = palette.muted)
        }
        Text(
            "›",
            fontSize = 20.sp,
            color = Color(0xFFC4CBD4)
        )
    }
}
