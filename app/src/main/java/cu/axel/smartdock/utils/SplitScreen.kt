package cu.axel.smartdock.utils

import android.util.Log

/**
 * One UI's real split screen, driven through SystemUI's window-manager
 * shell (WMShell) commands over Shizuku:
 *
 *   dumpsys activity service SystemUIService WMShell splitscreen
 *       moveToSideStage <taskId> <position>
 *
 * moveToSideStage puts a task in the split's side stage at <position>
 * (0 = left / top, 1 = right / bottom) and pairs it with the task in front
 * as the main stage. This is the same entry point the shell exposes for
 * adb, and the only way a third-party app can start a system split: Android
 * has no public API for it, and Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT only
 * works once a split is already showing.
 *
 * Caveat (observed in other projects): moving a task that is already in a
 * split can crash SystemUI, so callers check [isSplitActive] first and, when
 * a split is up, move only the newly launched task.
 *
 * Blocking calls (they run shell processes): never on the main thread.
 */
object SplitScreen {
    private const val TAG = "SplitScreen"
    private const val WMSHELL = "dumpsys activity service SystemUIService WMShell"

    /** True when a split is currently active on the default display. */
    fun isSplitActive(): Boolean {
        // grep exits non-zero without a match, which runViaShizuku reports
        // as null: no match = not active (or unknown).
        val out = DeviceUtils.runViaShizuku(
            "$WMSHELL | grep -m1 -iE 'issplitactive[=: ]+true|issplitscreenactive[=: ]+true'"
        )
        return !out.isNullOrBlank()
    }

    /** Move [taskId] into the split's side stage at [position] (0 or 1). */
    fun moveToSideStage(taskId: Int, position: Int): Boolean {
        val out = DeviceUtils.runViaShizuku(
            "$WMSHELL splitscreen moveToSideStage $taskId ${position.coerceIn(0, 1)}"
        )
        Log.d(TAG, "moveToSideStage $taskId $position -> ${out?.take(200)}")
        return out != null
    }
}
