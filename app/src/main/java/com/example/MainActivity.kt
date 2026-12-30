package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.PtaskView
import com.example.notifications.ReminderScheduler
import com.example.ui.ActiveSheet
import com.example.ui.PtaskRoot
import com.example.ui.PtaskViewModel
import com.example.ui.PtaskViewModelFactory
import com.example.ui.theme.PtaskTheme
import com.example.widget.PtaskWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val pendingDeepLink = MutableStateFlow<String?>(null)
    private val pendingQuickAdd = MutableStateFlow(false)
    private val pendingTargetRoute = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingDeepLink.value = intent?.data?.toString()
        pendingQuickAdd.value = intent?.getBooleanExtra(PtaskWidgetProvider.EXTRA_QUICK_ADD, false) == true
        pendingTargetRoute.value = intent?.getStringExtra(ReminderScheduler.EXTRA_TARGET_ROUTE)
        val container = (application as PtaskApp).container
        setContent {
            val vm: PtaskViewModel = viewModel(factory = PtaskViewModelFactory(application, container))
            val state by vm.uiState.collectAsStateWithLifecycle()
            val deepLink by pendingDeepLink.collectAsStateWithLifecycle()
            val quickAdd by pendingQuickAdd.collectAsStateWithLifecycle()
            val targetRoute by pendingTargetRoute.collectAsStateWithLifecycle()
            val isDark = state.settings.theme == "dark"

            LaunchedEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    navigationBarStyle = if (isDark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                )
            }

            LaunchedEffect(deepLink, state.loaded) {
                val raw = deepLink ?: return@LaunchedEffect
                if (state.loaded) {
                    vm.handleDeepLink(raw)
                    pendingDeepLink.value = null
                }
            }

            LaunchedEffect(quickAdd, state.loaded) {
                if (quickAdd && state.loaded) {
                    vm.openSheet(ActiveSheet.TaskEditor(presetDue = state.todayKey))
                    pendingQuickAdd.value = false
                }
            }

            LaunchedEffect(targetRoute, state.loaded) {
                val route = targetRoute ?: return@LaunchedEffect
                if (state.loaded) {
                    when {
                        route == "habits" -> vm.selectView(PtaskView.HABITS)
                        route == "evening" -> {
                            vm.selectView(PtaskView.STATS)
                            vm.openEveningReview(force = true)
                        }
                        route == "ritual" -> {
                            vm.selectView(PtaskView.STATS)
                            vm.openSundayRitual()
                        }
                        route.startsWith("task_focus:") -> {
                            val tid = route.removePrefix("task_focus:")
                            vm.selectView(PtaskView.TASKS)
                            if (tid.isNotBlank()) vm.startFocusForTask(tid)
                        }
                        route.startsWith("task_edit:") -> {
                            val tid = route.removePrefix("task_edit:")
                            vm.selectView(PtaskView.TASKS)
                            if (tid.isNotBlank()) vm.openSheet(ActiveSheet.TaskEditor(taskId = tid))
                        }
                        else -> vm.selectView(PtaskView.TASKS)
                    }
                    pendingTargetRoute.value = null
                }
            }

            PtaskTheme(
                seedHex = state.settings.seed,
                darkTheme = isDark
            ) {
                PtaskRoot(vm = vm, state = state)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.toString()?.let { pendingDeepLink.value = it }
        if (intent.getBooleanExtra(PtaskWidgetProvider.EXTRA_QUICK_ADD, false)) {
            pendingQuickAdd.value = true
        }
        intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_ROUTE)?.let {
            pendingTargetRoute.value = it
        }
    }
}
