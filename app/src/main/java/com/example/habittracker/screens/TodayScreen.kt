package com.example.habittracker.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.habittracker.data.HabitEntity
import com.example.habittracker.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.*

/**
 * 今日打卡页（底部 Tab「今日」，应用起始页）。
 *
 * 根据当前星期几过滤 [HabitEntity.selectedDays]，仅展示今天需要完成且已启用的习惯。
 * 打卡成功后通过 Snackbar 展示 AI 鼓励语（监听 [MainViewModel.aiMessage]）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    viewModel: MainViewModel = viewModel(),
    onNavigateToDetail: (Long) -> Unit
) {
    val allHabits by viewModel.habits.collectAsState()

    val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    val topDate = SimpleDateFormat("MM/dd", Locale.getDefault()).format(Date())
    val weekText = SimpleDateFormat("EEEE", Locale.CHINA).format(Date())

    // Calendar.DAY_OF_WEEK: 1=周日 … 7=周六；转换为应用内 1=周一 … 7=周日
    val calendar = Calendar.getInstance()
    val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
    val myDayOfWeek = if (dayOfWeek == Calendar.SUNDAY) 7 else dayOfWeek - 1

    val todayHabits =
        remember(allHabits, myDayOfWeek) {
            allHabits.filter { habit ->
                habit.isEnabled &&
                        habit.selectedDays.split(",").any { it == myDayOfWeek.toString() }
            }
        }

    val snackbarHostState = remember { SnackbarHostState() }

    // 使用 LaunchedEffect 监听一次性事件流
    LaunchedEffect(Unit) {
        viewModel.aiMessage.collect { message ->
            // 只有当 ViewModel 发送 emit 时，这里才会执行
            if (message.isNotBlank()) {
                snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("今日概览") },
                navigationIcon = {
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(
                            topDate,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(weekText, style = MaterialTheme.typography.labelSmall)
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        if (todayHabits.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors =
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                ) {
                    Text(
                        "今天没有任务，好好休息吧！",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp)
            ) {
                items(todayHabits) { habit ->
                    TodayHabitCard(
                        habit = habit,
                        isDone = habit.lastCheckDate == todayStr,
                        onToggle = {
                            if (habit.lastCheckDate == todayStr) {
                                viewModel.undoCheckIn(habit)
                            } else {
                                viewModel.checkIn(habit)
                            }
                        },
                        onClick = { onNavigateToDetail(habit.id) }
                    )
                }
            }
        }
    }
}

/**
 * 今日习惯卡片：已完成时背景变绿，右侧按钮切换打卡/撤销。
 *
 * @param isDone 是否已在今天打卡（比较 lastCheckDate 与 todayStr）
 */
@Composable
fun TodayHabitCard(
    habit: HabitEntity,
    isDone: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor =
                if (isDone) Color(0xFFC8E6C9)
                else MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = habit.name,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color =
                        if (isDone) Color(0xFF2E7D32)
                        else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Text(
                    text = if (isDone) "已完成，真棒！" else "点击右侧按钮打卡",
                    style = MaterialTheme.typography.bodyMedium,
                    color =
                        if (isDone) Color(0xFF2E7D32).copy(0.8f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            // 打卡按钮
            IconButton(onClick = { onToggle() }, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "打卡",
                    tint = if (isDone) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}
