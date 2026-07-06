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

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = AppDatabase.getDatabase(application).habitDao()
    private val context: Context = application.applicationContext

    // 使用 SharedFlow 代替 StateFlow，因为它是一次性事件
    private val _aiMessage = MutableSharedFlow<String>()
    val aiMessage = _aiMessage.asSharedFlow()
    private val _uiMessage = MutableSharedFlow<String>()
    val uiMessage = _uiMessage.asSharedFlow()

    /* 标记初始化是否完成 */
    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    val habits: StateFlow<List<HabitEntity>> =
        dao.getAllHabits().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val availablePoints: StateFlow<Int> =
        dao.getUserSettingsFlow()
            .map { it?.availablePoints ?: 0 }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Lazily, 0)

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

    private val _suggestedHabits = MutableStateFlow<List<String>>(emptyList())
    val suggestedHabits: StateFlow<List<String>> = _suggestedHabits

    private val _isDecomposing = MutableStateFlow(false)
    val isDecomposing: StateFlow<Boolean> = _isDecomposing

    init {
        viewModelScope.launch {
            // 使用 launch { } 并行开启多个任务
            val settingJob = launch{
                if (dao.getUserSettingsSync() == null) {
                    dao.insertUserSettings(UserSettingsEntity())
                }
            }
            // 预加载首屏数据到热流中
            val habitsJob = launch {
                habits.first() // 触发 Flow 的第一次采集，确保内存中有数据
            }
            val rewardsJob = launch {
                rewardPlans.first()
            }

            settingJob.join()
            habitsJob.join()
            rewardsJob.join()

            delay(100)
            // 数据库初始化完成后，将状态设为 true
            _isReady.value = true
        }
    }

    fun decomposeHabitGoal(goal: String) {
        if (goal.isBlank()) return
        viewModelScope.launch {
            _isDecomposing.value = true
            val results = HabitAiAssistant.decomposeGoal(goal)
            _suggestedHabits.value = results
            _isDecomposing.value = false
        }
    }

    fun clearSuggestions() {
        _suggestedHabits.value = emptyList()
    }

    fun getHabitById(id: Long): HabitEntity? {
        return habits.value.find { it.id == id }
    }

    fun getLogsForHabit(habitId: Long): Flow<List<CheckLogEntity>> {
        return dao.getLogsByHabit(habitId)
    }

    /**
     * 添加习惯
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
            val id =  dao.insertHabit(habit)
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

    fun exportHabits() {
        viewModelScope.launch {
            val result = HabitExportUtil.exportHabits(context, habits.value)
            _uiMessage.emit(result.getOrElse { "导出失败：${it.message ?: "未知错误"}" })
        }
    }

    fun updateHabit(habit: HabitEntity) {
        viewModelScope.launch {
            dao.updateHabit(habit)
            HabitWorkScheduler.schedule(context, habit)
        }
    }

    // 删除习惯
    fun deleteHabit(habit: HabitEntity) {
        viewModelScope.launch { dao.deleteHabit(habit) }
        HabitWorkScheduler.cancelWork(context, habit.id)
    }

    // 切换习惯开启/关闭状态
    fun toggleHabit(habit: HabitEntity) {
        viewModelScope.launch {
            val updated = habit.copy(isEnabled = !habit.isEnabled)
            dao.updateHabit(updated)
            HabitWorkScheduler.schedule(context, habit)
        }
    }

    // 打卡
    fun checkIn(habit: HabitEntity, date: String = getCurrentDate()) {
        viewModelScope.launch {
            if (dao.getLogByDate(habit.id, date) != null) return@launch

            val isToday = date == getCurrentDate()
            val updatedHabit =
                habit.copy(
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

    // 撤销打卡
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

    // 补签
    fun makeUpCheck(habitId: Long, date: String) {
        val habit = getHabitById(habitId) ?: return
        checkIn(habit, date)
    }

    fun deleteCheckLog(habitId: Long, date: String) {
        viewModelScope.launch {
            if (dao.getLogByDate(habitId, date) == null) return@launch
            val habit = getHabitById(habitId) ?: return@launch
            // 判断是否是今天
            val todayStr = getCurrentDate()
            val isToday = (date == todayStr)

            // 如果是今天，把 lastCheckDate 设为 null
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

    private fun getCurrentDate(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }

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

    fun calculateStreak(logs: List<CheckLogEntity>, habit: HabitEntity): Int {
        return StreakCalculator.calculate(logs, habit)
    }
}
