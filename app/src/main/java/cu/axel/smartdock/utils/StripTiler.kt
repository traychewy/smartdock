package cu.axel.smartdock.utils

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Rect
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import cu.axel.smartdock.wrappers.ActivityManagerWrapper
import kotlin.math.abs

/**
 * Runtime side of the scrolling tiling strip ([ScrollStrip]): keeps the
 * pop-up windows dropped from the dock / app menu laid out as columns, the
 * way DroidOS tiles and Astur / niri scroll on desktop.
 *
 * What it does, through the Shizuku ActivityManager wrapper:
 *  - places every managed task at its column's bounds (resizeTask), turning
 *    a full-screen task into a pop-up first (am task set-windowing-mode);
 *  - polls the managed tasks: a closed task leaves the strip and the rest
 *    close the gap; a window the user resized (by its pop-up handles)
 *    becomes that column's new width — remembered per app — and its
 *    neighbours shift; a window the user dragged away snaps back; a window
 *    made full screen leaves the strip;
 *  - scrolls the viewport (scrollbar, revealing a focused column).
 *
 * Work runs on its own thread (binder calls and shell commands); the model
 * is guarded by `lock` so the main thread can read previews and the
 * scrollbar thumb while it works. [listener] hears about changes on the main
 * thread.
 */
class StripTiler(
    private val context: Context,
    private val sp: SharedPreferences,
    private val wrapperProvider: () -> ActivityManagerWrapper?,
    /** Usable area (absolute): where columns live, above the dock. */
    private val areaProvider: () -> Rect?,
    private val listener: () -> Unit
) {
    private val lock = Any()
    private val strip = ScrollStrip(Utils.dpToPx(context, GAP_DP))
    private val thread = HandlerThread("strip-tiler").apply { start() }
    private val worker = Handler(thread.looper)
    private val main = Handler(Looper.getMainLooper())

    /** Bounds last applied per task, and last seen (to wait for settling). */
    private val expected = HashMap<Int, Rect>()
    private val lastSeen = HashMap<Int, Rect>()

    private val applyRunnable = Runnable { applyNow() }
    private val pollRunnable = object : Runnable {
        override fun run() {
            poll()
            val empty = synchronized(lock) { strip.isEmpty }
            if (!empty) worker.postDelayed(this, POLL_MS)
        }
    }

    // ---- state queries (any thread) ----

    fun isEnabled(): Boolean =
        sp.getBoolean("tile_popups", true) && wrapperProvider()?.isAlive() == true

    fun contains(taskId: Int): Boolean = synchronized(lock) { strip.contains(taskId) }

    /** Column width for [packageName]: its remembered share, else half. */
    fun widthFor(packageName: String, viewWidth: Int): Int {
        val share = sp.getFloat(widthKey(packageName), DEFAULT_SHARE)
            .coerceIn(MIN_SHARE, 1f)
        return (viewWidth * share).toInt()
    }

    /** Screen rect a pop-up dropped at absolute x [x] would get (preview). */
    fun previewFor(packageName: String, x: Int): Rect? {
        val area = areaProvider() ?: return null
        val r = synchronized(lock) {
            strip.previewInsert(x - area.left, widthFor(packageName, area.width()), snap(area))
        }
        return Rect(r.left, r.top, r.right, r.bottom)
    }

    /** Scrollbar thumb (start, length) for a track [trackWidth] wide, or null. */
    fun thumb(trackWidth: Int): Pair<Int, Int>? {
        val area = areaProvider() ?: return null
        return synchronized(lock) { strip.thumb(trackWidth, area.width()) }
    }

    // ---- mutations (posted to the worker) ----

    /**
     * Add a task that already exists (e.g. a running app dropped from the
     * dock), inserted by the drop point's absolute x.
     */
    fun addTask(taskId: Int, packageName: String, x: Int, makePopup: Boolean) {
        worker.post {
            if (makePopup) DeviceUtils.runViaShizuku("am task set-windowing-mode $taskId $FREEFORM")
            insert(taskId, packageName, x)
        }
    }

    /**
     * Add the task an app launch is about to create: waits (briefly) for a
     * task of [packageName] whose id is not in [knownTaskIds].
     */
    fun addWhenLaunched(packageName: String, x: Int, knownTaskIds: Set<Int>) {
        val deadline = System.currentTimeMillis() + LAUNCH_WAIT_MS
        val waiter = object : Runnable {
            override fun run() {
                val task = wrapperProvider()?.getRunningTasks(MAX_TASKS)?.firstOrNull {
                    it.topActivity?.packageName == packageName && it.taskId !in knownTaskIds
                }
                when {
                    task != null -> insert(task.taskId, packageName, x)
                    System.currentTimeMillis() < deadline -> worker.postDelayed(this, 150)
                    else -> Log.w(TAG, "no new task for $packageName")
                }
            }
        }
        worker.post(waiter)
    }

    fun remove(taskId: Int) {
        worker.post {
            val removed = synchronized(lock) { strip.remove(taskId) != null }
            if (removed) {
                expected.remove(taskId)
                lastSeen.remove(taskId)
                applyNow()
            }
        }
    }

    /** Scroll just enough to show [taskId]'s column (it got focus). */
    fun reveal(taskId: Int) {
        worker.post {
            val area = areaProvider() ?: return@post
            val changed = synchronized(lock) {
                val i = strip.indexOf(taskId)
                if (i < 0) return@synchronized false
                val before = strip.scrollX
                strip.reveal(i, area.width())
                before != strip.scrollX
            }
            if (changed) applyNow()
        }
    }

    /** Scroll so the scrollbar thumb sits at [thumbStart] on a [trackWidth] track. */
    fun scrollToThumb(thumbStart: Int, trackWidth: Int) {
        val area = areaProvider() ?: return
        synchronized(lock) {
            strip.scrollTo(strip.scrollForThumb(thumbStart, trackWidth, area.width()), area.width())
        }
        // Coalesce: while dragging, only the latest position is applied.
        worker.removeCallbacks(applyRunnable)
        worker.post(applyRunnable)
    }

    /** Re-place everything (usable area changed: rotation, dock size). */
    fun relayout() {
        worker.removeCallbacks(applyRunnable)
        worker.post(applyRunnable)
    }

    fun release() {
        worker.removeCallbacksAndMessages(null)
        thread.quitSafely()
    }

    // ---- worker thread ----

    private fun insert(taskId: Int, packageName: String, x: Int) {
        val area = areaProvider() ?: return
        synchronized(lock) {
            strip.remove(taskId)
            val index = strip.insertIndexFor(x - area.left)
            strip.insert(index, ScrollStrip.Column(taskId, packageName, widthFor(packageName, area.width())))
            strip.reveal(index, area.width())
        }
        expected.remove(taskId)
        lastSeen.remove(taskId)
        applyNow()
        worker.removeCallbacks(pollRunnable)
        worker.postDelayed(pollRunnable, POLL_MS)
    }

    private fun applyNow() {
        val area = areaProvider() ?: return
        val wrapper = wrapperProvider()
        val placements = synchronized(lock) {
            strip.clampScroll(area.width())
            strip.layout(snap(area)).map { (c, r) -> c.taskId to Rect(r.left, r.top, r.right, r.bottom) }
        }
        if (wrapper != null && wrapper.isAlive()) {
            for ((taskId, rect) in placements) {
                if (expected[taskId] == rect) continue
                wrapper.resizeTask(taskId, rect)
                expected[taskId] = rect
                lastSeen[taskId] = Rect(rect)
            }
        }
        main.post(listener)
    }

    private fun poll() {
        val wrapper = wrapperProvider() ?: return
        if (!wrapper.isAlive()) return
        val area = areaProvider() ?: return
        val running = wrapper.getRunningTasks(MAX_TASKS).map { it.taskId }.toSet()
        val slop = Utils.dpToPx(context, SLOP_DP)
        var changed = false
        val columns = synchronized(lock) { strip.columns.map { it.taskId to it.packageName } }
        for ((taskId, packageName) in columns) {
            if (taskId !in running) {
                synchronized(lock) { strip.remove(taskId) }
                expected.remove(taskId)
                lastSeen.remove(taskId)
                changed = true
                continue
            }
            val bounds = wrapper.getTaskBounds(taskId) ?: continue
            val exp = expected[taskId] ?: continue
            val prev = lastSeen[taskId]
            lastSeen[taskId] = Rect(bounds)
            if (bounds == exp) continue
            // Still being dragged or resized: wait until it stops moving.
            if (prev != bounds) continue
            if (bounds.width() >= area.width() - slop && bounds.height() >= area.height() - slop) {
                // Made full screen (or maximised): no longer a tiled pop-up.
                synchronized(lock) { strip.remove(taskId) }
                expected.remove(taskId)
                lastSeen.remove(taskId)
                changed = true
            } else if (abs(bounds.width() - exp.width()) > slop) {
                // Stretched by its handles: that is the column's width now.
                val width = bounds.width().coerceIn((area.width() * MIN_SHARE).toInt(), area.width())
                synchronized(lock) { strip.setWidth(taskId, width) }
                sp.edit().putFloat(widthKey(packageName), width.toFloat() / area.width()).apply()
                expected.remove(taskId)
                changed = true
            } else {
                // Moved away from its column: put it back.
                expected.remove(taskId)
                changed = true
            }
        }
        if (changed) applyNow()
    }

    private fun snap(r: Rect) = SnapZones.SnapRect(r.left, r.top, r.right, r.bottom)

    private fun widthKey(packageName: String) = "strip_width_$packageName"

    companion object {
        private const val TAG = "StripTiler"
        private const val FREEFORM = 5
        private const val GAP_DP = 8
        private const val SLOP_DP = 12
        private const val POLL_MS = 700L
        private const val LAUNCH_WAIT_MS = 4000L
        private const val MAX_TASKS = 64
        private const val DEFAULT_SHARE = 0.5f
        private const val MIN_SHARE = 0.25f
    }
}
