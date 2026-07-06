package com.example.habittracker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.*
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.habittracker.screens.*
import com.example.habittracker.ui.theme.AppTheme
import com.example.habittracker.viewmodel.MainViewModel

/**
 * 应用唯一 Activity，承载 Jetpack Compose 整棵 UI 树。
 *
 * 主要职责：
 * - 安装 SplashScreen，等待 [MainViewModel.isReady] 后关闭
 * - 根据用户偏好切换明/暗主题（Crossfade 过渡）
 * - 管理 Android 13+ 通知权限的询问流程
 * - 提供底部三 Tab 导航（今日 / 习惯 / 更多）及子页面路由
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()

        super.onCreate(savedInstanceState)

        val mainViewModel: MainViewModel by viewModels()
        splashScreen.setKeepOnScreenCondition {
            // 返回 true 则启动页一直停留，返回 false 则消失
            !mainViewModel.isReady.value
        }

        setContent {
            val darkModeEnabled by mainViewModel.darkModeEnabled.collectAsState()

            // 夜间模式切换时使用轻量淡入淡出，降低主题“瞬时跳变”的突兀感。
            Crossfade(
                targetState = darkModeEnabled,
                animationSpec = tween(durationMillis = 260),
                label = "theme-crossfade"
            ) { isDark ->
                AppTheme(darkTheme = isDark, dynamicColor = false) {
                    val context = LocalContext.current
                    // 控制“保存习惯后”的应用内权限询问弹窗。
                    // 这样做的目的：
                    // 1) 满足“每次保存都询问一次”的交互需求；
                    // 2) 规避系统在多次拒绝后可能不再展示原生权限弹窗时，用户感知不到“已触发询问”的问题。
                    var showPermissionAskDialog by remember { mutableStateOf(false) }
                    // 当系统/厂商策略不再展示原生权限弹窗时，改为引导到设置页。
                    // 该弹窗只做“继续询问”的兜底，不会强制用户必须开启。
                    var showSettingsGuideDialog by remember { mutableStateOf(false) }
                    // 记录本次会话中是否发起过系统权限请求。
                    // 原因：`shouldShowRequestPermissionRationale=false` 在“首次请求前”与“被永久拒绝后”
                    // 都可能出现，必须结合历史请求状态才能做正确分支判断。
                    var hasRequestedNotificationPermission by rememberSaveable { mutableStateOf(false) }

                    // 封装跳转通知设置页逻辑，兼容不同 ROM 的设置入口行为差异：
                    // 1) 先尝试通知专属设置页；
                    // 2) 失败则退回到应用详情设置页，用户仍可手动开启通知权限。
                    val openNotificationSettings = {
                        val pkg = context.packageName
                        val notificationSettingsIntent = Intent(
                            Settings.ACTION_APP_NOTIFICATION_SETTINGS
                        ).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }

                        val appDetailIntent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", pkg, null)
                        ).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }

                        try {
                            context.startActivity(notificationSettingsIntent)
                        } catch (_: Exception) {
                            context.startActivity(appDetailIntent)
                        }
                    }

                    // 通知权限请求 Launcher（Android 13+）。
                    // 这里不关心用户是否拒绝：拒绝后不做任何强制措施，符合“仅询问、不拦截”的产品要求。
                    val launcher = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission()
                    ) { isGranted ->
                        // 用户拒绝后不做强制动作。
                        // 但若系统已不再展示原生弹窗（常见于多次拒绝或深度定制 ROM 行为），
                        // 则给出“前往设置页”的可选引导，保持每次保存都有可见询问路径。
                        if (!isGranted && hasRequestedNotificationPermission) {
                            val canStillShowSystemDialog =
                                this@MainActivity.shouldShowRequestPermissionRationale(
                                    Manifest.permission.POST_NOTIFICATIONS
                                )
                            if (!canStillShowSystemDialog) {
                                showSettingsGuideDialog = true
                            }
                        }
                    }

                    // 统一封装权限检查逻辑，供“保存习惯后”重复调用。
                    // 需求要求每次保存都检查一次，没有权限就发起系统权限弹窗。
                    val requestNotificationPermissionIfNeeded = {
                        // Android 13 以下不存在运行时通知权限，直接跳过检查。
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val isGranted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED

                            // 只有在尚未授权时才弹应用内询问框。
                            // 用户点击“去授权”后再触发系统权限请求；
                            // 用户点击“暂不授权”则直接关闭，不做其他处理。
                            if (!isGranted) {
                                showPermissionAskDialog = true
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        MainNavigation(
                            mainViewModel = mainViewModel,
                            onHabitSaved = requestNotificationPermissionIfNeeded
                        ) // 进入导航
                    }

                    if (showPermissionAskDialog) {
                        AlertDialog(
                            onDismissRequest = { showPermissionAskDialog = false },
                            title = { Text("开启通知权限") },
                            text = { Text("为了按时提醒你打卡，建议开启通知权限。现在去授权吗？") },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showPermissionAskDialog = false
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            // 对深度定制机兼容处理：
                                            // 如果已经请求过且系统判断不应再显示原生弹窗，
                                            // 直接引导去设置页，避免点击后“无任何反馈”。
                                            val canStillShowSystemDialog =
                                                this@MainActivity.shouldShowRequestPermissionRationale(
                                                    Manifest.permission.POST_NOTIFICATIONS
                                                )
                                            val shouldOpenSettingsDirectly =
                                                hasRequestedNotificationPermission &&
                                                    !canStillShowSystemDialog

                                            if (shouldOpenSettingsDirectly) {
                                                showSettingsGuideDialog = true
                                            } else {
                                                hasRequestedNotificationPermission = true
                                                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                        }
                                    }
                                ) { Text("去授权") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showPermissionAskDialog = false }) {
                                    Text("暂不授权")
                                }
                            }
                        )
                    }

                    if (showSettingsGuideDialog) {
                        AlertDialog(
                            onDismissRequest = { showSettingsGuideDialog = false },
                            title = { Text("通知权限未开启") },
                            text = {
                                Text("当前系统可能不会再次弹出授权窗口。你可以前往系统设置手动开启通知权限。")
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showSettingsGuideDialog = false
                                        openNotificationSettings()
                                    }
                                ) { Text("去设置") }
                            },
                            dismissButton = {
                                TextButton(onClick = { showSettingsGuideDialog = false }) {
                                    Text("暂不设置")
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * 应用主导航容器：Scaffold + BottomBar + NavHost。
 *
 * 路由表：
 * - `today`   — 今日打卡页（起始页）
 * - `habits`  — 习惯管理列表
 * - `more`    — 积分、奖励、工具
 * - `add`     — 新建习惯
 * - `edit/{id}` — 编辑习惯（复用 AddHabitScreen）
 * - `detail/{id}` — 习惯详情（图表 + 日历）
 *
 * @param onHabitSaved 保存习惯后的回调，由 MainActivity 注入权限检查逻辑
 */
@Composable
fun MainNavigation(
    mainViewModel: MainViewModel,
    onHabitSaved: () -> Unit
) {
    val navController = rememberNavController()
    val currentBackStack by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStack?.destination?.route

    Scaffold(
        bottomBar = {
            // 隐藏子页面的底部导航栏
            if (currentRoute == "today" || currentRoute == "habits" || currentRoute == "more") {
                NavigationBar { // 使用 Material 3 的 NavigationBar
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Home, contentDescription = "今日") },
                        label = { Text("今日") },
                        selected = currentRoute == "today",
                        onClick = {
                            navigateToStart(navController,"today")
                        }
                    )
                    NavigationBarItem(
                        icon = {
                            Icon(Icons.Default.CalendarMonth, contentDescription = "习惯")
                        },
                        label = { Text("习惯") },
                        selected = currentRoute == "habits",
                        onClick = {
                            navigateToStart(navController,"habits")
                        }
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.MoreHoriz, contentDescription = "更多") },
                        label = { Text("更多") },
                        selected = currentRoute == "more",
                        onClick = {
                            navigateToStart(navController,"more")
                        }
                    )
                }
            }
        }
    ) { paddingValues ->
        NavHost(
            navController = navController,
            startDestination = "today",
            modifier = Modifier.padding(paddingValues)
        ) {
            composable("today") {
                TodayScreen(
                    viewModel = mainViewModel,
                    onNavigateToDetail = { id -> navController.navigate("detail/$id") }
                )
            }
            composable("habits") {
                HomeScreen(
                    viewModel = mainViewModel,
                    onNavigateToDetail = { id -> navController.navigate("detail/$id") },
                    onNavigateToAdd = { navController.navigate("add") },
                    onNavigateToEdit = { id -> navController.navigate("edit/$id") }
                )
            }
            composable("more") {
                val availablePoints by mainViewModel.availablePoints.collectAsState()
                val totalPoints by mainViewModel.totalPoints.collectAsState()
                val rewardPlans by mainViewModel.rewardPlans.collectAsState()
                val darkModeEnabled by mainViewModel.darkModeEnabled.collectAsState()
                MoreScreen(
                    availablePoints = availablePoints,
                    totalPoints = totalPoints,
                    rewardPlans = rewardPlans,
                    darkModeEnabled = darkModeEnabled,
                    uiMessageFlow = mainViewModel.uiMessage,
                    onAddRewardPlan = { title, required, desc ->
                        mainViewModel.addRewardPlan(title, required, desc)
                    },
                    onEditRewardPlan = { mainViewModel.updateRewardPlan(it) },
                    onDeleteRewardPlan = { mainViewModel.deleteRewardPlan(it) },
                    onRedeemRewardPlan = { mainViewModel.redeemReward(it) },
                    onExportHabits = { mainViewModel.exportHabits() },
                    onToggleDarkMode = { mainViewModel.toggleDarkMode(it) }
                )
            }
            composable("add") {
                AddHabitScreen(
                    viewModel = mainViewModel,
                    onHabitSaved = onHabitSaved,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable("detail/{habitId}") { backStackEntry ->
                val id = backStackEntry.arguments?.getString("habitId")?.toLongOrNull() ?: 0L
                DetailScreen(
                    habitId = id,
                    viewModel = mainViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
            composable("edit/{habitId}") { backStackEntry ->
                val id = backStackEntry.arguments?.getString("habitId")?.toLongOrNull() ?: 0L
                // 重用 AddHabitScreen，传入 habitId 进入编辑模式
                AddHabitScreen(
                    viewModel = mainViewModel,
                    habitId = id,
                    onHabitSaved = onHabitSaved,
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}

/**
 * 底部 Tab 切换时的导航策略：
 * - popUpTo 起始页并 saveState，避免 BackStack 无限增长
 * - launchSingleTop 防止重复实例
 * - restoreState 恢复 Tab 之前的滚动位置等状态
 */
private fun navigateToStart(navController: NavHostController, route: String){
    navController.navigate(route) {
        // 弹出到导航图的起始目的地，避免堆叠大量页面
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        // 避免在栈顶重复创建实例
        launchSingleTop = true
        // 恢复之前保存的状态
        restoreState = true
    }
}

