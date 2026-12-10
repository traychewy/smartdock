package cu.axel.smartdock.utils

import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.lang.reflect.Method
import java.lang.reflect.Modifier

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
 * Caveat (observed in other projects): moving a task that is already in a
 * split can crash SystemUI, so callers check [isSplitActive] first.
 *
 * Diagnostics: every edge-drop split logs its steps and the shell's exact
 * replies to [lastAttempt], and [collectApiReport] surveys Samsung's
 * multi-window framework classes. Both show in Settings → Advanced →
 * Diagnostics, so a failure on a device can be read instead of guessed.
 *
 * Blocking calls (they run shell processes): never on the main thread.
 */
object SplitScreen {
    private const val TAG = "SplitScreen"
    private const val WMSHELL = "dumpsys activity service SystemUIService WMShell"
    private const val MAX_REPORT_CHARS = 14000

    private val attempt = StringBuilder()
    private var attemptStart = 0L

    /** Log of the last edge-drop split, step by step. */
    val lastAttempt: String
        get() = synchronized(attempt) {
            if (attempt.isEmpty()) "no edge-drop split attempted yet" else attempt.toString()
        }

    @Volatile
    var apiReport: String? = null
        private set

    fun beginAttempt(description: String) = synchronized(attempt) {
        attempt.setLength(0)
        attemptStart = System.currentTimeMillis()
        attempt.appendLine("${java.util.Date()}: $description")
    }

    fun log(line: String) = synchronized(attempt) {
        attempt.appendLine("+${System.currentTimeMillis() - attemptStart} ms  $line")
        Log.d(TAG, line)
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

    /** Move [taskId] into the split's side stage at [position] (0 or 1). */
    fun moveToSideStage(taskId: Int, position: Int): Boolean {
        val cmd = "$WMSHELL splitscreen moveToSideStage $taskId ${position.coerceIn(0, 1)}"
        val (exit, out, err) = DeviceUtils.runViaShizukuVerbose("$cmd 2>&1")
        log("moveToSideStage $taskId $position -> exit $exit: ${trim(out).ifBlank { "<no output>" }}${errPart(err)}")
        return exit == 0
    }

    // ---- Samsung multi-window API survey ----

    private val CLASS_PATTERN =
        Regex("(?i)(multiwindow|multisplit|splitscreen|splitview|cellstage|stagecoordinator|flexsplit|splitratio|freeform|multitask)")
    private val METHOD_PATTERN =
        Regex("(?i)(split|stage|cell|ratio|adjacent|divider|pair|multiwindow|freeform|launchbounds)")

    /** Classes worth listing methods of even if the jar scan finds nothing. */
    private val KNOWN_CLASSES = listOf(
        "com.samsung.android.multiwindow.MultiWindowManager",
        "com.samsung.android.multiwindow.SemMultiWindowManager",
        "com.samsung.android.multiwindow.IMultiTaskingBinder",
        "com.samsung.android.multiwindow.MultiWindowUtils",
        "com.samsung.android.multiwindow.MultiWindowCoreState",
        "android.app.ActivityOptions",
        "android.app.IActivityTaskManager",
        "android.app.ActivityTaskManager",
        "android.window.WindowContainerTransaction"
    )

    /** Builds the survey once (slow: scans the boot class path). Worker thread. */
    fun collectApiReport() {
        if (apiReport != null) return
        apiReport = try {
            buildReport()
        } catch (t: Throwable) {
            "survey failed: $t"
        }
    }

    private fun buildReport(): String {
        try {
            HiddenApiBypass.addHiddenApiExemptions("L")
        } catch (t: Throwable) {
            Log.w(TAG, "hidden API exemption failed: $t")
        }
        val sb = StringBuilder()
        val found = sortedSetOf<String>()
        val jars = (System.getenv("BOOTCLASSPATH") ?: "").split(':').filter { it.endsWith(".jar") }
        sb.appendLine("Boot jars scanned: ${jars.size}")
        for (jar in jars) {
            try {
                @Suppress("DEPRECATION")
                val dex = dalvik.system.DexFile(jar)
                val names = dex.entries()
                while (names.hasMoreElements()) {
                    val name = names.nextElement()
                    if ((name.startsWith("com.samsung") || name.startsWith("android.") ||
                                name.startsWith("com.android.")) && CLASS_PATTERN.containsMatchIn(name)
                    ) found.add(name)
                }
                @Suppress("DEPRECATION")
                dex.close()
            } catch (t: Throwable) {
                // Boot jars without dex (stripped to the boot image) can't be read.
            }
        }
        sb.appendLine("Matching classes (${found.size}):")
        found.take(150).forEach { sb.appendLine("  $it") }
        sb.appendLine()

        val toInspect = LinkedHashSet<String>(KNOWN_CLASSES)
        found.filter { n ->
            n.startsWith("com.samsung") && !n.contains('$') &&
                    (n.endsWith("Manager") || n.endsWith("Binder") || n.endsWith("Utils") ||
                            n.endsWith("Options") || n.endsWith("Controller"))
        }.forEach { toInspect.add(it) }
        for (name in toInspect) {
            if (sb.length > MAX_REPORT_CHARS) break
            val cls = try {
                Class.forName(name)
            } catch (_: Throwable) {
                sb.appendLine("[$name] not found")
                continue
            }
            val methods = declaredMethods(cls)
                .filter { METHOD_PATTERN.containsMatchIn(it.name) }
                .map { signature(it) }
                .distinct()
                .sorted()
            sb.appendLine("[$name] ${methods.size} matching methods")
            methods.take(80).forEach { sb.appendLine("  $it") }
        }
        return sb.toString().let {
            if (it.length > MAX_REPORT_CHARS) it.take(MAX_REPORT_CHARS) + "\n…(truncated)" else it
        }
    }

    private fun declaredMethods(cls: Class<*>): List<Method> = try {
        HiddenApiBypass.getDeclaredMethods(cls).filterIsInstance<Method>()
    } catch (_: Throwable) {
        try {
            cls.declaredMethods.toList()
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun signature(m: Method): String {
        val static = if (Modifier.isStatic(m.modifiers)) "static " else ""
        val params = m.parameterTypes.joinToString(", ") { it.simpleName }
        return "$static${m.returnType.simpleName} ${m.name}($params)"
    }

    private fun trim(s: String) = s.trim().replace('\n', ' ').take(600)

    private fun errPart(err: String) = if (err.isBlank()) "" else " | stderr: ${trim(err)}"
}
