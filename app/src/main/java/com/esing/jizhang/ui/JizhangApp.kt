package com.esing.jizhang.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.esing.jizhang.data.ChartScope
import com.esing.jizhang.data.LedgerRecord
import com.esing.jizhang.data.LedgerViewModel
import com.esing.jizhang.data.RecordSort
import com.esing.jizhang.data.RecurringRule
import com.esing.jizhang.data.TxType
import com.esing.jizhang.ui.components.CategoryAvatar
import com.esing.jizhang.ui.components.ConfirmDialog
import com.esing.jizhang.ui.components.PhoneBindingDialog
import com.esing.jizhang.ui.components.QuickAmountEditor
import com.esing.jizhang.ui.screens.AddRecordScreen
import com.esing.jizhang.ui.screens.CategoryDetailScreen
import com.esing.jizhang.ui.screens.ChartsScreen
import com.esing.jizhang.ui.screens.FamilyLedgerScreen
import com.esing.jizhang.ui.screens.HomeScreen
import com.esing.jizhang.ui.screens.MonthlyScreen
import com.esing.jizhang.ui.screens.RecurringEditorScreen
import com.esing.jizhang.ui.screens.SearchScreen
import com.esing.jizhang.ui.screens.SettingsScreen
import com.esing.jizhang.ui.theme.AppTheme
import com.esing.jizhang.ui.theme.JizhangTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

private sealed interface Route {
    data object Home : Route
    data object Charts : Route
    data object Monthly : Route
    data object Settings : Route
    data class CategoryDetail(
        val categoryId: String,
        val scope: ChartScope,
        val month: YearMonth
    ) : Route
    data object Search : Route
    data object FamilyLedger : Route
    data class RuleEditor(val rule: RecurringRule?) : Route
}

private data class EditorState(
    val record: LedgerRecord? = null,
    val date: LocalDate? = null
)

@Composable
fun JizhangApp(viewModel: LedgerViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val syncConfig by viewModel.syncConfig.collectAsStateWithLifecycle()
    val autoEnabled by viewModel.autoEnabled.collectAsStateWithLifecycle()
    val autoChannels by viewModel.autoChannels.collectAsStateWithLifecycle()
    val autoDefaultCategories by viewModel.autoDefaultCategories.collectAsStateWithLifecycle()
    val autoKeywordRules by viewModel.autoKeywordRules.collectAsStateWithLifecycle()
    val autoKeywordChannels by viewModel.autoKeywordChannels.collectAsStateWithLifecycle()
    val phone by viewModel.phone.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var monthKey by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val month = remember(monthKey) { YearMonth.parse(monthKey) }
    var homeSortKey by rememberSaveable { mutableStateOf(RecordSort.DATE.name) }
    val homeSort = remember(homeSortKey) { RecordSort.valueOf(homeSortKey) }
    // 图表页的收支页签与月/年切换提升到路由层，从分类明细返回时保持原位置
    var chartPage by rememberSaveable { mutableStateOf(0) }
    var chartScopeKey by rememberSaveable { mutableStateOf(ChartScope.MONTH.name) }
    val chartScope = remember(chartScopeKey) { ChartScope.valueOf(chartScopeKey) }
    var route by remember { mutableStateOf<Route>(Route.Home) }
    var editor by remember { mutableStateOf<EditorState?>(null) }
    var quickEdit by remember { mutableStateOf<LedgerRecord?>(null) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showBulkDelete by remember { mutableStateOf(false) }
    var showBulkCategory by remember { mutableStateOf(false) }
    var bulkCategoryType by remember { mutableStateOf(TxType.EXPENSE) }
    var monthlyReturn by remember { mutableStateOf<YearMonth?>(null) }
    var homeStatusBarWhite by remember { mutableStateOf(true) }
    val monthlyListState = rememberLazyListState()

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun backToMonthly() {
        monthlyReturn?.let { monthKey = it.toString() }
        monthlyReturn = null
        route = Route.Monthly
    }

    fun toggleSelect(id: String) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
    }

    LaunchedEffect(route) {
        selectedIds = emptySet()
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = route == Route.Charts || route == Route.Monthly || route == Route.Settings) {
        route = Route.Home
    }
    BackHandler(enabled = route is Route.CategoryDetail) {
        route = Route.Charts
    }
    BackHandler(enabled = route == Route.FamilyLedger) {
        route = Route.Settings
    }
    BackHandler(enabled = route == Route.Home && monthlyReturn != null) {
        backToMonthly()
    }
    BackHandler(enabled = selectedIds.isNotEmpty()) {
        selectedIds = emptySet()
    }

    JizhangTheme(state.theme) {
        val palette = AppTheme.colors
        val mainRoute = when (route) {
            is Route.Search -> Route.Home
            is Route.RuleEditor -> Route.Settings
            else -> route
        }
        val showBottomBar = route == Route.Home || route == Route.Charts ||
            route == Route.Monthly || route == Route.Settings
        val darkBackdrop = quickEdit != null
        val lightStatusIcons = darkBackdrop ||
            (route == Route.Home && editor == null && homeStatusBarWhite)
        SystemBars(
            lightStatusIcons = lightStatusIcons,
            lightNavigationIcons = darkBackdrop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFE9EDF2)),
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .background(palette.background)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize()
                ) {
                    AnimatedContent(
                        targetState = mainRoute,
                        transitionSpec = {
                            val tabs = listOf(Route.Home, Route.Charts, Route.Monthly, Route.Settings)
                            val from = tabs.indexOf(initialState)
                            val to = tabs.indexOf(targetState)
                            if (from >= 0 && to >= 0) {
                                // 底部页签之间按方向横移，其余页面用淡入淡出
                                val dir = if (to > from) 1 else -1
                                (slideInHorizontally(tween(240)) { w -> dir * w / 5 } + fadeIn(tween(200))) togetherWith
                                    (slideOutHorizontally(tween(240)) { w -> -dir * w / 5 } + fadeOut(tween(160)))
                            } else {
                                fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                            }
                        },
                        label = "route"
                    ) { current ->
                    when (current) {
                        Route.Home -> Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .edgeSwipeBack(enabled = monthlyReturn != null) { backToMonthly() }
                        ) {
                            HomeScreen(
                                state = state,
                                month = month,
                                sort = homeSort,
                                onSortChange = { homeSortKey = it.name },
                                onMonthChange = { monthKey = it.toString() },
                                onSearch = { route = Route.Search },
                                onAdd = { editor = EditorState(date = LocalDate.now()) },
                                onEdit = { editor = EditorState(record = it) },
                                onDeleteRecord = { viewModel.deleteRecord(it.id) },
                                onUpdateRecord = viewModel::updateRecord,
                                onToggleSelect = ::toggleSelect,
                                selectedIds = selectedIds,
                                onAmountClick = { quickEdit = it },
                                showBackToMonthly = monthlyReturn != null,
                                onBackToMonthly = ::backToMonthly,
                                onStatusBarWhiteChange = { homeStatusBarWhite = it },
                                syncStatus = syncStatus,
                                onSyncNow = viewModel::syncFromPull
                            )
                        }
                        Route.Charts -> ChartsScreen(
                            state = state,
                            month = month,
                            onMonthChange = { monthKey = it.toString() },
                            chartPage = chartPage,
                            onChartPageChange = { chartPage = it },
                            scope = chartScope,
                            onScopeChange = { chartScopeKey = it.name },
                            onOpenCategory = { categoryId, scope ->
                                route = Route.CategoryDetail(categoryId, scope, month)
                            }
                        )
                        Route.Monthly -> MonthlyScreen(
                            state = state,
                            month = month,
                            onMonthChange = { monthKey = it.toString() },
                            onSelectMonth = {
                                monthlyReturn = month
                                monthKey = it.toString()
                                route = Route.Home
                            },
                            listState = monthlyListState
                        )
                        Route.Settings -> SettingsScreen(
                            state = state,
                            syncStatus = syncStatus,
                            syncConfig = syncConfig,
                            autoEnabled = autoEnabled,
                            autoChannels = autoChannels,
                            autoDefaultCategories = autoDefaultCategories,
                            autoKeywordRules = autoKeywordRules,
                            autoKeywordChannels = autoKeywordChannels,
                            onThemeChange = viewModel::setTheme,
                            onAddCategory = viewModel::addCategory,
                            onDeleteCategory = viewModel::deleteCategory,
                            onChangeCategoryEmoji = viewModel::updateCategoryEmoji,
                            onOpenRuleEditor = { route = Route.RuleEditor(it) },
                            onToggleRule = viewModel::toggleRule,
                            onDeleteRule = viewModel::deleteRule,
                            onImportCsv = viewModel::importCsv,
                            onExportCsv = viewModel::exportCsv,
                            onLoadDemo = viewModel::loadDemoData,
                            onClearAll = viewModel::clearAll,
                            onOpenFamily = { route = Route.FamilyLedger },
                            onSaveSyncConfig = viewModel::saveSyncConfig,
                            onToggleSync = viewModel::setSyncEnabled,
                            onSyncNow = viewModel::syncNow,
                            phone = phone,
                            onChangePhone = viewModel::bindPhone,
                            onAutoBookkeepChange = viewModel::setAutoBookkeep,
                            onAutoChannelChange = viewModel::setAutoChannel,
                            onAutoDefaultCategoryChange = viewModel::setAutoDefaultCategory,
                            onAutoKeywordChannelChange = viewModel::setAutoKeywordChannel,
                            onSaveAutoKeywordRule = viewModel::saveAutoKeywordRule,
                            onDeleteAutoKeywordRule = viewModel::deleteAutoKeywordRule,
                            onTestAutoNotify = viewModel::testAutoNotify,
                            onResetAutoDedupe = viewModel::resetAutoDedupe,
                            onMessage = ::showMessage
                        )
                        is Route.CategoryDetail -> CategoryDetailScreen(
                            state = state,
                            categoryId = current.categoryId,
                            scope = current.scope,
                            month = current.month,
                            onBack = { route = Route.Charts },
                            onEdit = { editor = EditorState(record = it) },
                            onDeleteRecord = { viewModel.deleteRecord(it.id) },
                            onToggleSelect = ::toggleSelect,
                            selectedIds = selectedIds,
                            onAmountClick = { quickEdit = it }
                        )
                        Route.FamilyLedger -> FamilyLedgerScreen(
                            state = state,
                            onBack = { route = Route.Settings },
                            onAdd = viewModel::addFamilyRecord,
                            onUpdate = viewModel::updateFamilyRecord,
                            onDelete = viewModel::deleteFamilyRecord
                        )
                        else -> Unit
                    }
                    }
                }

                if (showBottomBar && selectedIds.isEmpty()) {
                    BottomBar(
                        route = route,
                        onTab = {
                            monthlyReturn = null
                            route = it
                        },
                        onAdd = { editor = EditorState(date = LocalDate.now()) },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                if (selectedIds.isNotEmpty()) {
                    SelectionBar(
                        count = selectedIds.size,
                        onCategory = {
                            val types = state.records
                                .filter { it.id in selectedIds }
                                .map { it.type }
                                .toSet()
                            if (types.size != 1) {
                                showMessage("请选择同一类型的账单再切换分类")
                            } else {
                                bulkCategoryType = types.first()
                                showBulkCategory = true
                            }
                        },
                        onDelete = { showBulkDelete = true },
                        onCancel = { selectedIds = emptySet() },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = if (showBottomBar) 96.dp else 24.dp,
                            start = 18.dp,
                            end = 18.dp
                        )
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(14.dp),
                        containerColor = Color(0xFF1F2A37),
                        contentColor = Color.White,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                if (route is Route.Search) {
                    SearchScreen(
                        state = state,
                        onBack = { route = Route.Home },
                        onEdit = { editor = EditorState(record = it) },
                        onDeleteRecord = { viewModel.deleteRecord(it.id) },
                        onToggleSelect = ::toggleSelect,
                        selectedIds = selectedIds,
                        onAmountClick = { quickEdit = it }
                    )
                }

                if (route is Route.RuleEditor) {
                    RecurringEditorScreen(
                        categories = state.categories,
                        initial = (route as Route.RuleEditor).rule,
                        onBack = { route = Route.Settings },
                        onSave = { viewModel.saveRule(it) }
                    )
                }

                // 记一笔从底部弹出；关闭时保留上一份状态用于退场动画
                val lastEditor = remember { mutableStateOf<EditorState?>(null) }
                if (editor != null) lastEditor.value = editor
                AnimatedVisibility(
                    visible = editor != null,
                    enter = slideInVertically(tween(260)) { it } + fadeIn(tween(160)),
                    exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(140))
                ) {
                    lastEditor.value?.let { current ->
                        AddRecordScreen(
                            categories = state.categories,
                            records = state.records,
                            initial = current.record,
                            initialDate = current.date,
                            onClose = { editor = null },
                            onSave = { type, amount, categoryId, note, date ->
                                viewModel.addRecord(type, amount, categoryId, note, date)
                            },
                            onUpdate = viewModel::updateRecord,
                            onDelete = { viewModel.deleteRecord(it.id) },
                            onAddCategory = viewModel::addCategory
                        )
                    }
                }

                quickEdit?.let { record ->
                    QuickAmountEditor(
                        record = record,
                        category = state.categories.firstOrNull { it.id == record.categoryId },
                        onDismiss = { quickEdit = null },
                        onSave = { amount ->
                            viewModel.updateRecord(record.copy(amount = amount))
                            quickEdit = null
                        },
                        onOpenFullEdit = {
                            quickEdit = null
                            editor = EditorState(record = record)
                        }
                    )
                }

                if (showBulkDelete) {
                    ConfirmDialog(
                        title = "删除选中的 ${selectedIds.size} 笔账单？",
                        message = "删除后不可恢复。",
                        confirmLabel = "删除",
                        danger = true,
                        onDismiss = { showBulkDelete = false },
                        onConfirm = {
                            viewModel.deleteRecords(selectedIds)
                            selectedIds = emptySet()
                            showBulkDelete = false
                        }
                    )
                }

                if (showBulkCategory) {
                    val options = state.categories.filter { it.type == bulkCategoryType }
                    AlertDialog(
                        onDismissRequest = { showBulkCategory = false },
                        title = { Text("切换分类") },
                        text = {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(3),
                                modifier = Modifier.height(300.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(options, key = { it.id }) { category ->
                                    Column(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable {
                                                viewModel.changeRecordsCategory(
                                                    selectedIds,
                                                    category.id
                                                )
                                                selectedIds = emptySet()
                                                showBulkCategory = false
                                            }
                                            .padding(vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        CategoryAvatar(category.emoji, size = 40.dp)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            category.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AppTheme.colors.ink,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = { showBulkCategory = false }) {
                                Text("取消", color = AppTheme.colors.muted)
                            }
                        },
                        containerColor = Color.White
                    )
                }

                if (phone == null) {
                    PhoneBindingDialog(
                        title = "绑定手机号码",
                        message = "手机号用作设备标识。卸载重装或清除数据后，输入同一号码即可取回备份。",
                        confirmLabel = "绑定并继续",
                        dismissible = false,
                        onDismiss = {},
                        onConfirm = viewModel::bindPhone
                    )
                }
            }
        }
    }
}

/**
 * 从屏幕左右边缘水平滑动返回：只在边缘起手且水平位移足够时触发，避免影响列表滑动。
 */
private fun Modifier.edgeSwipeBack(enabled: Boolean, onBack: () -> Unit): Modifier {
    if (!enabled) return this
    return pointerInput(enabled) {
        val edge = 18.dp.toPx()
        val threshold = 64.dp.toPx()
        val slop = 12.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val fromLeft = down.position.x <= edge
            val fromRight = down.position.x >= size.width - edge
            if (!fromLeft && !fromRight) return@awaitEachGesture
            val startX = down.position.x
            val startY = down.position.y
            var lastX = startX
            var lastY = startY
            var horizontal = false
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                lastX = change.position.x
                lastY = change.position.y
                val dx = lastX - startX
                val dy = lastY - startY
                if (abs(dx) > slop && abs(dx) > abs(dy) * 1.2f) {
                    horizontal = true
                    change.consume()
                }
                if (!change.pressed) break
            }
            val dx = lastX - startX
            val dy = lastY - startY
            if (horizontal && abs(dx) > threshold && abs(dx) > abs(dy) * 1.2f) {
                if ((fromLeft && dx > 0) || (fromRight && dx < 0)) onBack()
            }
        }
    }
}

@Composable
private fun SystemBars(
    lightStatusIcons: Boolean,
    lightNavigationIcons: Boolean
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity() ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.isAppearanceLightStatusBars = !lightStatusIcons
            controller.isAppearanceLightNavigationBars = !lightNavigationIcons
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun BottomBar(
    route: Route,
    onTab: (Route) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    val tabs = listOf(
        Triple(Route.Home, "明细", Icons.AutoMirrored.Filled.ReceiptLong),
        Triple(Route.Charts, "图表", Icons.Filled.PieChart),
        null,
        Triple(Route.Monthly, "月账单", Icons.Filled.CalendarMonth),
        Triple(Route.Settings, "我的", Icons.Filled.Person)
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        shadowElevation = 20.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(66.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                if (tab == null) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .shadow(7.dp, CircleShape)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(palette.gradientStart, palette.gradientEnd)
                                    )
                                )
                                .clickable(onClick = onAdd),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = "快速记账",
                                tint = Color.White,
                                modifier = Modifier.size(27.dp)
                            )
                        }
                    }
                } else {
                    val (tabRoute, label, icon) = tab
                    val selected = route == tabRoute
                    // 整格点击会画出矩形水波纹，这里只保留选中态的胶囊底
                    val tabInteraction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = tabInteraction,
                                indication = null
                            ) { onTab(tabRoute) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(26.dp)
                                .width(44.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(if (selected) palette.brandSoft else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                icon,
                                contentDescription = label,
                                tint = if (selected) palette.brand else palette.muted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            label,
                            fontSize = 10.sp,
                            color = if (selected) palette.brand else palette.muted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    onCategory: () -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = AppTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        shape = RoundedCornerShape(palette.cardRadius),
        color = Color.White,
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "已选 $count 项",
                style = MaterialTheme.typography.titleSmall,
                color = palette.ink
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onCancel) {
                Text("取消", color = palette.muted)
            }
            TextButton(onClick = onCategory) {
                Text("切换分类", color = palette.brand)
            }
            TextButton(onClick = onDelete) {
                Text("删除", color = palette.expense)
            }
        }
    }
}
