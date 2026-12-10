package com.example.util

import android.os.Build
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

enum class ExamLeaveReason(
    val title: String,
    val detail: String
) {
    APP_MINIMIZED(
        title = "App Minimized During Exam",
        detail = "You minimized or switched away from Speakly while the exam was in progress."
    ),
    APP_BACKGROUNDED(
        title = "App Sent to Background",
        detail = "Speakly moved to the background while your exam was active."
    ),
    SPLIT_SCREEN(
        title = "Split-Screen / Floating Window Detected",
        detail = "Multi-window or floating window mode is not allowed during an exam."
    )
}

/**
 * Coordinates anti-minimize / anti-app-switch enforcement for active student exams.
 *
 * When a student begins an exam, [arm] registers a one-shot auto-submit handler.
 * Any user-initiated leave (`onUserLeaveHint`), backgrounding (`ON_STOP` without a
 * configuration change), or multi-window/split-screen entry immediately disarms the
 * guard and triggers auto-submission with the student's completed answers so far.
 */
object ExamFocusGuard {
    private var armedExamId: String? = null
    private var onAutoSubmitCallback: ((ExamLeaveReason) -> Unit)? = null

    @Synchronized
    fun arm(examId: String, onAutoSubmit: (ExamLeaveReason) -> Unit) {
        armedExamId = examId
        onAutoSubmitCallback = onAutoSubmit
    }

    @Synchronized
    fun disarm(examId: String? = null) {
        if (examId == null || armedExamId == examId) {
            armedExamId = null
            onAutoSubmitCallback = null
        }
    }

    @Synchronized
    fun isArmedFor(examId: String): Boolean = armedExamId == examId && onAutoSubmitCallback != null

    fun onUserLeaveHint(isChangingConfigurations: Boolean = false) {
        if (isChangingConfigurations) return
        triggerIfArmed(ExamLeaveReason.APP_MINIMIZED)
    }

    fun onAppStopped(isChangingConfigurations: Boolean = false) {
        if (isChangingConfigurations) return
        triggerIfArmed(ExamLeaveReason.APP_BACKGROUNDED)
    }

    fun onMultiWindowChanged(isInMultiWindowMode: Boolean) {
        if (!isInMultiWindowMode) return
        triggerIfArmed(ExamLeaveReason.SPLIT_SCREEN)
    }

    private fun triggerIfArmed(reason: ExamLeaveReason) {
        val callback: ((ExamLeaveReason) -> Unit)?
        synchronized(this) {
            callback = onAutoSubmitCallback
            if (callback != null) {
                armedExamId = null
                onAutoSubmitCallback = null
            }
        }
        callback?.invoke(reason)
    }

    @Synchronized
    internal fun resetForTests() {
        armedExamId = null
        onAutoSubmitCallback = null
    }
}

/**
 * Arms [ExamFocusGuard] while a student exam is actively in progress (`enabled == true`):
 * - Keeps the screen awake (`FLAG_KEEP_SCREEN_ON`) so display sleep does not falsely trigger `ON_STOP`.
 * - Watches lifecycle `ON_STOP` (ignoring configuration changes like screen rotation).
 * - Immediately enforces full-screen (blocks split-screen / floating window mode).
 */
@Composable
internal fun ExamFocusProtectionEffect(
    examId: String,
    enabled: Boolean,
    onLeaveDetected: (ExamLeaveReason) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnLeave by rememberUpdatedState(onLeaveDetected)
    val activity = view.context.findActivity() ?: context.findActivity()
    val window = activity?.window

    DisposableEffect(examId, enabled, lifecycleOwner, window, activity) {
        if (!enabled) {
            ExamFocusGuard.disarm(examId)
            return@DisposableEffect onDispose { }
        }

        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        ExamFocusGuard.arm(examId) { reason ->
            latestOnLeave(reason)
        }

        // If already in split-screen / floating window, trigger immediately
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity?.isInMultiWindowMode == true) {
            ExamFocusGuard.onMultiWindowChanged(true)
        }

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                val rotating = activity?.isChangingConfigurations == true
                ExamFocusGuard.onAppStopped(isChangingConfigurations = rotating)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            ExamFocusGuard.disarm(examId)
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}
