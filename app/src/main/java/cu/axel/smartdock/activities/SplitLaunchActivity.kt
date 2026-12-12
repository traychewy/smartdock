package cu.axel.smartdock.activities

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import cu.axel.smartdock.utils.SplitScreen

/**
 * Invisible full-screen trampoline that opens two apps in One UI's native
 * split screen.
 *
 * Since Android 12L, FLAG_ACTIVITY_LAUNCH_ADJACENT only enters split screen
 * when it comes from an activity running full screen: from Smart Dock's
 * service it is ignored and the app just opens normally. So this activity
 * comes up full screen (showing the wallpaper), launches [EXTRA_ADJACENT]
 * next to itself, which splits the screen with this activity in one half,
 * then launches [EXTRA_STAGE] from inside that half, where it takes this
 * activity's place, and removes itself. Result: the two apps side by side.
 */
class SplitLaunchActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var started = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        // Recreated anyway (the split resized it): the adjacent app is
        // already open, so only put the other app in this half and leave.
        started = savedInstanceState?.getBoolean(STATE_STARTED) == true
        if (started) {
            val stage = intent.getStringExtra(EXTRA_STAGE)
            handler.postDelayed({
                if (stage != null) launch(stage, 0)
                handler.postDelayed({ if (!isFinishing) finishAndRemoveTask() }, FINISH_DELAY_MS)
            }, STAGE_DELAY_MS)
            return
        }
        if (intent.getStringExtra(EXTRA_ADJACENT) == null ||
            intent.getStringExtra(EXTRA_STAGE) == null
        ) {
            SplitScreen.log("trampoline: missing apps, closing")
            finishAndRemoveTask()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Start once we are really the focused full-screen activity: that
        // is what makes the system treat the adjacent launch as a split.
        if (!hasFocus || started) return
        started = true
        val adjacent = intent.getStringExtra(EXTRA_ADJACENT) ?: return
        val stage = intent.getStringExtra(EXTRA_STAGE) ?: return
        SplitScreen.log("trampoline focused: next to me $adjacent, in my place $stage")
        handler.postDelayed({
            if (!launch(adjacent, Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)) {
                finishAndRemoveTask()
                return@postDelayed
            }
            handler.postDelayed({
                launch(stage, 0)
                handler.postDelayed({ finishAndRemoveTask() }, FINISH_DELAY_MS)
            }, STAGE_DELAY_MS)
        }, ADJACENT_DELAY_MS)
        // Never linger if something goes wrong.
        handler.postDelayed({ if (!isFinishing) finishAndRemoveTask() }, GIVE_UP_MS)
    }

    private fun launch(pkg: String, extraFlags: Int): Boolean {
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch == null) {
            SplitScreen.log("trampoline: no launch intent for $pkg")
            return false
        }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or extraFlags)
        return try {
            startActivity(launch)
            SplitScreen.log("trampoline: started $pkg" + if (extraFlags != 0) " adjacent" else "")
            true
        } catch (t: Throwable) {
            SplitScreen.log("trampoline: starting $pkg failed: $t")
            false
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_STARTED, started)
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_ADJACENT = "adjacent"
        private const val EXTRA_STAGE = "stage"
        private const val STATE_STARTED = "started"
        private const val ADJACENT_DELAY_MS = 60L
        private const val STAGE_DELAY_MS = 650L
        private const val FINISH_DELAY_MS = 450L
        private const val GIVE_UP_MS = 4000L

        /** [adjacent] opens in the side half, [stage] in the other. */
        fun start(context: Context, adjacent: String, stage: String) {
            context.startActivity(
                Intent(context, SplitLaunchActivity::class.java)
                    .putExtra(EXTRA_ADJACENT, adjacent)
                    .putExtra(EXTRA_STAGE, stage)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION or
                                Intent.FLAG_ACTIVITY_CLEAR_TASK
                    )
            )
        }
    }
}
