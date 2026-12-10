package com.esing.jizhang.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.esing.jizhang.data.Category
import com.esing.jizhang.data.LedgerRecord
import com.esing.jizhang.data.NoteTagPrefs
import com.esing.jizhang.data.TxType
import com.esing.jizhang.ui.components.AddTile
import com.esing.jizhang.ui.components.CalculatorPad
import com.esing.jizhang.ui.components.CalendarPicker
import com.esing.jizhang.ui.components.CategoryAvatar
import com.esing.jizhang.ui.components.CategoryEditorDialog
import com.esing.jizhang.ui.components.ConfirmDialog
import com.esing.jizhang.ui.components.SegmentedControl
import com.esing.jizhang.ui.components.SheetCloseButton
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.util.Calculator
import com.esing.jizhang.util.IFlytekIatClient
import com.esing.jizhang.util.SystemSpeechRecognizerClient
import com.esing.jizhang.util.VoiceEngine
import com.esing.jizhang.util.VoiceEnginePrefs
import com.esing.jizhang.util.VoiceParser
import com.esing.jizhang.util.VoiceRecognizer
import com.esing.jizhang.util.editableAmount
import com.esing.jizhang.util.formatAmount
import com.esing.jizhang.util.roundMoney
import com.esing.jizhang.util.weekdayTitle
import kotlinx.coroutines.delay
import java.time.LocalDate

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AddRecordScreen(
    categories: List<Category>,
    records: List<LedgerRecord>,
    initial: LedgerRecord?,
    initialDate: LocalDate?,
    onClose: () -> Unit,
    onSave: (type: TxType, amount: Double, categoryId: String, note: String, date: LocalDate) -> Unit,
    onUpdate: (LedgerRecord) -> Unit,
    onDelete: (LedgerRecord) -> Unit,
    onAddCategory: (name: String, emoji: String, type: TxType) -> Category?
) {
    val palette = AppTheme.colors
    var type by remember { mutableStateOf(initial?.type ?: TxType.EXPENSE) }
    var expression by remember {
        mutableStateOf(initial?.let { editableAmount(it.amount) } ?: "")
    }
    var categoryId by remember {
        mutableStateOf(
            initial?.categoryId
                ?: categories.firstOrNull { it.type == (initial?.type ?: TxType.EXPENSE) }?.id
                ?: ""
        )
    }
    var note by remember { mutableStateOf(initial?.note ?: "") }
    var date by remember { mutableStateOf(initial?.date ?: initialDate ?: LocalDate.now()) }
    var showCalendar by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var voiceActive by remember { mutableStateOf(false) }
    var voiceListening by remember { mutableStateOf(false) }
    var voiceFinishing by remember { mutableStateOf(false) }
    var voicePartial by remember { mutableStateOf("") }
    var voiceStartedAt by remember { mutableStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }
    var justEvaluated by remember { mutableStateOf(false) }
    var noteFocused by remember { mutableStateOf(false) }
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val noteSectionIntoView = remember { BringIntoViewRequester() }

    LaunchedEffect(noteFocused, imeVisible) {
        if (noteFocused && imeVisible) {
            // 等输入法顶起布局后再滚动，保证备注框和快捷标签完整露出
            delay(200)
            noteSectionIntoView.bringIntoView()
        }
    }
    val scrollState = rememberScrollState()
    val expressionScroll = rememberScrollState()
    val voiceClientRef = remember { mutableStateOf<VoiceRecognizer?>(null) }
    val voiceHandler = remember { Handler(Looper.getMainLooper()) }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    var hiddenTags by remember(categoryId) {
        mutableStateOf(NoteTagPrefs.hidden(context, categoryId))
    }
    var pendingDeleteTag by remember { mutableStateOf<String?>(null) }
    val voicePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(context, "需要麦克风权限才能语音记账", Toast.LENGTH_SHORT).show()
        }
    }

    fun applyVoiceText(spokenRaw: String) {
        val spoken = spokenRaw.trim()
        if (spoken.isBlank()) {
            Toast.makeText(context, "没有听清，请再说一次", Toast.LENGTH_SHORT).show()
            return
        }
        val parsed = VoiceParser.parse(spoken, categories, LocalDate.now())
        if (parsed.amount == null) {
            Toast.makeText(context, "没有识别出金额，请手动输入或再说一次", Toast.LENGTH_SHORT).show()
            return
        }
        type = parsed.type
        categoryId = parsed.categoryId.ifBlank {
            categories.firstOrNull { it.type == parsed.type }?.id ?: ""
        }
        expression = editableAmount(parsed.amount)
        note = spoken.take(60)
        date = parsed.date
        justEvaluated = true
        showCalendar = false
        error = null
        val categoryName = categories.firstOrNull { it.id == categoryId }?.name ?: "其他"
        Toast.makeText(
            context,
            "已识别：${parsed.type.label} · $categoryName · ¥${formatAmount(parsed.amount)}",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun resetVoiceUi() {
        voiceActive = false
        voiceListening = false
        voiceFinishing = false
        voicePartial = ""
    }

    fun cancelVoiceHold() {
        val client = voiceClientRef.value
        voiceClientRef.value = null
        client?.stop()
        resetVoiceUi()
    }

    fun startVoiceHold() {
        if (voiceActive || voiceFinishing) return
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            voicePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            Toast.makeText(context, "请授权麦克风后按住说话", Toast.LENGTH_SHORT).show()
            return
        }

        val engine = VoiceEnginePrefs.get(context)
        if (engine == VoiceEngine.IFLYTEK && !VoiceEnginePrefs.isIFlytekConfigured()) {
            Toast.makeText(
                context,
                "讯飞密钥未配置，请在「我的 → 语音识别」切换到系统语音",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        voiceActive = true
        voiceListening = false
        voiceFinishing = false
        voicePartial = ""
        voiceStartedAt = SystemClock.elapsedRealtime()

        val ready: () -> Unit = {
            voiceHandler.post {
                if (voiceActive) voiceListening = true
            }
        }
        val partial: (String) -> Unit = { text ->
            voiceHandler.post {
                if (voiceActive) voicePartial = text
            }
        }
        val final: (String) -> Unit = { text ->
            voiceHandler.post {
                if (voiceActive) {
                    val client = voiceClientRef.value
                    voiceClientRef.value = null
                    client?.stop()
                    resetVoiceUi()
                    applyVoiceText(text)
                }
            }
        }
        val onError: (String) -> Unit = { message ->
            voiceHandler.post {
                if (voiceActive) {
                    val client = voiceClientRef.value
                    voiceClientRef.value = null
                    client?.stop()
                    resetVoiceUi()
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }
        }

        val client: VoiceRecognizer = when (engine) {
            VoiceEngine.SYSTEM -> SystemSpeechRecognizerClient(
                context = context,
                onReady = ready,
                onPartial = partial,
                onFinal = final,
                onError = onError
            )
            VoiceEngine.IFLYTEK -> IFlytekIatClient(
                onReady = ready,
                onPartial = partial,
                onFinal = final,
                onError = onError
            )
        }
        voiceClientRef.value = client
        client.start()
    }

    fun finishVoiceHold() {
        if (!voiceActive) return
        val elapsed = SystemClock.elapsedRealtime() - voiceStartedAt
        if (elapsed < 350) {
            cancelVoiceHold()
            Toast.makeText(context, "请按住说话，松开结束", Toast.LENGTH_SHORT).show()
            return
        }
        voiceFinishing = true
        voiceListening = false
        voiceClientRef.value?.finish()
    }

    LaunchedEffect(voiceFinishing) {
        if (!voiceFinishing) return@LaunchedEffect
        delay(30_000)
        if (voiceFinishing) {
            cancelVoiceHold()
            Toast.makeText(context, "识别超时，请重试", Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceClientRef.value?.stop()
            voiceClientRef.value = null
        }
    }

    LaunchedEffect(Unit) {
        focusManager.clearFocus()
        keyboard?.hide()
    }

    LaunchedEffect(expression) {
        expressionScroll.animateScrollTo(expressionScroll.maxValue)
    }

    LaunchedEffect(showCalendar) {
        if (showCalendar) {
            kotlinx.coroutines.delay(380)
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    BackHandler(onBack = onClose)

    val visibleCategories = remember(categories, type) {
        categories.filter { it.type == type }
    }
    val frequentNotes = remember(records, categoryId, hiddenTags) {
        records.asSequence()
            .filter { it.categoryId == categoryId && it.note.isNotBlank() }
            .map { it.note.trim() }
            .filter { it !in hiddenTags }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<String, Int>> { it.value }
                    .thenByDescending { it.key }
            )
            .take(10)
            .map { it.key }
    }
    val selectedCategory = visibleCategories.firstOrNull { it.id == categoryId }
    val previewValue = Calculator.evaluate(Calculator.trimTrailingOperators(expression))
    val evaluated = Calculator.evaluate(expression)
    val hasOperator = expression.any { it in "+-*/×÷" }

    fun changeType(next: TxType) {
        type = next
        if (visibleCategories.none { it.id == categoryId } || categories.firstOrNull { it.id == categoryId }?.type != next) {
            categoryId = categories.firstOrNull { it.type == next }?.id ?: ""
        }
        error = null
    }

    fun appendDigit(digit: String) {
        if (justEvaluated) {
            expression = ""
            justEvaluated = false
        }
        if (expression.length >= 28) return
        val current = expression.split(Regex("[+\\-*/]")).lastOrNull() ?: ""
        val integerPart = current.substringBefore('.')
        if (current.contains('.')) {
            val decimals = current.substringAfter('.')
            if (decimals.length >= 2) return
        } else if (integerPart.length >= 8 && digit != "0") {
            return
        }
        if (current == "0") {
            expression = expression.dropLast(1) + digit
        } else {
            expression += digit
        }
        error = null
    }

    fun appendDot() {
        if (justEvaluated) {
            expression = ""
            justEvaluated = false
        }
        val current = expression.split(Regex("[+\\-*/]")).lastOrNull() ?: ""
        if (current.contains('.')) return
        expression += if (current.isEmpty()) "0." else "."
        error = null
    }

    fun appendOperator(operator: String) {
        if (expression.isBlank()) return
        if (justEvaluated) justEvaluated = false
        val trimmed = expression.trimEnd('.')
        expression = if (trimmed.last() in "+-*/×÷") {
            trimmed.dropLast(1) + operator
        } else {
            trimmed + operator
        }
        error = null
    }

    fun evaluateNow() {
        val trimmed = Calculator.trimTrailingOperators(expression)
        val value = Calculator.evaluate(trimmed)
        if (value != null && value > 0) {
            expression = editableAmount(value)
            justEvaluated = true
            error = null
        } else {
            error = "请输入有效的金额"
        }
    }

    fun save() {
        // 退出备注编辑态，校验失败时数字键盘能立即恢复
        focusManager.clearFocus()
        keyboard?.hide()
        val trimmed = Calculator.trimTrailingOperators(expression)
        val value = Calculator.evaluate(trimmed)
        if (value == null || value <= 0) {
            error = "请输入大于 0 的金额"
            return
        }
        if (categoryId.isBlank()) {
            error = "请选择一个分类"
            return
        }
        val amount = roundMoney(value)
        if (initial == null) {
            onSave(type, amount, categoryId, note.trim(), date)
        } else {
            onUpdate(
                initial.copy(
                    type = type,
                    amount = amount,
                    categoryId = categoryId,
                    note = note.trim(),
                    date = date
                )
            )
        }
        onClose()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF7F8FA))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SheetCloseButton(onClick = onClose)
                Text(
                    text = if (initial == null) "记一笔" else "编辑账单",
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                if (initial != null) {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "删除",
                            tint = palette.expense
                        )
                    }
                } else {
                    Spacer(Modifier.size(38.dp))
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState)
                    // 在居中区域左右滑动切换收支；横向滚动子项消费后不触发
                    .pointerInput(type) {
                        val threshold = 60.dp.toPx()
                        var dragged = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dragged = 0f },
                            onDragEnd = {
                                if (dragged <= -threshold) {
                                    if (type != TxType.INCOME) changeType(TxType.INCOME)
                                } else if (dragged >= threshold) {
                                    if (type != TxType.EXPENSE) changeType(TxType.EXPENSE)
                                }
                                dragged = 0f
                            },
                            onDragCancel = { dragged = 0f }
                        ) { change, dragAmount ->
                            dragged += dragAmount
                            change.consume()
                        }
                    }
                    .padding(horizontal = 18.dp)
            ) {
                SegmentedControl(
                    options = listOf(TxType.EXPENSE, TxType.INCOME),
                    selected = type,
                    onSelect = ::changeType,
                    label = { it.label },
                    selectedColor = { if (it == TxType.EXPENSE) palette.expense else palette.income }
                )

                Spacer(Modifier.height(18.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${type.label}金额",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (type == TxType.EXPENSE) palette.expense else palette.income
                    )
                    Spacer(Modifier.weight(1f))
                    selectedCategory?.let {
                        Text(
                            "${it.emoji} ${it.name}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.muted
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(expressionScroll)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "¥",
                        color = palette.ink.copy(alpha = 0.55f),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(end = 6.dp, top = 6.dp)
                    )
                    val display = if (expression.isBlank()) "0" else expression
                    Text(
                        text = buildExpressionText(display, palette.brand, palette.ink),
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        maxLines = 1
                    )
                    Box(
                        modifier = Modifier
                            .padding(start = 2.dp, top = 4.dp)
                            .size(width = 2.dp, height = 32.dp)
                            .background(palette.brand)
                    )
                }

                AnimatedVisibility(visible = hasOperator && previewValue != null) {
                    Text(
                        text = "= ¥" + formatAmount(previewValue ?: 0.0),
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.muted,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                AnimatedVisibility(visible = error != null) {
                    Text(
                        text = error ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.expense,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                Spacer(Modifier.height(18.dp))

                Text("分类", style = MaterialTheme.typography.labelMedium, color = palette.muted)
                Spacer(Modifier.height(8.dp))
                CategoryPager(
                    categories = visibleCategories,
                    selectedId = categoryId,
                    onSelect = {
                        categoryId = it
                        error = null
                    },
                    onAdd = { showCategoryDialog = true }
                )

                Spacer(Modifier.height(12.dp))

                Column(Modifier.bringIntoViewRequester(noteSectionIntoView)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(Color.White)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.EditNote,
                            contentDescription = null,
                            tint = palette.muted,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(9.dp))
                        BasicTextField(
                            value = note,
                            onValueChange = { if (it.length <= 60) note = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    save()
                                }
                            ),
                            textStyle = TextStyle(
                                color = palette.ink,
                                fontSize = 14.sp
                            ),
                            cursorBrush = Brush.verticalGradient(listOf(palette.brand, palette.brand)),
                            modifier = Modifier
                                .weight(1f)
                                .onFocusChanged { noteFocused = it.isFocused },
                            decorationBox = { inner ->
                                Box {
                                    if (note.isEmpty()) {
                                        Text(
                                            "添加备注，例如：和朋友吃火锅",
                                            color = palette.muted,
                                            fontSize = 13.sp
                                        )
                                    }
                                    inner()
                                }
                            }
                        )
                        if (note.isNotEmpty()) {
                            Text(
                                "${note.length}/60",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.muted
                            )
                            IconButton(
                                onClick = { note = "" },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "清空备注",
                                    tint = palette.muted,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    if (frequentNotes.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            frequentNotes.forEach { tag ->
                                NoteTagChip(
                                    tag = tag,
                                    onClick = { note = tag },
                                    onDelete = { pendingDeleteTag = tag }
                                )
                            }
                        }
                    }
                    // 备注编辑态下与保存按钮拉开距离，避免误触
                    Spacer(Modifier.height(if (noteFocused && imeVisible) 20.dp else 0.dp))
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(Color.White)
                        .clickable { showCalendar = !showCalendar }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.CalendarMonth,
                        contentDescription = null,
                        tint = palette.muted,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(9.dp))
                    Text(
                        buildString {
                            if (date == LocalDate.now()) append("今天 · ")
                            else if (date == LocalDate.now().minusDays(1)) append("昨天 · ")
                            append("${date.monthValue}月${date.dayOfMonth}日 ${weekdayTitle(date)}")
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.ink,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        if (date == LocalDate.now()) "今天" else "${date.year}/${date.monthValue}/${date.dayOfMonth}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.muted
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        if (showCalendar) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = "选择日期",
                        tint = palette.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }

                AnimatedVisibility(
                    visible = showCalendar,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column {
                        Spacer(Modifier.height(10.dp))
                        CalendarPicker(
                            selected = date,
                            markedDates = records.map { it.date }.toSet(),
                            onSelect = {
                                date = it
                                showCalendar = false
                            }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
            }

            KeypadPanel(
                expression = expression,
                showKeys = !showCalendar && !(noteFocused && imeVisible),
                onDigit = ::appendDigit,
                onDot = ::appendDot,
                onOperator = ::appendOperator,
                onBackspace = {
                    if (expression.isNotEmpty()) expression = expression.dropLast(1)
                    justEvaluated = false
                    error = null
                },
                onClear = {
                    expression = ""
                    justEvaluated = false
                    error = null
                },
                onEquals = ::evaluateNow,
                onSave = ::save,
                onVoiceStart = if (initial == null) ::startVoiceHold else null,
                onVoiceEnd = if (initial == null) ::finishVoiceHold else null,
                onVoiceCancel = if (initial == null) ::cancelVoiceHold else null,
                voiceActive = voiceActive
            )
        }

        if (voiceActive) {
            VoiceHoldOverlay(
                listening = voiceListening,
                finishing = voiceFinishing,
                partial = voicePartial
            )
        }
    }

    if (showCategoryDialog) {
        CategoryEditorDialog(
            type = type,
            onDismiss = { showCategoryDialog = false },
            onConfirm = { name, emoji ->
                val created = onAddCategory(name, emoji, type)
                if (created != null) categoryId = created.id
                showCategoryDialog = false
            }
        )
    }

    if (showDeleteConfirm && initial != null) {
        ConfirmDialog(
            title = "删除这笔账单？",
            message = "删除后不可恢复。",
            confirmLabel = "删除",
            danger = true,
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                onDelete(initial)
                onClose()
            }
        )
    }

    pendingDeleteTag?.let { tag ->
        ConfirmDialog(
            title = "删除备注标签？",
            message = "只会从快捷标签中移除「$tag」，不会删除历史账单。",
            confirmLabel = "删除",
            danger = true,
            onDismiss = { pendingDeleteTag = null },
            onConfirm = {
                NoteTagPrefs.hide(context, categoryId, tag)
                hiddenTags = hiddenTags + tag
                pendingDeleteTag = null
            }
        )
    }

}

@Composable
private fun CategoryPager(
    categories: List<Category>,
    selectedId: String,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit
) {
    val palette = AppTheme.colors
    val tiles = remember(categories) { categories + listOf<Category?>(null) }
    val pages = remember(tiles) {
        tiles.chunked(8).ifEmpty { listOf(emptyList()) }
    }
    val selectedIndex = categories.indexOfFirst { it.id == selectedId }
    val initialPage = (selectedIndex.coerceAtLeast(0) / 8)
        .coerceIn(0, (pages.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { pages.size }
    )

    LaunchedEffect(selectedId, pages.size) {
        val index = categories.indexOfFirst { it.id == selectedId }
        if (index >= 0) {
            val target = index / 8
            if (target != pagerState.currentPage) {
                pagerState.animateScrollToPage(target)
            }
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(158.dp),
            pageSpacing = 12.dp
        ) { pageIndex ->
            val items = pages[pageIndex]
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                repeat(2) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        repeat(4) { column ->
                            val index = row * 4 + column
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .padding(2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (index < items.size) {
                                    val item = items[index]
                                    if (item == null) {
                                        AddTile(onClick = onAdd)
                                    } else {
                                        CategoryPageTile(
                                            category = item,
                                            selected = item.id == selectedId,
                                            onClick = { onSelect(item.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (pages.size > 1) {
            Row(
                modifier = Modifier.padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pages.size) { index ->
                    val active = pagerState.currentPage == index
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (active) 16.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) palette.brand else Color(0xFFD8DEE6))
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryPageTile(
    category: Category,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = AppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) palette.brandSoft else Color.Transparent)
            .border(
                width = if (selected) 1.5.dp else 0.dp,
                color = if (selected) palette.brand else Color.Transparent,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CategoryAvatar(
            emoji = category.emoji,
            size = 36.dp,
            selected = selected
        )
        Spacer(Modifier.height(3.dp))
        Text(
            category.name,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.brandDeep else palette.ink,
            maxLines = 1
        )
    }
}

@Composable
private fun KeypadPanel(
    expression: String,
    showKeys: Boolean,
    onDigit: (String) -> Unit,
    onDot: () -> Unit,
    onOperator: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onEquals: () -> Unit,
    onSave: () -> Unit,
    onVoiceStart: (() -> Unit)? = null,
    onVoiceEnd: (() -> Unit)? = null,
    onVoiceCancel: (() -> Unit)? = null,
    voiceActive: Boolean = false
) {
    val palette = AppTheme.colors
    val value = Calculator.evaluate(Calculator.trimTrailingOperators(expression))

    Surface(
        color = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        shadowElevation = 16.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp)
        ) {
            if (showKeys) {
                CalculatorPad(
                    onKey = { key ->
                        when (key) {
                            "⌫" -> onBackspace()
                            "C" -> onClear()
                            "=" -> onEquals()
                            "+", "-" -> onOperator(key)
                            "." -> onDot()
                            else -> onDigit(key)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(if (showKeys) 6.dp else 0.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onSave,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(palette.buttonRadius),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.brand)
                ) {
                    Text(
                        if (value != null && value > 0) "保存 · ¥${formatAmount(value)}" else "保存",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (onVoiceStart != null && onVoiceEnd != null && onVoiceCancel != null) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(palette.buttonRadius))
                            .background(if (voiceActive) palette.brand else palette.brandSoft)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        onVoiceStart()
                                        if (tryAwaitRelease()) onVoiceEnd() else onVoiceCancel()
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Mic,
                            contentDescription = "按住说话",
                            tint = if (voiceActive) Color.White else palette.brand,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun buildExpressionText(display: String, operatorColor: Color, numberColor: Color) = buildAnnotatedString {
    display.forEach { char ->
        when (char) {
            '+', '-', '×', '÷' -> withStyle(SpanStyle(color = operatorColor)) { append(char) }
            else -> withStyle(SpanStyle(color = numberColor)) { append(char) }
        }
    }
}

@Composable
private fun VoiceHoldOverlay(
    listening: Boolean,
    finishing: Boolean,
    partial: String
) {
    val palette = AppTheme.colors
    val pulse = rememberInfiniteTransition(label = "voice-pulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (finishing) 1f else 1.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "voice-pulse-scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 40.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color.White)
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(CircleShape)
                    .background(palette.brand.copy(alpha = if (finishing) 0.1f else 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.Mic,
                    contentDescription = null,
                    tint = palette.brand,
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
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.ink
            )
            Spacer(Modifier.height(10.dp))
            Text(
                partial.ifBlank {
                    if (finishing) "已结束录音，马上出结果" else "请说话，松开结束"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (partial.isBlank()) palette.muted else palette.ink,
                textAlign = TextAlign.Center,
                maxLines = 3,
                modifier = Modifier.widthIn(max = 260.dp)
            )
        }
    }
}

@Composable
private fun NoteTagChip(
    tag: String,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = AppTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.brandSoft)
    ) {
        Row(
            modifier = Modifier
                .clickable(onClick = onClick)
                .padding(start = 10.dp, end = 24.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Text(
                tag,
                style = MaterialTheme.typography.labelSmall,
                color = palette.brandDeep,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 160.dp)
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 2.dp, end = 2.dp)
                .size(15.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.85f))
                .clickable(onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "删除备注标签",
                tint = palette.muted,
                modifier = Modifier.size(9.dp)
            )
        }
    }
}
