package com.example.habittracker.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.*
import com.example.habittracker.util.HabitAiAssistant
import com.example.habittracker.util.HabitExportUtil
import com.example.habittracker.util.StreakCalculator
import com.example.habittracker.worker.HabitWorkScheduler
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * 应用核心 ViewModel，作为 UI 层与数据层之间的唯一状态源。
 *
 * 职责概览：
 * - 通过 Room Flow 暴露习惯、积分、奖励计划等响应式数据
 * - 处理打卡 / 补签 / 撤销打卡及积分联动
 * - 调度 WorkManager 提醒任务
 * - 调用 AI 助手进行目标拆解与打卡鼓励
 * - 管理应用启动就绪状态（配合 SplashScreen）
 */
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = AppDatabase.getDatabase(application).habitDao()
    private val context: Context = application.applicationContext

    /** AI 鼓励语一次性事件流；使用 SharedFlow 避免重复消费 */
    private val _aiMessage = MutableSharedFlow<String>()
    val aiMessage = _aiMessage.asSharedFlow()

    /** 通用 UI 提示（导出结果、兑换反馈等） */
    private val _uiMessage = MutableSharedFlow<String>()
    val uiMessage = _uiMessage.asSharedFlow()

    /** 数据库预加载完成后置 true，MainActivity 据此关闭启动页 */
    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    /** 全部习惯列表，Eagerly 订阅确保始终有最新数据 */
    val habits: StateFlow<List<HabitEntity>> =
        dao.getAllHabits().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** 当前可用积分（可兑换奖励） */
    val availablePoints: StateFlow<Int> =
        dao.getUserSettingsFlow()
            .map { it?.availablePoints ?: 0 }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Lazily, 0)

    /** 历史累计积分 */
    val totalPoints: StateFlow<Int> =
        dao.getUserSettingsFlow()
            .map { it?.totalPoints ?: 0 }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Lazily, 0)

    val rewardPlans: StateFlow<List<RewardPlanEntity>> =
        dao.getAllRewardPlans().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val darkModeEnabled: StateFlow<Boolean> =
        dao.getUserSettingsFlow()
            .map { it?.darkModeEnabled ?: false }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Lazily, false)

    /** AI 目标拆解建议列表 */
    private val _suggestedHabits = MutableStateFlow<List<String>>(emptyList())
    val suggestedHabits: StateFlow<List<String>> = _suggestedHabits

    /** AI 拆解请求进行中标志，用于显示加载动画 */
    private val _isDecomposing = MutableStateFlow(false)
    val isDecomposing: StateFlow<Boolean> = _isDecomposing

    init {
        viewModelScope.launch {
            // 并行预加载：用户设置、习惯列表、奖励计划
            val settingJob = launch {
                if (dao.getUserSettingsSync() == null) {
                    dao.insertUserSettings(UserSettingsEntity())
                }
            }
            val habitsJob = launch {
                habits.first() // 触发 Flow 首次采集，数据进入 StateFlow 缓存
            }
            val rewardsJob = launch {
                rewardPlans.first()
            }

            settingJob.join()
            habitsJob.join()
            rewardsJob.join()

            delay(100) // 短暂延迟，避免启动页闪烁
            _isReady.value = true
        }
    }

    /**
     * 调用 AI 将大目标拆解为 2~5 个可执行的微习惯。
     * 结果写入 [suggestedHabits]，供 AddHabitScreen 展示。
     */
    fun decomposeHabitGoal(goal: String) {
        if (goal.isBlank()) return
        viewModelScope.launch {
            _isDecomposing.value = true
            val results = HabitAiAssistant.decomposeGoal(goal)
            _suggestedHabits.value = results
            _isDecomposing.value = false
        }
    }

    /** 清空 AI 建议，离开编辑页或用户手动关闭时调用 */
    fun clearSuggestions() {
        _suggestedHabits.value = emptyList()
    }

    /** 从内存中的 habits StateFlow 查找，无需额外数据库查询 */
    fun getHabitById(id: Long): HabitEntity? {
        return habits.value.find { it.id == id }
    }

    /** 返回某习惯的打卡日志 Flow，DetailScreen 用于图表与日历 */
    fun getLogsForHabit(habitId: Long): Flow<List<CheckLogEntity>> {
        return dao.getLogsByHabit(habitId)
    }

    /**
     * 新建习惯并注册 WorkManager 提醒任务。
     *
     * @param selectedDays 逗号分隔的重复日，如 `"1,3,5"`
     * @param pointsPerCheckIn 每次打卡奖励积分，最小为 0
     */
    fun addHabit(
        name: String,
        reminderTime: String,
        selectedDays: String,
        pointsPerCheckIn: Int = 10
    ) {
        viewModelScope.launch {
            val habit =
                HabitEntity(
                    name = name,
                    reminderTime = reminderTime,
                    selectedDays = selectedDays,
                    points = pointsPerCheckIn.coerceAtLeast(0)
                )
            val id = dao.insertHabit(habit)
            val habitWithId = habit.copy(id = id)
            HabitWorkScheduler.schedule(context, habitWithId)
        }
    }

    fun addRewardPlan(title: String, pointsRequired: Int, description: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            dao.insertRewardPlan(
                RewardPlanEntity(
                    title = title.trim(),
                    pointsRequired = pointsRequired.coerceAtLeast(0),
                    description = description.trim()
                )
            )
        }
    }

    fun updateRewardPlan(plan: RewardPlanEntity) {
        viewModelScope.launch { dao.updateRewardPlan(plan) }
    }

    fun deleteRewardPlan(plan: RewardPlanEntity) {
        viewModelScope.launch { dao.deleteRewardPlan(plan) }
    }

    /**
     * 兑换奖励：校验可用积分是否足够，扣减后发送成功提示。
     * 积分不足时通过 [uiMessage] 通知 UI。
     */
    fun redeemReward(plan: RewardPlanEntity) {
        viewModelScope.launch {
            val current = dao.getUserSettingsSync() ?: UserSettingsEntity()
            if (current.availablePoints < plan.pointsRequired) {
                _uiMessage.emit("可用积分不足，无法兑换")
                return@launch
            }
            dao.updateUserSettings(
                current.copy(availablePoints = current.availablePoints - plan.pointsRequired)
            )
            _uiMessage.emit("兑换成功：${plan.title}")
        }
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            val current = dao.getUserSettingsSync() ?: UserSettingsEntity()
            dao.insertUserSettings(current.copy(darkModeEnabled = enabled))
        }
    }

    /** 将习惯列表导出为 Excel 兼容 HTML 文件到系统下载目录 */
    fun exportHabits() {
        viewModelScope.launch {
            val result = HabitExportUtil.exportHabits(context, habits.value)
            _uiMessage.emit(result.getOrElse { "导出失败：${it.message ?: "未知错误"}" })
        }
    }

    /** 更新习惯信息并重新调度提醒（时间或开关变更时） */
    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch {
            dao.updateHabit(habit)
            HabitWorkScheduler.schedule(context, habit)
        }
    }

    /** 删除习惯及其全部打卡日志（Room 级联），同时取消提醒任务 */
    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch { dao.deleteHabit(habit) }
        HabitWorkScheduler.cancelWork(context, habit.id)
    }

    /** 切换习惯启用/禁用；禁用后取消 WorkManager 任务 */
    fun toggleHabit(habit: HabitEntity) {
        viewModelScope.launch {
            val updated = habit.copy(isEnabled = !habit.isEnabled)
            dao.updateHabit(updated)
            HabitWorkScheduler.schedule(context, habit)
        }
    }

    /**
     * 打卡：写入日志、更新 lastCheckDate / targetDays、累加积分，并请求 AI 鼓励语。
     *
     * @param date 打卡日期，默认今天；DetailScreen 补签时传入历史日期
     */
    fun checkIn(habit: HabitEntity, date: String = getCurrentDate()) {
        viewModelScope.launch {
            // 同一天不可重复打卡
            if (dao.getLogByDate(habit.id, date) != null) return@launch

            val isToday = date == getCurrentDate()
            val updatedHabit =
                habit.copy(
                    // 仅当打卡日为今天时才更新 lastCheckDate
                    lastCheckDate = if (isToday) date else habit.lastCheckDate,
                    targetDays = habit.targetDays + 1
                )
            dao.updateHabit(updatedHabit)

            dao.insertCheckLog(CheckLogEntity(habitId = habit.id, date = date))
            adjustTotalPoints(habit.points.coerceAtLeast(0))

            val logs = dao.getLogsByHabitSync(habit.id)
            val streak = calculateStreak(logs, habit)

            try {
                val message = HabitAiAssistant.fetchEncouragement(habit.name, streak)
                _aiMessage.emit(message)
            } catch (_: Exception) {
                _aiMessage.emit("打卡成功！继续保持！")
            }
        }
    }

    /**
     * 撤销打卡：删除当日日志、回退 targetDays 与积分。
     * 若撤销的是今天的打卡，同时将 lastCheckDate 置 null。
     */
    fun undoCheckIn(habit: HabitEntity, date: String = getCurrentDate()) {
        viewModelScope.launch {
            if (dao.getLogByDate(habit.id, date) == null) return@launch

            val isToday = date == getCurrentDate()
            val updatedHabit =
                habit.copy(
                    lastCheckDate = if (isToday) null else habit.lastCheckDate,
                    targetDays = maxOf(0, habit.targetDays - 1)
                )
            dao.updateHabit(updatedHabit)
            dao.deleteCheckLog(habit.id, date)
            adjustTotalPoints(-habit.points.coerceAtLeast(0))
        }
    }

    /** 补签：对指定历史日期执行打卡逻辑 */
    fun makeUpCheck(habitId: Long, date: String) {
        val habit = getHabitById(habitId) ?: return
        checkIn(habit, date)
    }

    /** 从详情页日历删除某天的打卡记录（与 undoCheckIn 逻辑相同，但通过 ID 查找习惯） */
    fun deleteCheckLog(habitId: Long, date: String) {
        viewModelScope.launch {
            if (dao.getLogByDate(habitId, date) == null) return@launch
            val habit = getHabitById(habitId) ?: return@launch
            val todayStr = getCurrentDate()
            val isToday = (date == todayStr)

            val updatedHabit =
                habit.copy(
                    lastCheckDate = if (isToday) null else habit.lastCheckDate,
                    targetDays = maxOf(0, habit.targetDays - 1)
                )
            dao.updateHabit(updatedHabit)
            dao.deleteCheckLog(habitId, date)
            adjustTotalPoints(-habit.points.coerceAtLeast(0))
        }
    }

    /** 返回当前日期字符串，格式 yyyy-MM-dd */
    private fun getCurrentDate(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

    /**
     * 调整可用积分与累计积分。
     * 两个字段同步增减：打卡加分、撤销/删除日志减分。
     */
    private suspend fun adjustTotalPoints(delta: Int) {
        if (dao.getUserSettingsSync() == null) {
            dao.insertUserSettings(UserSettingsEntity())
        }
        val current = dao.getUserSettingsSync() ?: UserSettingsEntity()
        dao.insertUserSettings(
            current.copy(
                availablePoints = maxOf(0, current.availablePoints + delta),
                totalPoints = maxOf(0, current.totalPoints + delta)
            )
        )
    }

    /** 计算某习惯的当前连续打卡天数，委托给 [StreakCalculator] */
    fun calculateStreak(logs: List<CheckLogEntity>, habit: HabitEntity): Int {
        return StreakCalculator.calculate(logs, habit)
    }
}
