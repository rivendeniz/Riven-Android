package com.riven.amethyst.lifecycle

import android.app.Activity
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object ContextExecutor {
    private var currentActivity: Activity? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    fun setActivity(activity: Activity?) {
        currentActivity = activity
    }

    fun clearActivity() {
        currentActivity = null
    }

    fun getActivity(): Activity? = currentActivity

    fun runOnUiThread(action: Runnable) {
        if (currentActivity != null) {
            currentActivity?.runOnUiThread(action)
        } else {
            mainHandler.post(action)
        }
    }

    fun <T> runOnUiThreadAsync(action: suspend () -> T): kotlinx.coroutines.Deferred<T> {
        return CoroutineScope(Dispatchers.Main).launch { action() }
    }

    fun executeOnUiThread(runnable: Runnable) {
        runOnUiThread(runnable)
    }
}

class ContextExecutorTask(
    private val task: suspend () -> Unit
) {
    fun execute() {
        ContextExecutor.runOnUiThreadAsync(task)
    }
}

interface ContextAwareDoneListener {
    fun onDone()
    fun onError(error: Throwable)
}

abstract class LifecycleAwareAlertDialog : androidx.appcompat.app.AlertDialog {
    abstract class DialogCreator {
        abstract fun create(dialog: androidx.appcompat.app.AlertDialog, builder: androidx.appcompat.app.AlertDialog.Builder)
    }

    companion object {
        fun haltOnDialog(lifecycle: androidx.lifecycle.Lifecycle, activity: Activity, creator: DialogCreator): Boolean {
            // Check if lifecycle is in a state where dialog can be shown
            return lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)
        }
    }
}