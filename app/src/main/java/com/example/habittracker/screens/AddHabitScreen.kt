package com.example.habittracker.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.habittracker.viewmodel.MainViewModel

/**
 * 新建 / 编辑习惯页。
 *
 * - [habitId] 为 null 时进入新建模式，否则加载已有习惯数据
 * - 支持 AI 目标拆解、重复周期选择、滚轮时间选择器
 * - 保存后通过 [onHabitSaved] 回调触发通知权限检查
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddHabitScreen(
    viewModel: MainViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    habitId: Long? = null,
    onHabitSaved: () -> Unit = {},
    onNavigateBack: () -> Unit
) {
    val existingHabit = remember(habitId) { habitId?.let { viewModel.getHabitById(it) } }

    var name by remember { mutableStateOf(existingHabit?.name ?: "") }
    // 时间相关状态
    var reminderTime by remember { mutableStateOf(existingHabit?.reminderTime ?: "08:00") }

    var showTimePicker by remember { mutableStateOf(false) }

    var pointsPerCheckInText by remember {
        mutableStateOf(((existingHabit?.points) ?: 10).toString())
    }

    var selectedDays by remember {
        mutableStateOf(
            existingHabit?.selectedDays?.split(",")?.mapNotNull { it.toIntOrNull() }?.toSet()
                ?: setOf(1, 2, 3, 4, 5, 6, 7)
        )
    } // 默认全选
    val weekDays = listOf("一", "二", "三", "四", "五", "六", "日")

    val suggestedHabits by viewModel.suggestedHabits.collectAsState()
    val isDecomposing by viewModel.isDecomposing.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (habitId == null) "新建习惯" else "编辑习惯") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (name.isNotBlank()) {
                                // 将输入框中的积分文本安全转换为 Int。
                                // - 非法输入或空值回退到默认 10 分；
                                // - 使用 coerceAtLeast(0) 防止出现负数积分，保证业务数据安全。
                                val pointsValue =
                                    pointsPerCheckInText
                                        .toIntOrNull()
                                        ?.coerceAtLeast(0)
                                        ?: 10
                                if (habitId == null) {
                                    viewModel.addHabit(
                                        name,
                                        reminderTime,
                                        selectedDays.joinToString(","),
                                        pointsPerCheckIn = pointsValue
                                    )
                                } else {
                                    existingHabit?.let {
                                        viewModel.updateHabit(
                                            it.copy(
                                                name = name,
                                                reminderTime = reminderTime,
                                                selectedDays =
                                                    selectedDays
                                                        .joinToString(
                                                            ","
                                                        ),
                                                points = pointsValue
                                            )
                                        )
                                    }
                                }
                                // 关键需求实现点：
                                // 每次“保存习惯”（包括新建与编辑）后，统一回调上层进行通知权限检查与询问。
                                // 这里不处理权限结果，只负责触发检查动作，确保 AddHabitScreen 关注点单一。
                                onHabitSaved()
                                onNavigateBack()
                            }
                        },
                        enabled = name.isNotBlank(),
                        modifier = Modifier.padding(end = 12.dp)
                    ) { Icon(Icons.Default.Check, contentDescription = "保存") }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .padding(paddingValues)
                    .padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // 1. 习惯名称
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.isEmpty()) viewModel.clearSuggestions()
                    },
                    label = { Text("习惯名称或大目标") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    trailingIcon = {
                        if (name.isNotEmpty()) {
                            IconButton(onClick = { name = "" }) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = "清除",
                                    tint = Color.Gray,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                )

                Spacer(modifier = Modifier.width(8.dp))

                // AI 拆解按钮
                IconButton(
                    onClick = { viewModel.decomposeHabitGoal(name) },
                    enabled = !isDecomposing && name.isNotBlank()
                ) {
                    if (isDecomposing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = "AI 拆解",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // AI 建议列表展示
            if (suggestedHabits.isNotEmpty()) {
                Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(end = 10.dp)) {
                    Text(
                        "AI 建议拆解为以下微习惯 (点击填充):",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { viewModel.clearSuggestions() },
                        modifier = Modifier.size(18.dp)
                    ) {
                        Icon(
                            Icons.Filled.Clear,
                            contentDescription = "取消",
                            tint = Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestedHabits.forEach { suggestion ->
                        SuggestionChip(
                            onClick = {
                                name = suggestion
                                viewModel.clearSuggestions()
                            },
                            label = { Text(suggestion) }
                        )
                    }
                }
            }

            DisposableEffect(Unit) { onDispose { viewModel.clearSuggestions() } }

            OutlinedTextField(
                value = pointsPerCheckInText,
                onValueChange = { new ->
                    if (new.isEmpty() || new.all { it.isDigit() }) {
                        pointsPerCheckInText = new
                    }
                },
                label = { Text("每次打卡奖励积分") },
                // supportingText = { Text("默认 10，打卡成功时累加到总积分") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )

            Text("重复周期 (每周)", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                weekDays.forEachIndexed { index, day ->
                    val dayNum = index + 1
                    val isSelected = selectedDays.contains(dayNum)

                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedDays =
                                if (isSelected) selectedDays - dayNum
                                else selectedDays + dayNum
                        },
                        label = {
                            Text(
                                day,
                                style = MaterialTheme.typography.bodySmall,
                                color =
                                    if (isSelected) Color.White
                                    else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        shape = CircleShape,
                        modifier = Modifier.size(40.dp),
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor =
                                    MaterialTheme.colorScheme.primary.copy(
                                        alpha = 0.7f
                                    )
                            )
                    )
                }
            }

            // 3. 时间选择
            OutlinedTextField(
                value = reminderTime,
                onValueChange = {},
                readOnly = true,
                label = { Text("提醒时间") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                trailingIcon = {
                    IconButton(onClick = { showTimePicker = true }) {
                        // 2. 修复：使用 Icons.Filled.Schedule
                        Icon(Icons.Filled.Schedule, contentDescription = "选择时间")
                    }
                }
            )
        }

        // 4. 时间选择器
        if (showTimePicker) {
            val hours = (0..23).map { it.toString().padStart(2, '0') }
            val minutes = (0..59).map { it.toString().padStart(2, '0') }
            val selectedHourIndex =
                reminderTime.substringBefore(":").toIntOrNull()?.coerceIn(0, 23) ?: 8
            val selectedMinuteIndex =
                reminderTime.substringAfter(":", "00").toIntOrNull()?.coerceIn(0, 59) ?: 0

            var tempHour by remember { mutableStateOf(reminderTime.split(":")[0]) }
            var tempMinute by remember { mutableStateOf(reminderTime.split(":")[1]) }

            AlertDialog(
                onDismissRequest = { showTimePicker = false },
                title = {
                    Text(
                        "选择提醒时间",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                },
                text = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 小时滚轮
                        WheelPicker(
                            items = hours,
                            initialIndex = selectedHourIndex,
                            onItemSelected = { index -> tempHour = hours[index] },
                            modifier = Modifier.weight(1f)
                        )

                        Text(
                            ":",
                            style = MaterialTheme.typography.headlineMedium,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )

                        // 分钟滚轮
                        WheelPicker(
                            items = minutes,
                            initialIndex = selectedMinuteIndex,
                            onItemSelected = { index -> tempMinute = minutes[index] },
                            modifier = Modifier.weight(1f)
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            reminderTime = "$tempHour:$tempMinute"
                            showTimePicker = false
                        }
                    ) { Text("确定") }
                },
                dismissButton = {
                    TextButton(onClick = { showTimePicker = false }) { Text("取消") }
                }
            )
        }
    }
}

/** 水平滚动的颜色选择器（预留组件，当前未在表单中使用） */
@Composable
fun ColorPicker(selectedColor: Int, onColorSelected: (Int) -> Unit) {
    val colors =
        listOf(
            0xFFF44336.toInt(),
            0xFFE91E63.toInt(),
            0xFF9C27B0.toInt(),
            0xFF673AB7.toInt(),
            0xFF3F51B5.toInt(),
            0xFF2196F3.toInt(),
            0xFF03A9F4.toInt(),
            0xFF00BCD4.toInt(),
            0xFF009688.toInt(),
            0xFF4CAF50.toInt(),
            0xFF8BC34A.toInt(),
            0xFFCDDC39.toInt(),
            0xFFFFEB3B.toInt(),
            0xFFFFC107.toInt(),
            0xFFFF9800.toInt(),
            0xFFFF5722.toInt(),
            0xFF795548.toInt(),
            0xFF607D8B.toInt(),
            0xFF9E9E9E.toInt(),
            0xFF424242.toInt(),
            0xFF000000.toInt(),
            0xFF6200EE.toInt(),
            0xFFE040FB.toInt(),
            0xFF1DE9B6.toInt(),
            0xFFFF6D00.toInt(),
            0xFF00E676.toInt(),
            0xFF304FFE.toInt()
        )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        colors.forEach { colorInt ->
            val isSelected = selectedColor == colorInt

            Box(
                modifier =
                    Modifier
                        .size(40.dp) // 外层尺寸
                        .clip(CircleShape)
                        // 核心修改：如果选中，增加一个带边框的背景
                        .background(
                            if (isSelected) Color.Gray.copy(alpha = 0.3f)
                            else Color.Transparent
                        )
                        .border(
                            width = if (isSelected) 3.dp else 0.dp,
                            color =
                                if (isSelected)
                                    MaterialTheme.colorScheme.onSurface
                                else Color.Transparent,
                            shape = CircleShape
                        )
                        .padding(4.dp) // 这里的 padding 产生了“圈住”的视觉间隙
                        .clickable { onColorSelected(colorInt) }
            ) {
                // 内部真正的颜色圆块
                Box(modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(Color(colorInt)))
            }
        }
    }
}

/**
 * 滚轮式选择器，用于时间选择对话框中的小时/分钟列。
 *
 * 滚动停止后自动吸附到最近项并回调 [onItemSelected]。
 */
@Composable
fun WheelPicker(
    items: List<String>,
    initialIndex: Int = 0,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemHeight = 40.dp // 每个选项的高度
    val safeInitialIndex = initialIndex.coerceIn(0, (items.lastIndex).coerceAtLeast(0))
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = safeInitialIndex)

    // 打开选择器时确保滚轮定位到当前时间，新增/编辑场景都可见已有值。
    LaunchedEffect(safeInitialIndex, items.size) {
        if (items.isNotEmpty()) {
            listState.scrollToItem(safeInitialIndex)
            onItemSelected(safeInitialIndex)
        }
    }

    // 监听滚动结束，自动对齐中心位置
    LaunchedEffect(listState.isScrollInProgress) {
        if (!listState.isScrollInProgress) {
            val centerIndex =
                listState.firstVisibleItemIndex +
                        if (listState.firstVisibleItemScrollOffset > 20) 1 else 0
            val target = centerIndex.coerceIn(0, (items.lastIndex).coerceAtLeast(0))
            listState.animateScrollToItem(target)
            if (items.isNotEmpty()) {
                onItemSelected(target)
            }
        }
    }

    Box(modifier = modifier.height(itemHeight * 3), contentAlignment = Alignment.Center) {
        // 中间的选中框高亮
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight),
            color = Color.Gray.copy(alpha = 0.1f),
            shape = MaterialTheme.shapes.small
        ) {}

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = itemHeight) // 前后留空让第一个和最后一个能居中
        ) {
            items(items) { item ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(itemHeight),
                    contentAlignment = Alignment.Center
                ) { Text(text = item, style = MaterialTheme.typography.titleLarge) }
            }
        }
    }
}
