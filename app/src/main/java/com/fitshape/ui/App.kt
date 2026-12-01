package com.fitshape.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fitshape.data.AppViewModel
import com.fitshape.model.PlanDay
import com.fitshape.ui.theme.FitShapeTheme
import kotlinx.coroutines.launch

private data class TabItem(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

/** 选中用实心图标、未选用描边图标——Apple 式靠形状表达选中，而不是填充色块 */
private val TAB_SPECS = listOf(
    TabSpec("今日", Icons.Rounded.Today, Icons.Outlined.Today),
    TabSpec("计划", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    TabSpec("饮食", Icons.Rounded.Restaurant, Icons.Outlined.Restaurant),
    TabSpec("记录", Icons.Rounded.Insights, Icons.Outlined.Insights),
    TabSpec("我的", Icons.Rounded.Person, Icons.Outlined.Person),
)

/** 导航目的地：系统返回键按栈逐层回退 */
private sealed interface Route {
    data class Tab(val index: Int) : Route
    data object Workout : Route
    data object Health : Route
    data object Condition : Route
}

@Composable
fun FitShapeApp(vm: AppViewModel = viewModel()) {
    FitShapeTheme {
        val profile = vm.data.profile
        var backStack by remember { mutableStateOf<List<Route>>(listOf(Route.Tab(0))) }
        val current = backStack.last()
        val tab = (current as? Route.Tab)?.index ?: 0
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        var lastBackPress by remember { mutableLongStateOf(0L) }
        val context = androidx.compose.ui.platform.LocalContext.current

        fun exitApp() {
            var act = context
            while (act is android.content.ContextWrapper && act !is android.app.Activity) {
                act = act.baseContext
            }
            (act as? android.app.Activity)?.finish()
        }

        fun pushWorkout() { backStack = backStack + Route.Workout }
        fun pushHealth() { backStack = backStack + Route.Health }
        fun pushCondition() { backStack = backStack + Route.Condition }
        fun pop() { if (backStack.size > 1) backStack = backStack.dropLast(1) }
        fun switchTab(i: Int) { backStack = listOf(Route.Tab(i)) }

        // 系统返回键统一处理：子页面回上一级；首页二次确认退出（单个 handler 避免重组时状态丢失）
        BackHandler {
            when (current) {
                is Route.Workout, is Route.Health, is Route.Condition -> pop()
                is Route.Tab -> {
                    val now = System.currentTimeMillis()
                    if (now - lastBackPress < 2500L) {
                        exitApp()
                    } else {
                        lastBackPress = now
                        scope.launch { snackbar.showSnackbar("再按一次返回键退出健身计划") }
                    }
                }
            }
        }

        if (profile == null) {
            OnboardingScreen(vm)
        } else {
            // 启动后自动检查一次更新（配置了清单地址才生效，失败静默）
            androidx.compose.runtime.LaunchedEffect(Unit) { vm.autoCheckUpdateOnce() }
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    // 训练/健康建议全屏时隐藏底部导航，避免误触
                    if (current is Route.Tab) {
                        FsTabBar(
                            items = TAB_SPECS,
                            selected = tab,
                            onSelect = { switchTab(it) },
                        )
                    }
                },
            ) { padding ->
                // edge-to-edge 下给状态栏留白，避免顶部按钮贴到刘海/状态栏
                val mod = Modifier.padding(padding).statusBarsPadding()
                when (current) {
                    is Route.Workout -> {
                        val planDay = vm.pendingWorkoutDay
                        if (planDay != null) {
                            WorkoutSessionScreen(vm, planDay, onExit = { pop() })
                        } else {
                            pop()
                        }
                    }
                    is Route.Health -> HealthAdviceScreen(onBack = { pop() })
                    is Route.Condition -> ConditionScreen(vm, onBack = { pop() })
                    is Route.Tab -> androidx.compose.animation.Crossfade(
                        targetState = tab,
                        animationSpec = androidx.compose.animation.core.tween(durationMillis = 180),
                        label = "tabSwitch",
                    ) { activeTab ->
                        when (activeTab) {
                            0 -> HomeScreen(
                                vm, mod,
                                onStartWorkout = { vm.pendingWorkoutDay = it; pushWorkout() },
                                onNavigate = { switchTab(it) },
                                onOpenHealth = { pushHealth() },
                            )
                            1 -> PlanScreen(vm, mod, onStartWorkout = { vm.pendingWorkoutDay = it; pushWorkout() })
                            2 -> FoodScreen(vm, mod)
                            3 -> ProgressScreen(vm, mod)
                            else -> ProfileScreen(
                                vm, mod,
                                onRestart = { switchTab(0) },
                                onOpenHealth = { pushHealth() },
                                onOpenCondition = { pushCondition() },
                            )
                        }
                    }
                }
            }
        }
    }
}
