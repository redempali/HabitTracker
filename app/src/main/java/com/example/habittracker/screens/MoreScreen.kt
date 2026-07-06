package com.example.habittracker.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Redeem
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.habittracker.data.RewardPlanEntity
import kotlinx.coroutines.flow.Flow

/**
 * 「更多」页：积分概览、奖励计划管理、导出与夜间模式开关。
 *
 * 所有业务操作通过回调委托给 MainActivity 注入的 ViewModel 方法，
 * 本 Composable 仅负责 UI 状态（对话框、Snackbar）管理。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoreScreen(
    availablePoints: Int,
    totalPoints: Int,
    rewardPlans: List<RewardPlanEntity>,
    darkModeEnabled: Boolean,
    uiMessageFlow: Flow<String>,
    onAddRewardPlan: (title: String, pointsRequired: Int, description: String) -> Unit,
    onEditRewardPlan: (RewardPlanEntity) -> Unit,
    onDeleteRewardPlan: (RewardPlanEntity) -> Unit,
    onRedeemRewardPlan: (RewardPlanEntity) -> Unit,
    onExportHabits: () -> Unit,
    onToggleDarkMode: (Boolean) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingRedeemPlan by remember { mutableStateOf<RewardPlanEntity?>(null) }
    var pendingDeletePlan by remember { mutableStateOf<RewardPlanEntity?>(null) }
    var editingPlan by remember { mutableStateOf<RewardPlanEntity?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        uiMessageFlow.collect { message ->
            if (message.isNotBlank()) snackbarHostState.showSnackbar(message)
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("更多") }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { paddingValues ->
        MoreScreenContent(
            availablePoints = availablePoints,
            totalPoints = totalPoints,
            rewardPlans = rewardPlans,
            darkModeEnabled = darkModeEnabled,
            paddingValues = paddingValues,
            onEditRewardPlan = { editingPlan = it },
            onDeleteRewardPlan = { pendingDeletePlan = it },
            onShowExportDialog = { showExportDialog = true },
            onToggleDarkMode = onToggleDarkMode,
            onRedeem = { pendingRedeemPlan = it },
            onAddClick = { showAddDialog = true }
        )
    }

    if (showAddDialog) {
        AddRewardPlanDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { title, required, desc ->
                onAddRewardPlan(title, required, desc)
                showAddDialog = false
            }
        )
    }

    editingPlan?.let { plan ->
        EditRewardPlanDialog(
            initialPlan = plan,
            onDismiss = { editingPlan = null },
            onConfirm = { updatedPlan ->
                onEditRewardPlan(updatedPlan)
                editingPlan = null
            }
        )
    }

    if (showExportDialog) {
        ExportFormatDialog(
            onDismiss = { showExportDialog = false },
            onSelect = {
                onExportHabits()
                showExportDialog = false
            }
        )
    }

    pendingRedeemPlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { pendingRedeemPlan = null },
            title = { Text("确认兑换") },
            text = { Text("是否兑换 ${plan.title} ，将消耗 ${plan.pointsRequired} 可用积分？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRedeemRewardPlan(plan)
                        pendingRedeemPlan = null
                    }
                ) { Text("确认") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRedeemPlan = null }) { Text("取消") }
            }
        )
    }

    pendingDeletePlan?.let { plan ->
        AlertDialog(
            onDismissRequest = { pendingDeletePlan = null },
            title = { Text("确认删除") },
            text = { Text("确认删除奖励计划 ${plan.title} 吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRewardPlan(plan)
                        pendingDeletePlan = null
                    }
                ) { Text("确认") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePlan = null }) { Text("取消") }
            }
        )
    }
}

/** 导出格式确认对话框（当前仅支持 Excel 兼容 HTML） */
@Composable
private fun ExportFormatDialog(
    onDismiss: () -> Unit,
    onSelect: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("导出习惯") },
        confirmButton = {
            TextButton(onClick = { onSelect() }) { Text("导出为Excel表格") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 新建奖励计划对话框 */
@Composable
private fun AddRewardPlanDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, pointsRequired: Int, description: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var pointsText by remember { mutableStateOf("10") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("新建奖励计划") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("标题") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = pointsText,
                    onValueChange = { new ->
                        if (new.isEmpty() || new.all { it.isDigit() }) pointsText = new
                    },
                    label = { Text("所需积分") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("说明（可选）") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val pts = pointsText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    onConfirm(title.trim(), pts, description.trim())
                },
                enabled = title.isNotBlank()
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** 编辑已有奖励计划对话框 */
@Composable
private fun EditRewardPlanDialog(
    initialPlan: RewardPlanEntity,
    onDismiss: () -> Unit,
    onConfirm: (RewardPlanEntity) -> Unit
) {
    var title by remember { mutableStateOf(initialPlan.title) }
    var pointsText by remember { mutableStateOf(initialPlan.pointsRequired.toString()) }
    var description by remember { mutableStateOf(initialPlan.description) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑奖励计划") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("标题") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = pointsText,
                    onValueChange = { new ->
                        if (new.isEmpty() || new.all { it.isDigit() }) pointsText = new
                    },
                    label = { Text("所需积分") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("说明（可选）") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val pts = pointsText.toIntOrNull()?.coerceAtLeast(0) ?: 0
                    val updatedPlan =
                        initialPlan.copy(
                            title = title.trim(),
                            pointsRequired = pts,
                            description = description.trim()
                        )
                    onConfirm(updatedPlan)
                },
                enabled = title.isNotBlank()
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

/** 「更多」页主体内容：积分卡片 + 奖励列表 + 工具栏 */
@Composable
private fun MoreScreenContent(
    availablePoints: Int,
    totalPoints: Int,
    rewardPlans: List<RewardPlanEntity>,
    darkModeEnabled: Boolean,
    paddingValues: PaddingValues,
    onEditRewardPlan: (RewardPlanEntity) -> Unit,
    onDeleteRewardPlan: (RewardPlanEntity) -> Unit,
    onShowExportDialog: () -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onAddClick: () -> Unit,
    onRedeem: (RewardPlanEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = "积分",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.padding(start = 10.dp)) {
                        Text(
                            "可用积分：$availablePoints",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "累计积分：$totalPoints",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween, // 让标题和按钮分居两侧
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "奖励计划",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = onAddClick
                ) {
                    Icon(Icons.Default.Add, contentDescription = "添加奖励计划")
                }
            }
        }

        if (rewardPlans.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 20.dp)
                    ) {
                        Text(
                            "你还没有创建奖励计划，点击「+」添加一个激励自己吧！",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        } else {
            items(rewardPlans, key = { it.id }) { plan ->
                RewardPlanCard(
                    plan = plan,
                    onEdit = { onEditRewardPlan(plan) },
                    onDelete = { onDeleteRewardPlan(plan) },
                    onRedeem = { onRedeem(plan) }
                )
            }
        }

        item {
            Text(
                "工具栏",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ToolCard(
                    modifier = Modifier.size(110.dp),
                    icon = Icons.Default.FileDownload,
                    label = "导出习惯",
                    onClick = onShowExportDialog
                )
                ToolCard(
                    modifier = Modifier.size(110.dp),
                    icon = Icons.Default.Bedtime,
                    label = if (darkModeEnabled) "夜间模式已开" else "夜间模式",
                    onClick = { onToggleDarkMode(!darkModeEnabled) },
                    highlighted = darkModeEnabled
                )
            }
        }
    }
}

/** 方形工具入口卡片（导出、夜间模式等） */
@Composable
private fun ToolCard(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false
) {
    Card(
        modifier =
            modifier
                .aspectRatio(1f)
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = onClick),
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (highlighted) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surface
            ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation =
            CardDefaults.cardElevation(defaultElevation = if (highlighted) 3.dp else 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint =
                    if (highlighted) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = label,
                modifier = Modifier.padding(top = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color =
                    if (highlighted) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** 单条奖励计划卡片：点击编辑，右侧兑换/删除 */
@Composable
private fun RewardPlanCard(
    plan: RewardPlanEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRedeem: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    plan.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    "所需积分：${plan.pointsRequired}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (plan.description.isNotBlank()) {
                    Text(
                        plan.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onRedeem) {
                Icon(Icons.Default.Redeem, contentDescription = "兑换", tint = Color(0xFFFF9800))
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "删除",
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
            }
        }
    }
}
