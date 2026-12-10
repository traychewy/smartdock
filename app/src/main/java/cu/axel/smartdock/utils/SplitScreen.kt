package cu.axel.smartdock.utils

import android.app.ActivityManager
import android.app.TaskInfo
import android.content.Context
import android.content.res.Configuration
import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.io.File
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
 * Caveat (observed in other projects, and on a Fold 6): moving a task that
 * is already in a split crashes SystemUI. One UI's own splits (including its
 * three-app 90:10 layout) are not reported by the WMShell dump, so callers
 * read each task's windowing mode ([windowingMode]): only a plain
 * full-screen task is ever moved, and when any task is already split the
 * drop uses FLAG_ACTIVITY_LAUNCH_ADJACENT instead of shell commands.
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

    @Volatile
    var apiReport: String? = null
        private set

    @Volatile
    private var collecting = false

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
        "com.samsung.android.multiwindow.MultiWindowEdgeDetector",
        "com.samsung.android.multiwindow.MultiSplitActivityOptions",
        "com.samsung.android.app.SemMultiWindowManager",
        "android.app.ActivityOptions",
        "android.app.IActivityTaskManager",
        "android.app.ActivityTaskManager",
        "android.window.WindowContainerTransaction"
    )

    /**
     * Start the survey on its own background thread; only runs when the
     * diagnostics are opened. A saved report from an earlier run shows at
     * once. The quick part (known classes, Samsung services) is published
     * within a second or two; the boot jar scan is slow and is appended
     * when it finishes, then saved so it never has to run again.
     */
    fun collectApiReportAsync(context: Context) {
        val file = File(context.filesDir, "multiwindow_survey.txt")
        if (apiReport == null) try {
            if (file.exists()) apiReport = file.readText()
        } catch (_: Throwable) {
        }
        if (apiReport?.contains(SURVEY_DONE) == true || collecting) return
        collecting = true
        Thread({
            try {
                val quick = try {
                    quickReport()
                } catch (t: Throwable) {
                    "quick survey failed: $t\n"
                }
                apiReport = quick + "\n(boot jar scan still running: reopen later for the rest)"
                val full = try {
                    buildReport()
                } catch (t: Throwable) {
                    "jar scan failed: $t"
                }
                apiReport = quick + "\n" + full + "\n" + SURVEY_DONE
                try {
                    file.writeText(apiReport!!)
                } catch (_: Throwable) {
                }
            } finally {
                collecting = false
            }
        }, "multiwindow-survey").apply {
            isDaemon = true
            start()
        }
    }

    private const val SURVEY_DONE = "(survey complete)"

    val isCollecting: Boolean get() = collecting

    /** Known classes plus the system services and shell commands Samsung adds. */
    private fun quickReport(): String {
        exemptOnce()
        val sb = StringBuilder()
        val (_, services, sErr) = DeviceUtils.runViaShizukuVerbose(
            "service list 2>&1 | grep -iE 'multi|split|window|task|stage|dex|desk' | head -40"
        )
        sb.appendLine("Services:")
        sb.appendLine(services.trim().ifBlank { "  <none> ${sErr.trim()}" })
        val (_, cmds, _) = DeviceUtils.runViaShizukuVerbose(
            "cmd -l 2>&1 | grep -iE 'multi|split|window|task|stage|dex|desk' | head -40"
        )
        sb.appendLine("cmd services: " + cmds.trim().replace('\n', ' ').ifBlank { "<none>" })
        for (svc in listOf("multiwindow", "multitasking", "multiwindowmanager")) {
            val (exit, out, err) = DeviceUtils.runViaShizukuVerbose("cmd $svc help 2>&1 | head -40")
            if (out.isNotBlank() && !out.contains("Can't find service")) {
                sb.appendLine("cmd $svc help (exit $exit):")
                sb.appendLine(out.trim().take(1500))
            } else if (err.isNotBlank()) sb.appendLine("cmd $svc: ${err.trim().take(120)}")
        }
        sb.appendLine()
        inspect(KNOWN_CLASSES, sb)
        return sb.toString()
    }

    private fun inspect(names: Collection<String>, sb: StringBuilder) {
        for (name in names) {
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
    }

    private fun buildReport(): String {
        exemptOnce()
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

        val toInspect = LinkedHashSet<String>()
        found.filter { n -> n !in KNOWN_CLASSES &&
            n.startsWith("com.samsung") && !n.contains('$') &&
                    (n.endsWith("Manager") || n.endsWith("Binder") || n.endsWith("Utils") ||
                            n.endsWith("Options") || n.endsWith("Controller"))
        }.forEach { toInspect.add(it) }
        inspect(toInspect, sb)
        return sb.toString().let {
            if (it.length > MAX_REPORT_CHARS) it.take(MAX_REPORT_CHARS) + "\n…(truncated)" else it
        }
    }

    /** Plain reflection: the exemption above makes hidden methods visible. */
    private fun declaredMethods(cls: Class<*>): List<Method> = try {
        cls.declaredMethods.toList()
    } catch (_: Throwable) {
        emptyList()
    }

    private fun signature(m: Method): String {
        val static = if (Modifier.isStatic(m.modifiers)) "static " else ""
        val params = m.parameterTypes.joinToString(", ") { it.simpleName }
        return "$static${m.returnType.simpleName} ${m.name}($params)"
    }

    private fun trim(s: String) = s.trim().replace('\n', ' ').take(600)

    private fun errPart(err: String) = if (err.isBlank()) "" else " | stderr: ${trim(err)}"
}
