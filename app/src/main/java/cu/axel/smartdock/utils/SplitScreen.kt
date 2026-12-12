package cu.axel.smartdock.utils

import android.app.ActivityManager
import android.app.TaskInfo
import android.content.Context
import android.content.res.Configuration
import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.io.File

/**
 * One UI's real split screen, driven through SystemUI's window-manager
 * shell (WMShell) commands over Shizuku:
 *
 *   dumpsys activity service SystemUIService WMShell splitscreen
 *       moveToSideStage <taskId> <position>
 *
 * moveToSideStage puts a task in the split's side stage at <position>
 * (0 = left / top, 1 = right / bottom) and pairs it with the task in front
 * as the main stage. On One UI 9 (Fold 6) the shell lists only the four
 * AOSP split commands (moveToSideStage, setSideStagePosition,
 * switchSplitPosition, exitSplitScreen): nothing for Samsung's ratios or
 * three-app split.
 *
 * Caveat (observed in other projects, and on a Fold 6): moving a task that
 * is already in a split crashes SystemUI. One UI's own splits (including its
 * three-app 90:10 layout) are not reported by the WMShell dump, so callers
 * read each task's windowing mode ([windowingMode]): only a plain
 * full-screen task is ever moved, and when any task is already split the
 * drop uses FLAG_ACTIVITY_LAUNCH_ADJACENT instead of shell commands.
 *
 * Diagnostics: every edge-drop split logs its steps and the shell's exact
 * replies to [lastAttempt], shown in Settings → Advanced → Diagnostics,
 * so a failure on a device can be read instead of guessed.
 *
 * Blocking calls (they run shell processes): never on the main thread.
 */
object SplitScreen {
    private const val TAG = "SplitScreen"
    private const val WMSHELL = "dumpsys activity service SystemUIService WMShell"

    const val MODE_FULLSCREEN = 1
    const val MODE_FREEFORM = 5
    const val MODE_MULTI_WINDOW = 6
    const val ACTIVITY_TYPE_STANDARD = 1

    private val attempt = StringBuilder()
    private var attemptStart = 0L

    /** Copy of the log on disk, so it survives a crash or a restart. */
    @Volatile
    private var logFile: File? = null

    fun init(context: Context) {
        logFile = File(context.filesDir, "split_last_attempt.txt")
    }

    /** Log of the last edge-drop split, step by step. */
    val lastAttempt: String
        get() = synchronized(attempt) {
            if (attempt.isNotEmpty()) return@synchronized attempt.toString()
            val saved = try {
                logFile?.takeIf { it.exists() }?.readText()
            } catch (_: Throwable) {
                null
            }
            if (saved.isNullOrBlank()) "no edge-drop split attempted yet"
            else "(from before the last restart)\n$saved"
        }

    fun beginAttempt(description: String) = synchronized(attempt) {
        attempt.setLength(0)
        attemptStart = System.currentTimeMillis()
        attempt.appendLine("${java.util.Date()}: $description")
        persist()
    }

    fun log(line: String) = synchronized(attempt) {
        attempt.appendLine("+${System.currentTimeMillis() - attemptStart} ms  $line")
        Log.d(TAG, line)
        persist()
    }

    private fun persist() {
        try {
            logFile?.writeText(attempt.toString())
        } catch (_: Throwable) {
        }
    }

    /**
     * The task's windowing mode (1 full screen, 5 pop-up / freeform, 6 a
     * split stage), read from its hidden configuration; null if unreadable.
     */
    fun windowingMode(task: ActivityManager.RunningTaskInfo): Int? = try {
        exemptOnce()
        val conf = TaskInfo::class.java.getField("configuration").get(task) as Configuration
        val wc = Configuration::class.java.getField("windowConfiguration").get(conf)!!
        wc.javaClass.getMethod("getWindowingMode").invoke(wc) as Int
    } catch (t: Throwable) {
        null
    }

    /** 1 a normal app, 2 a home screen, 3 recents; null if unreadable. */
    fun activityType(task: ActivityManager.RunningTaskInfo): Int? = try {
        exemptOnce()
        val conf = TaskInfo::class.java.getField("configuration").get(task) as Configuration
        val wc = Configuration::class.java.getField("windowConfiguration").get(conf)!!
        wc.javaClass.getMethod("getActivityType").invoke(wc) as Int
    } catch (t: Throwable) {
        null
    }

    /** Whether the task is on screen; null if the field can't be read. */
    fun isVisible(task: ActivityManager.RunningTaskInfo): Boolean? = try {
        exemptOnce()
        TaskInfo::class.java.getField("isVisible").getBoolean(task)
    } catch (t: Throwable) {
        null
    }

    fun modeName(mode: Int?): String = when (mode) {
        null -> "?"
        MODE_FULLSCREEN -> "fullscreen"
        MODE_FREEFORM -> "popup"
        MODE_MULTI_WINDOW -> "split"
        else -> "mode$mode"
    }

    @Volatile
    private var exempted = false

    private fun exemptOnce() {
        if (exempted) return
        try {
            HiddenApiBypass.addHiddenApiExemptions("L")
        } catch (t: Throwable) {
            Log.w(TAG, "hidden API exemption failed: $t")
        }
        exempted = true
    }

    /**
     * True when a split is currently active. Also logs the shell's split
     * state lines, so the diagnostics show what One UI reports.
     */
    fun isSplitActive(): Boolean {
        val (exit, out, err) = DeviceUtils.runViaShizukuVerbose(
            "$WMSHELL dump 2>&1 | grep -iE 'splitactive|splitscreenactive|isSplitVisible|mSideStage|mMainStage|stagePosition' | head -12"
        )
        log("split state (exit $exit): ${trim(out).ifBlank { "<no matching lines>" }}${errPart(err)}")
        return Regex("(?i)(issplitactive|issplitscreenactive|issplitvisible)[=: ]+true")
            .containsMatchIn(out)
    }

    /** Swap the two halves of the current split. */
    fun switchSplitPosition(): Boolean {
        val (exit, out, err) = DeviceUtils.runViaShizukuVerbose("$WMSHELL splitscreen switchSplitPosition 2>&1")
        log("switchSplitPosition -> exit $exit: ${trim(out).ifBlank { "<no output>" }}${errPart(err)}")
        return exit == 0
    }

    /** Move [taskId] into the split's side stage at [position] (0 or 1). */
    fun moveToSideStage(taskId: Int, position: Int): Boolean {
        val cmd = "$WMSHELL splitscreen moveToSideStage $taskId ${position.coerceIn(0, 1)}"
        val (exit, out, err) = DeviceUtils.runViaShizukuVerbose("$cmd 2>&1")
        log("moveToSideStage $taskId $position -> exit $exit: ${trim(out).ifBlank { "<no output>" }}${errPart(err)}")
        return exit == 0
    }

    private fun trim(s: String) = s.trim().replace('\n', ' ').take(600)

    private fun errPart(err: String) = if (err.isBlank()) "" else " | stderr: ${trim(err)}"
}
