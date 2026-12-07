package com.esing.jizhang.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.UserIdentity

@Composable
fun PhoneBindingDialog(
    title: String,
    message: String,
    initial: String = "",
    confirmLabel: String = "绑定",
    dismissible: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val palette = AppTheme.colors
    var input by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (dismissible) onDismiss() },
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = dismissible
        ),
        title = { Text(title) },
        text = {
            Column {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = palette.muted)
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it.filter(Char::isDigit).take(11)
                        error = null
                    },
                    label = { Text("手机号码") },
                    placeholder = { Text("请输入 11 位手机号") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = {
                        Text(error ?: "号码只保存在本机和你自己的同步服务器")
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val normalized = UserIdentity.normalize(input)
                if (!UserIdentity.isValid(normalized)) {
                    error = "请输入正确的 11 位手机号码"
                } else {
                    onConfirm(normalized)
                }
            }) {
                Text(confirmLabel, color = palette.brand, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = if (dismissible) {
            {
                TextButton(onClick = onDismiss) {
                    Text("取消", color = palette.muted)
                }
            }
        } else {
            null
        },
        containerColor = Color.White
    )
}
