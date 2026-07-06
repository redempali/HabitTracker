package com.example.habittracker.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.habittracker.data.HabitEntity
import com.example.habittracker.ui.theme.outlineLight
import com.example.habittracker.ui.theme.primaryLight
import com.example.habittracker.viewmodel.MainViewModel

/**
 * 习惯管理页（底部 Tab「习惯」）。
 *
 * 展示全部习惯的列表，支持启用/禁用、编辑、删除和跳转详情。
 * 空列表时显示引导文案。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateToDetail: (Long) -> Unit,
    onNavigateToAdd: () -> Unit,
    onNavigateToEdit: (Long) -> Unit
) {
    val habits by viewModel.habits.collectAsState()

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("我的习惯") },
                actions = {
                    IconButton(
                        modifier = Modifier.padding(end = 16.dp),
                        onClick = { onNavigateToAdd() }
                    ) { Icon(Icons.Default.Add, contentDescription = "添加习惯") }
                }
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { paddingValues ->
        if (habits.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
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
                        "你还没有添加习惯，赶快点击「+」添加一个吧！",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        } else {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp)
            ) {
                items(habits) { habit ->
                    HabitCard(
                        habit = habit,
                        onToggleEnable = { viewModel.toggleHabit(habit) }, // 接入切换开关
                        onDelete = { viewModel.deleteHabit(habit) }, // 接入删除
                        onEdit = { onNavigateToEdit(habit.id) },
                        onItemClick = { onNavigateToDetail(habit.id) }
                    )
                }
            }
        }
    }
}

/**
 * 单个习惯卡片：左侧开关、中间名称/时间、右侧编辑/删除。
 *
 * 禁用状态下卡片不可点击进入详情，避免误操作。
 */
@Composable
fun HabitCard(
    habit: HabitEntity,
    onToggleEnable: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onItemClick: () -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .clickable(enabled = habit.isEnabled, onClick = onItemClick),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        shape = MaterialTheme.shapes.large
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp, vertical = 24.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 开关放左侧，绿色
            Switch(
                checked = habit.isEnabled,
                onCheckedChange = { onToggleEnable() },
                colors =
                    SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = primaryLight,
                        uncheckedThumbColor = Color.White,
                        uncheckedTrackColor = outlineLight
                    ),
                modifier = Modifier.padding(end = 16.dp)
            )
            // 中间显示名称和时间
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = habit.name,
                    style =
                        MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                Text(
                    text = habit.reminderTime,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // 右侧编辑和删除按钮，描边风格
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "编辑",
                        tint = outlineLight,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = { showDialog = true }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = "删除",
                        tint = outlineLight,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        if (showDialog) {
            AlertDialog(
                title = { Text(text = "确认删除") },
                text = { Text(text = "确定要永久删除这条数据吗？操作不可撤销。") },
                onDismissRequest = { showDialog = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onDelete()
                            showDialog = false
                        }
                    ) { Text("确认") }
                },
                dismissButton = { TextButton(onClick = { showDialog = false }) { Text("取消") } }
            )
        }
    }
}
