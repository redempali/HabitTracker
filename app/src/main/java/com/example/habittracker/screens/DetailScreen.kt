package com.example.habittracker.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.habittracker.viewmodel.MainViewModel
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import kotlin.math.ceil
import java.text.SimpleDateFormat
import java.util.*

/**
 * 习惯详情页：展示累计打卡、当前连胜、近 7 天趋势图和月历。
 *
 * 月历支持左右切换月份；点击日期可补签或取消该日打卡。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailScreen(
    habitId: Long,
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    val logs by viewModel.getLogsForHabit(habitId).collectAsState(initial = emptyList())
    val habit = viewModel.getHabitById(habitId)
    val streak = viewModel.calculateStreak(logs, habit!!)

    // 使用 Set 做 O(1) 查询，避免图表和日历重复 contains/any 带来的 O(n*m) 扫描。
    val logDateSet = remember(logs) { logs.asSequence().map { it.date }.toSet() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(habit?.name ?: "习惯详情") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp)
                    .verticalScroll(rememberScrollState())
        ) {

            // 数据统计卡片
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors =
                    CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
            ) {
                Row(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("累计打卡", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${logs.size}天",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("当前连续", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "${streak}天",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "近7天打卡趋势",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            // 图表渲染
            AndroidView(
                factory = { context ->
                    LineChart(context).apply {
                        description.isEnabled = false
                        xAxis.apply {
                            position = XAxis.XAxisPosition.BOTTOM
                            granularity = 1f // 确保标签一一对应
                            setDrawGridLines(false)
                            // 这里的 valueFormatter 将被 update 里的逻辑动态覆盖或在此设置
                        }
                        axisRight.isEnabled = false
                        axisLeft.apply {
                            granularity = 1f
                            axisMinimum = 0f
                            axisMaximum = 1.2f // 留一点顶部空间
                            setDrawGridLines(true)
                        }
                        setTouchEnabled(false)
                    }
                },
                update = { chart ->
                    val sdf = SimpleDateFormat("MM-dd", Locale.getDefault()) // 格式化为 月-日
                    val fullSdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    val cal = Calendar.getInstance()
                    cal.add(Calendar.DAY_OF_YEAR, -6)

                    val entries = mutableListOf<Entry>()
                    val dateLabels = mutableListOf<String>()

                    for (i in 0..6) {
                        val dateStr = fullSdf.format(cal.time) // 用于匹配数据库
                        val label = sdf.format(cal.time) // 用于 X 轴显示

                        dateLabels.add(label)
                        val isChecked = if (dateStr in logDateSet) 1f else 0f
                        entries.add(Entry(i.toFloat(), isChecked))
                        cal.add(Calendar.DAY_OF_YEAR, 1)
                    }

                    // 设置 X 轴标签转换器
                    chart.xAxis.valueFormatter =
                        object : com.github.mikephil.charting.formatter.ValueFormatter() {
                            override fun getFormattedValue(value: Float): String {
                                return dateLabels.getOrNull(value.toInt()) ?: ""
                            }
                        }

                    val dataSet =
                        LineDataSet(entries, "打卡趋势").apply {
                            color = 0xFF4C662B.toInt()
                            setDrawCircles(true)
                            circleRadius = 4f
                            setCircleColor(0xFF4C662B.toInt())
                            lineWidth = 2f
                            mode = LineDataSet.Mode.STEPPED

                            setDrawValues(false)
                        }

                    chart.data = LineData(dataSet)
                    chart.invalidate()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "日历",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            SimpleCalendarGrid(
                logDateSet = logDateSet,
                habitColor = MaterialTheme.colorScheme.primaryContainer,
                onDateClick = { date ->
                    if (date in logDateSet) {
                        viewModel.deleteCheckLog(habitId, date)
                    } else {
                        viewModel.makeUpCheck(habitId, date)
                    }
                }
            )
        }
    }
}

/**
 * 简易月历网格：7 列布局，支持月份切换和日期点击。
 *
 * @param logDateSet 已打卡日期集合，O(1) 查询
 * @param onDateClick 点击日期回调；已有记录则删除，否则补签
 */
@Composable
fun SimpleCalendarGrid(logDateSet: Set<String>, habitColor: Color, onDateClick: (String) -> Unit) {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    val weekLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    val monthTitleFormat = SimpleDateFormat("yyyy年MM月", Locale.getDefault())

    // 1. 记录真实的“今天”，仅用于高亮当前实际日期
    val today = remember { Calendar.getInstance() }
    val todayDateString = remember { sdf.format(today.time) }

    // 2. 添加月份偏移量状态：0 为本月，-1 为上个月，1 为下个月
    var monthOffset by remember { mutableIntStateOf(0) }

    // 根据偏移量计算当前需要显示的月份
    val displayMonth = remember(monthOffset) {
        Calendar.getInstance().apply {
            add(Calendar.MONTH, monthOffset)
        }
    }

    // 3. 将日历单元格的计算依赖项改为 monthOffset
    val calendarCells = remember(monthOffset) {
        val startOfMonth = displayMonth.clone() as Calendar
        startOfMonth.apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val daysInMonth = startOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
        // 将 Calendar 的周日=1 转换为以周一为起点的 leading blank 数量
        val firstDayOfWeek = startOfMonth.get(Calendar.DAY_OF_WEEK) // 1=周日 ... 7=周六
        val leadingBlanks = (firstDayOfWeek + 5) % 7 // 转换为周一=0 ... 周日=6
        val totalCellCount = (ceil((leadingBlanks + daysInMonth) / 7.0) * 7).toInt()
        val cells = mutableListOf<CalendarDayCell>()

        repeat(leadingBlanks) { cells.add(CalendarDayCell.Empty) }
        for (day in 1..daysInMonth) {
            val dateString =
                "${startOfMonth.get(Calendar.YEAR)}-" +
                        "${(startOfMonth.get(Calendar.MONTH) + 1).toString().padStart(2, '0')}-" +
                        day.toString().padStart(2, '0')
            cells.add(CalendarDayCell.Day(dayNumber = day, date = dateString))
        }
        while (cells.size < totalCellCount) {
            cells.add(CalendarDayCell.Empty)
        }
        cells
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 4. 修改头部为包含左右切换按钮的 Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { monthOffset-- }) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowLeft,
                    contentDescription = "上个月",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Text(
                text = monthTitleFormat.format(displayMonth.time),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )

            IconButton(onClick = { monthOffset++ }) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowRight,
                    contentDescription = "下个月",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // 周标题行
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            weekLabels.forEach { label ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(7),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.height(320.dp) // 6 行月历 + 留白
        ) {
            items(calendarCells) { cell ->
                when (cell) {
                    CalendarDayCell.Empty -> {
                        Box(modifier = Modifier.aspectRatio(1f))
                    }

                    is CalendarDayCell.Day -> {
                        val isChecked = cell.date in logDateSet
                        // 判断是否为现实中的“今天”，逻辑不变
                        val isToday = cell.date == todayDateString

                        val bgColor =
                            when {
                                isChecked -> habitColor
                                isToday -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                else -> Color.LightGray.copy(alpha = 0.22f)
                            }
                        val textColor =
                            when {
                                isChecked -> Color.Black
                                else -> MaterialTheme.colorScheme.onSurface
                            }

                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(CircleShape)
                                .background(bgColor)
                                .clickable { onDateClick(cell.date) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cell.dayNumber.toString(),
                                color = textColor,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 月历单元格：空白占位或具体日期 */
private sealed interface CalendarDayCell {
    data object Empty : CalendarDayCell
    data class Day(val dayNumber: Int, val date: String) : CalendarDayCell
}
