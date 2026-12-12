package cu.axel.smartdock.activities

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import cu.axel.smartdock.utils.SplitScreen

/**
 * Invisible trampoline that opens two apps in One UI's native split screen.
 *
 * It follows the app-pair launch of Be nice by Thomas Künneth
 * (codeberg.org/tkuenneth/be_nice, Apache-2.0; BeNiceActivity), which
 * works on phones, tablets and foldables: from a foreground activity,
 * start the first app normally, then [PAIR_DELAY_MS] later start the
 * second with FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_LAUNCH_ADJACENT |
 * FLAG_ACTIVITY_TASK_ON_HOME, and finish. Since Android 12L an adjacent
 * launch only splits the screen when it comes from a foreground activity,
 * which is why Smart Dock's service can't do this itself.
 *
 * The second app goes to the side stage: right (or bottom) by default.
 */
class SplitLaunchActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var started = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
        started = savedInstanceState?.getBoolean(STATE_STARTED) == true
    }

    override fun onResume() {
        super.onResume()
        // Run the pair launch once; coming back here later just closes.
        if (started) {
            if (!isFinishing) finish()
            return
        }
        started = true
        val first = intent.getStringExtra(EXTRA_FIRST)
        val second = intent.getStringExtra(EXTRA_SECOND)
        if (first == null || second == null) {
            SplitScreen.log("pair launch: missing apps, closing")
            finish()
            return
        }
        SplitScreen.log("pair launch (Be nice method): $first, then $second next to it")
        if (!launch(first, adjacent = false)) {
            finish()
            return
        }
        handler.postDelayed({
            launch(second, adjacent = true)
            finish()
        }, PAIR_DELAY_MS)
    }

    private fun launch(pkg: String, adjacent: Boolean): Boolean {
        // The launcher intent (MAIN/LAUNCHER) brings a running app's task
        // forward instead of stacking a second copy of its main screen.
        val launch = packageManager.getLaunchIntentForPackage(pkg)
        if (launch == null) {
            SplitScreen.log("pair launch: no launch intent for $pkg")
            return false
        }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (adjacent) launch.addFlags(
            Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_TASK_ON_HOME
        )
        return try {
            startActivity(launch)
            SplitScreen.log("pair launch: started $pkg" + if (adjacent) " adjacent" else "")
            true
        } catch (t: Throwable) {
            SplitScreen.log("pair launch: starting $pkg failed: $t")
            false
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_STARTED, started)
    }

    companion object {
        private const val EXTRA_FIRST = "first"
        private const val EXTRA_SECOND = "second"
        private const val STATE_STARTED = "started"

        /** Be nice's default delay between the two launches. */
        private const val PAIR_DELAY_MS = 500L

        /** [first] opens normally, then [second] next to it (right or bottom). */
        fun start(context: Context, first: String, second: String) {
            context.startActivity(
                Intent(context, SplitLaunchActivity::class.java)
                    .putExtra(EXTRA_FIRST, first)
                    .putExtra(EXTRA_SECOND, second)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or
                                Intent.FLAG_ACTIVITY_NO_ANIMATION
                    )
            )
        }
    }
}
