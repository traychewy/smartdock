package cu.axel.smartdock.services

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.AlertDialog
import android.app.KeyguardManager
import android.app.Notification
import android.app.PendingIntent.CanceledException
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.SharedPreferences
import android.content.SharedPreferences.OnSharedPreferenceChangeListener
import android.content.pm.ActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.res.Configuration
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.usb.UsbManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import android.os.IBinder
import android.os.Looper
import android.os.Process
import android.provider.Settings
import android.service.notification.StatusBarNotification
import android.util.Log
import android.view.ContextThemeWrapper
import android.view.Display
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.View.OnTouchListener
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.Animation
import android.view.animation.AnimationUtils
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.view.WindowInsets
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.RelativeLayout
import android.widget.SeekBar
import android.widget.SeekBar.OnSeekBarChangeListener
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.core.view.setPadding
import androidx.core.widget.addTextChangedListener
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import cu.axel.smartdock.activities.SplitLaunchActivity
import cu.axel.smartdock.INotificationCallback
import cu.axel.smartdock.INotificationServiceBridge
import cu.axel.smartdock.R
import cu.axel.smartdock.activities.LAUNCHER_ACTION
import cu.axel.smartdock.activities.LAUNCHER_RESUMED
import cu.axel.smartdock.activities.MainActivity
import cu.axel.smartdock.adapters.AppActionsAdapter
import cu.axel.smartdock.adapters.AppAdapter
import cu.axel.smartdock.adapters.AppAdapter.OnAppClickListener
import cu.axel.smartdock.adapters.AppShortcutAdapter
import cu.axel.smartdock.adapters.AppTaskAdapter
import cu.axel.smartdock.adapters.DisplaysAdapter
import cu.axel.smartdock.adapters.DockAppAdapter
import cu.axel.smartdock.adapters.DockAppAdapter.OnDockAppClickListener
import cu.axel.smartdock.adapters.WifiNetworkAdapter
import cu.axel.smartdock.adapters.NotificationAdapter
import cu.axel.smartdock.adapters.NotificationAdapter.OnNotificationClickListener
import cu.axel.smartdock.components.NotificationLayout
import cu.axel.smartdock.db.DBHelper
import cu.axel.smartdock.dialogs.DockDialog
import cu.axel.smartdock.dialogs.DockLayoutDialog
import cu.axel.smartdock.dialogs.NotificationPermissionDialog
import cu.axel.smartdock.models.Action
import cu.axel.smartdock.models.App
import cu.axel.smartdock.models.AppTask
import cu.axel.smartdock.models.DockApp
import cu.axel.smartdock.models.MenuCommand
import cu.axel.smartdock.models.WINDOWING_MODE_FREEFORM
import cu.axel.smartdock.preferences.NAV_LONG_ACTIONS
import cu.axel.smartdock.receivers.BatteryStatsReceiver
import cu.axel.smartdock.receivers.SoundEventsReceiver
import cu.axel.smartdock.utils.DockLooks
import cu.axel.smartdock.utils.AppUtils
import cu.axel.smartdock.utils.ColorUtils
import cu.axel.smartdock.utils.ColorUtils.getMainColors
import cu.axel.smartdock.utils.SnapZones
import cu.axel.smartdock.utils.DragLaunch
import cu.axel.smartdock.utils.DockResize
import cu.axel.smartdock.utils.SurfaceStyle
import cu.axel.smartdock.utils.SplitScreen
import java.util.concurrent.Executors
import android.graphics.Color
import android.view.ViewConfiguration
import android.view.VelocityTracker
import kotlin.math.hypot
import cu.axel.smartdock.utils.CrashLog
import cu.axel.smartdock.utils.DockServiceState
import cu.axel.smartdock.utils.UpdateChecker
import cu.axel.smartdock.utils.DeepShortcutManager
import cu.axel.smartdock.utils.DeviceUtils
import cu.axel.smartdock.utils.WindowPresets
import cu.axel.smartdock.utils.IconPackUtils
import cu.axel.smartdock.utils.KeyboardModifiers
import cu.axel.smartdock.utils.ShortcutBindings
import cu.axel.smartdock.utils.ShortcutBindingsStore
import cu.axel.smartdock.utils.MetaMenuTracker
import cu.axel.smartdock.utils.OnSwipeListener
import cu.axel.smartdock.utils.Timers
import cu.axel.smartdock.utils.Utils
import cu.axel.smartdock.widgets.HoverInterceptorLayout
import cu.axel.smartdock.wrappers.ActivityManagerWrapper
import cu.axel.smartdock.wrappers.BluetoothManagerWrapper
import cu.axel.smartdock.wrappers.WifiManagerWrapper
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.Shizuku
import java.io.File
import java.io.UnsupportedEncodingException
import java.net.URLEncoder

const val DOCK_SERVICE_CONNECTED = "service_connected"
const val ACTION_BIND_NOTIFICATION_SERVICE = "bind_notification_service"
const val ACTION_LAUNCH_APP = "launch_app"
const val ACTION_OPEN_MENU = "open_menu"
const val DESKTOP_APP_PINNED = "desktop_app_pinned"
const val DOCK_SERVICE_ACTION = "dock_service_action"

class DockService : AccessibilityService(), OnSharedPreferenceChangeListener, OnTouchListener,
    OnAppClickListener, OnDockAppClickListener, OnNotificationClickListener {

    companion object {
        /** Highest gap the dock can sit above the bottom edge, in dp. */
        const val MAX_DOCK_OFFSET_DP = 120

        /** Width of the "very edge" band that asks for split screen. */
        const val SPLIT_EDGE_DP = 28

        /** Gap between the separate apps button and the dock. */
        const val ORB_GAP_DP = 10

        /** Pill: limits (dp) and the touch margin around the line. */
        const val PILL_MIN_WIDTH_DP = 40
        const val PILL_MAX_WIDTH_DP = 400
        const val PILL_MIN_THICKNESS_DP = 2
        const val PILL_MAX_THICKNESS_DP = 12
        const val PILL_MAX_OFFSET_DP = 48
        const val PILL_TOUCH_PAD_DP = 14
        // How far the pill's grab area reaches above the system gesture strip.
        const val PILL_GRAB_ABOVE_STRIP_DP = 28

        /** Show animation: a plain slide up from below, no bounce. */
        const val SHOW_ANIM_MS = 260L
        const val HIDE_ANIM_MS = 200L
        const val SLIDE_DECELERATION = 1.6f

        /** Room above the dock while animating (0: no overshoot to make room for). */
        const val BOUNCE_HEADROOM_DP = 0

        /** Snap watcher sleeps after this long without window movement. */
        const val SNAP_IDLE_MS = 3000L
        const val WRAPPER_RETRY_MS = 2000L
        const val PILL_MAX_SENSITIVITY = 10
        const val SPLIT_CHECK_EVERY_MS = 3000L
        // WindowManager.LayoutParams.PRIVATE_FLAG_NO_MOVE_ANIMATION (hidden).
        private const val PRIVATE_FLAG_NO_MOVE_ANIMATION = 0x40
        // Share of the dock's height the pill must be dragged to keep it.
        const val PILL_DRAG_COMMIT = 0.35f
        const val WRAPPER_DEAD_RETRY_MS = 30000L

        /** Split screen: wait for the dropped app's task, then let it settle. */
        const val SPLIT_WAIT_MS = 4000L
        const val SPLIT_SETTLE_MS = 350L
        // Partner brought to front before the split action.
        const val SPLIT_FRONT_SETTLE_MS = 250L
        // Without Shizuku there is no task list to watch: a fixed wait (Splitz uses 1 s).
        const val SPLIT_BLIND_WAIT_MS = 900L
        // After the split action, before reading which side the app is on.
        const val SPLIT_SIDE_CHECK_MS = 900L

        /** How long two windows' copies of one outside touch may be apart. */
        const val OUTSIDE_TOUCH_WINDOW_MS = 120L
        /**
         * Cap used when the running-apps limit is set to 0 (= no limit):
         * ActivityManager.getRunningTasks(0) is clamped to one task by the
         * platform, which capped the task strip to a single app (#250). A
         * fixed ceiling of 100 keeps the strip sane on devices that report
         * stale task lists.
         */
        private const val MAX_RUNNING_TASKS = 100

        /**
         * Whether the service is currently connected: set as soon as
         * [onServiceConnected] runs and cleared in [onDestroy]. Distinguishes
         * "the system still has to bind the service" from "the system lost
         * the binding" — the state an OS crash-reboot can leave behind even
         * though the service stays enabled in settings (#268).
         */
        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private var bluetoothButton: ImageView? = null
    private var wifiButton: ImageView? = null
    private var notificationsLv: RecyclerView? = null
    // Shizuku wrappers heal themselves: reading one rebuilds it (at most
    // every WRAPPER_RETRY_MS) when it is missing or dead but Shizuku is up.
    // onCreate often runs before Shizuku hands over its binder, and the
    // binder-received callback could be missed, which left every wrapper
    // null for the whole session (no split, resize, force stop or Wi-Fi).
    private var wifiWrapperField: WifiManagerWrapper? = null
    private var bluetoothWrapperField: BluetoothManagerWrapper? = null
    private var activityWrapperField: ActivityManagerWrapper? = null
    private var lastWrapperAttempt = 0L
    private var wifiManagerWrapper: WifiManagerWrapper?
        get() { ensureWrappers(); return wifiWrapperField }
        set(value) { wifiWrapperField = value }
    private var bluetoothManagerWrapper: BluetoothManagerWrapper?
        get() { ensureWrappers(); return bluetoothWrapperField }
        set(value) { bluetoothWrapperField = value }
    private var activityManagerWrapper: ActivityManagerWrapper?
        get() { ensureWrappers(); return activityWrapperField }
        set(value) { activityWrapperField = value }
    private var orientationValue: String = ""
    private var orientation = -1
    private lateinit var sharedPreferences: SharedPreferences
    private lateinit var activityManager: ActivityManager
    private lateinit var appsBtn: ImageView
    private lateinit var backBtn: ImageView
    private lateinit var homeBtn: ImageView
    private lateinit var recentBtn: ImageView
    private lateinit var assistBtn: ImageView
    private lateinit var powerBtn: ImageView
    private lateinit var bluetoothBtn: ImageView
    private lateinit var wifiBtn: ImageView
    private lateinit var batteryBtn: TextView
    private lateinit var volumeBtn: ImageView
    private lateinit var pinBtn: ImageView
    private lateinit var notificationBtn: TextView
    private lateinit var searchTv: TextView
    private var topRightCorner: Button? = null
    private var bottomRightCorner: Button? = null
    private var dockHandle: Button? = null
    private var appMenu: LinearLayout? = null
    private lateinit var searchLayout: LinearLayout
    private var powerMenu: LinearLayout? = null
    private var quickSettingsPanel: LinearLayout? = null
    private lateinit var searchEntry: LinearLayout
    private lateinit var dockLayout: RelativeLayout
    private lateinit var windowManager: WindowManager
    private lateinit var appsSeparator: View
    private var appMenuVisible = false
    private var powerMenuVisible = false
    private var isPinned = false
    private var quickSettingsPanelVisible = false
    private var screenshotRestorePending = false

    // Whether Meta is currently held, and whether any other key went down
    // during the current Meta press — releasing Meta after a Meta+X shortcut
    // must not open the app menu (#267). Logic lives in MetaMenuTracker so it
    // can be unit-tested without android.jar.
    private val metaTracker = MetaMenuTracker()

    // F8: parsed view of the user's custom shortcut bindings, kept in sync
    // with the raw stored JSON (re-parsed only when it actually changes —
    // SharedPreferences is already in-memory, so this stays cheap per event).
    private var shortcutBindingsRaw: String? = null
    private var shortcutBindings: List<ShortcutBindings.Binding> = emptyList()
    private var systemApp = false
    private var preferSecondaryDisplay = false

    // Drag-to-launch (dock icons and app menu): the floating icon that
    // follows the finger, the frame showing where the window will open,
    // and the context menus a long press may have opened before the drag.
    private var dragGhost: ImageView? = null
    private var dragPreview: View? = null
    private var dragActive = false
    private var dragFromMenu = false
    private var dockAppContextMenu: View? = null
    private var appContextMenu: View? = null

    // Dock width resize by dragging its left/right edge.
    private var dockResizing = false
    private var resizeRightEdge = true
    private var resizeDownRawX = 0f
    private var resizeStartPercent = DockResize.MAX_PERCENT
    private var resizePercent = DockResize.MAX_PERCENT

    // Auto-collapse: hide the dock after a period without interaction. Its
    // own handler, because dockHandler is cleared wholesale on show/hide.
    private val collapseHandler = Handler(Looper.getMainLooper())
    private val collapseRunnable = Runnable { collapseDockIfIdle() }

    // Tap-outside collapse: when the app menu last saw an outside touch, so
    // the dock can tell a tap inside the menu (ignore) from one outside
    // everything (collapse).
    private var lastAppMenuOutsideAt = 0L

    // A touch on one of the dock's own extra windows (apps button,
    // scrollbar): the dock sees it as "outside" but must not collapse.
    private var lastOwnOverlayTouchAt = 0L

    // Drag-to-launch: package being dragged (for the strip's per-app width).
    private var dragPackage: String? = null

    // Scrolling tiling strip and its scrollbar, the separate apps button
    // and the handle line shown while the dock is collapsed.
    private var appsOrb: ImageView? = null
    private var appsOrbContainer: FrameLayout? = null
    private var appsOrbX = 0
    private var handleLine: View? = null
    // The pill lives in its own small window, centred at the bottom, that
    // never moves: the dock window no longer shrinks to the pill (that
    // resize is what sent the pill flying in from the top or side and left
    // it off-centre).
    private var pillWindow: FrameLayout? = null
    private lateinit var pillParams: WindowManager.LayoutParams
    private var pillWindowShown = false
    // Height of the system's bottom gesture strip, from the window insets.
    private var gestureInsetPx = 0
    // Folded / unfolded / landscape: which look's settings apply now.
    private var currentLook = DockLooks.UNFOLDED
    private var collapsedDownX = 0f
    private var collapsedDownY = 0f
    // Pill drag: the dock follows the finger up from the pill.
    private var pillDragging = false
    private var runningTasksFailed = false
    private var pillDragTravel = 0f
    private var pillVelocity: VelocityTracker? = null
    private var pillThresholdPx = 0
    private val splitExecutor = Executors.newSingleThreadExecutor()
    // Labels of the deep shortcuts currently listed in the pin-shortcut
    // submenu; lets the click handler tell shortcut entries apart from
    // other Action items with the same icon.
    private val appShortcutsPinning = mutableSetOf<String>()
    private lateinit var dockLayoutParams: WindowManager.LayoutParams
    private lateinit var searchEt: EditText
    private lateinit var tasksGv: RecyclerView
    private lateinit var favoritesGv: RecyclerView
    private lateinit var appsGv: RecyclerView
    private lateinit var wifiManager: WifiManager
    private lateinit var batteryReceiver: BatteryStatsReceiver
    private lateinit var soundEventsReceiver: SoundEventsReceiver
    // Receivers registered anonymously since the first release leaked on
    // service recreation: only 2 of 7 could ever be unregistered. All are
    // named now so onDestroy() can unregister every one.
    private var launcherMessageReceiver: BroadcastReceiver? = null
    private var notificationServiceReceiver: BroadcastReceiver? = null
    private var wallpaperReceiver: BroadcastReceiver? = null
    private var packageRemovedReceiver: BroadcastReceiver? = null
    private var wifiStateReceiver: BroadcastReceiver? = null
    private var bluetoothStateReceiver: BroadcastReceiver? = null
    private lateinit var gestureDetector: GestureDetector
    private lateinit var db: DBHelper
    private lateinit var dockHandler: Handler
    private var dock: HoverInterceptorLayout? = null
    private lateinit var bluetoothManager: BluetoothManager
    private lateinit var pinnedApps: ArrayList<App>
    private lateinit var dateTv: TextClock
    private var maxApps = 0
    private var maxAppsLandscape = 0
    private lateinit var context: Context
    private lateinit var tasks: ArrayList<AppTask>
    private var lastUpdate: Long = 0
    // Task strip: nothing is drawn while the dock is collapsed, so changes
    // then only mark it stale and it refreshes once on show. A refresh that
    // hits the 500 ms throttle is deferred to its end instead of dropped.
    private var runningTasksStale = false
    private val runningTasksHandler = Handler(Looper.getMainLooper())
    private val deferredRunningTasks = Runnable { updateRunningTasks() }
    // Apps button: its drawable and blur are only re-applied when something
    // that affects them changed, not on every show.
    private var orbStyleKey: String? = null
    private var dockHeight: Int = 0
    private lateinit var handleLayoutParams: WindowManager.LayoutParams
    private lateinit var launcherApps: LauncherApps
    private lateinit var displayManager: DisplayManager
    private lateinit var displayListener: DisplayManager.DisplayListener
    private lateinit var keyguardManager: KeyguardManager
    private var iconPackUtils: IconPackUtils? = null
    private var notificationBridge: INotificationServiceBridge? = null
    private lateinit var connectivityManager: ConnectivityManager
    private var notificationLayout: NotificationLayout? = null
    private lateinit var statusArea: LinearLayout
    override fun onCreate() {
        super.onCreate()
        db = DBHelper(this)
        activityManager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(this)
        sharedPreferences.registerOnSharedPreferenceChangeListener(this)
        displayManager = getSystemService(DISPLAY_SERVICE) as DisplayManager
        connectivityManager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        wifiManager = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
        bluetoothManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        keyguardManager = getSystemService(KEYGUARD_SERVICE) as KeyguardManager
        launcherApps = getSystemService(LAUNCHER_APPS_SERVICE) as LauncherApps
        dockHandler = Handler(Looper.getMainLooper())
        if (sharedPreferences.getString("icon_pack", "")!!.isNotEmpty()) {
            iconPackUtils = IconPackUtils(this)
        }
        //Shizuku stuff
        initWrappers()
        // Sticky: also fires if the binder arrived before this listener
        // was added (the race that left the wrappers null).
        Shizuku.addBinderReceivedListenerSticky(shizukuBinderReceived)
        Shizuku.addRequestPermissionResultListener(shizukuPermissionResult)
        Shizuku.addBinderDeadListener(shizukuBinderDead)
    }

    private val shizukuBinderReceived = Shizuku.OnBinderReceivedListener { initWrappers() }
    private val shizukuBinderDead = Shizuku.OnBinderDeadListener { destroyWrappers() }
    private val shizukuPermissionResult =
        Shizuku.OnRequestPermissionResultListener { _, result ->
            if (result == PackageManager.PERMISSION_GRANTED) initWrappers()
        }

    /** Rebuild missing or dead wrappers, throttled; cheap when all are alive. */
    private fun ensureWrappers() {
        val now = SystemClock.uptimeMillis()
        // Missing wrappers (Shizuku not ready yet) retry quickly; wrappers
        // that were built but report dead retry slowly, so a device where
        // one never links does not rebuild it every couple of seconds.
        val missing = activityWrapperField == null || wifiWrapperField == null ||
                bluetoothWrapperField == null
        if (now - lastWrapperAttempt < if (missing) WRAPPER_RETRY_MS else WRAPPER_DEAD_RETRY_MS) return
        val healthy = activityWrapperField?.isAlive() == true &&
                wifiWrapperField?.isAlive() == true &&
                bluetoothWrapperField?.isAlive() == true
        if (healthy) return
        lastWrapperAttempt = now
        initWrappers()
    }

    @Synchronized
    private fun destroyWrappers() {
        DockServiceState.wrapperStatus = "Shizuku binder died at ${java.util.Date()}"
        activityManagerWrapper = null
        wifiManagerWrapper = null
        bluetoothManagerWrapper = null
        DockServiceState.activityManagerWrapper = null
        DockServiceState.wifiManagerWrapper = null
        DockServiceState.bluetoothManagerWrapper = null
    }

    @Synchronized
    private fun initWrappers() {
        lastWrapperAttempt = SystemClock.uptimeMillis()
        val ping = try { Shizuku.pingBinder() } catch (_: Throwable) { false }
        if (!DeviceUtils.hasShizukuPermission()) {
            DockServiceState.wrapperStatus =
                "not built at ${java.util.Date()}: Shizuku binder ${if (ping) "up" else "not ready"}, " +
                        "permission ${if (ping) DeviceUtils.hasShizukuPermission() else "unknown"}"
        } else {
            val failures = mutableListOf<String>()
            // Each wrapper links against hidden framework classes at
            // verification time (IActivityManager$Stub.asInterface and
            // friends). On frameworks where those references stopped
            // resolving, construction throws NoSuchMethodError — an Error,
            // not an Exception, so the old blanket catch never saw it — and
            // one failed wrapper took the whole service down in onCreate:
            // no dock anywhere (secondary display included) and, with the
            // service dead, the app kept claiming accessibility was off.
            // Build each one on its own and catch Throwable: a wrapper that
            // cannot come up degrades its own features instead of killing
            // the dock.
            if (activityWrapperField?.isAlive() != true) try {
                activityWrapperField = ActivityManagerWrapper()
                if (activityWrapperField?.isAlive() != true) failures += "ActivityManager came up dead"
            } catch (t: Throwable) {
                activityWrapperField = null
                failures += "ActivityManager: $t"
                CrashLog.log("ActivityManagerWrapper", t)
            }
            if (wifiWrapperField?.isAlive() != true) try {
                wifiWrapperField = WifiManagerWrapper()
            } catch (t: Throwable) {
                wifiWrapperField = null
                failures += "Wifi: $t"
                CrashLog.log("WifiManagerWrapper", t)
            }
            if (bluetoothWrapperField?.isAlive() != true) try {
                bluetoothWrapperField = BluetoothManagerWrapper()
            } catch (t: Throwable) {
                bluetoothWrapperField = null
                failures += "Bluetooth: $t"
                CrashLog.log("BluetoothManagerWrapper", t)
            }
            DockServiceState.wrapperStatus = "built at ${java.util.Date()}" +
                    if (failures.isEmpty()) "" else "; " + failures.joinToString("; ")
        }
        // Mirror wrapper state into DockServiceState so the diagnostics
        // panel can read isAlive() without reaching into the service.
        DockServiceState.activityManagerWrapper = activityWrapperField
        DockServiceState.wifiManagerWrapper = wifiWrapperField
        DockServiceState.bluetoothManagerWrapper = bluetoothWrapperField
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Split-screen attempt log survives restarts (diagnostics panel).
        SplitScreen.init(this)
        isRunning = true
        DockServiceState.isRunning = true
        Utils.startupTime = System.currentTimeMillis()
        systemApp = AppUtils.isSystemApp(this, packageName)
        maxApps = sharedPreferences.getString("max_running_apps", "10")!!.toInt()
        maxAppsLandscape = sharedPreferences.getString("max_running_apps_landscape", "10")!!.toInt()
        preferSecondaryDisplay = sharedPreferences.getString("dock_display_placement", "primary") == "external"
        // createViews can throw an Error (an IllegalAccessError from a
        // hidden-API link that resurfaced, or a WindowManager error on a
        // display that rejects the window) before the service publishes
        // itself; an uncaught Throwable here kills the binding, leaving the
        // service listed but never bound (#268, #253). Fall back to the main
        // display, and if that also fails, log and stay bound so the user can
        // Reactivate from the permissions dialog instead of crashing the app.
        try {
            createViews()
        } catch (t: Throwable) {
            CrashLog.log(packageName, "createViews on service connect failed", t)
            try {
                removeAllViews()
                createViews(preferSecondary = false)
            } catch (t2: Throwable) {
                CrashLog.log(packageName, "createViews fallback also failed", t2)
            }
        }

        // F5: the drag watcher self-disables while the toggle is off and
        // while no task exists, so it costs nothing but a pref read when idle.
        startSnapWatcher()

        //Listen for launcher messages
        launcherMessageReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.getStringExtra("action")) {
                    LAUNCHER_RESUMED -> pinDock()
                    ACTION_LAUNCH_APP -> launchApp(
                        intent.getStringExtra("mode"),
                        intent.getStringExtra("app")!!
                    )
                    ACTION_OPEN_MENU -> toggleAppMenu()
                }
            }
        }
        ContextCompat.registerReceiver(
            this, launcherMessageReceiver,
            IntentFilter(LAUNCHER_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED
        )

        //Tell the launcher the service has connected
        sendBroadcast(
            Intent(DOCK_SERVICE_ACTION)
                .setPackage(packageName)
                .putExtra("action", DOCK_SERVICE_CONNECTED)
        )

        // Discrete update check against the fork's GitHub Releases: the fork
        // is not on F-Droid, so this is how a user learns a new release
        // shipped. Fire-and-forget on a background dispatcher — never blocks
        // startup, rate-limits itself to once per 24h, and caches the verdict
        // so the Settings entry can show it without a network hit. Gated by
        // the "check for updates automatically" toggle (default on): the fork
        // just gained INTERNET and a silent startup check, so the user keeps
        // explicit consent over the network hit.
        if (sharedPreferences.getBoolean(UpdateChecker.KEY_AUTO_CHECK, true)) {
            CoroutineScope(Dispatchers.IO).launch {
                UpdateChecker.checkSilentIfNeeded(applicationContext)
            }
        }

        //Register receivers
        notificationServiceReceiver = object : BroadcastReceiver() {
            override fun onReceive(p1: Context, intent: Intent) {
                when (intent.getStringExtra("action")) {
                    NOTIFICATION_SERVICE_CONNECTED -> {
                        bindNotificationService()
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            this, notificationServiceReceiver,
            IntentFilter(NOTIFICATION_SERVICE_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        soundEventsReceiver = SoundEventsReceiver()
        val soundEventsFilter = IntentFilter()
        soundEventsFilter.addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
        soundEventsFilter.addAction(Intent.ACTION_POWER_CONNECTED)
        ContextCompat.registerReceiver(
            this,
            soundEventsReceiver,
            soundEventsFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        wallpaperReceiver = object : BroadcastReceiver() {
            override fun onReceive(p1: Context, intent: Intent) {
                applyTheme()
            }
        }
        ContextCompat.registerReceiver(
            this, wallpaperReceiver,
            IntentFilter(Intent.ACTION_WALLPAPER_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val filter = IntentFilter(Intent.ACTION_PACKAGE_FULLY_REMOVED)
        filter.addDataScheme("package")
        packageRemovedReceiver = object : BroadcastReceiver() {
            override fun onReceive(
                context: Context?,
                intent: Intent?
            ) {
                loadPinnedApps()
                updateRunningTasks()
            }
        }
        ContextCompat.registerReceiver(
            this, packageRemovedReceiver,
            filter, ContextCompat.RECEIVER_NOT_EXPORTED
        )

        displayListener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) {
                Log.e(packageName, "Display added $displayId")
                if (preferSecondaryDisplay)
                    restartUI()
            }

            override fun onDisplayRemoved(displayId: Int) {
                Log.e(packageName, "Display removed $displayId")
                if (preferSecondaryDisplay) {
                    restartUI()
                }
            }

            override fun onDisplayChanged(displayId: Int) {
            }
        }

        displayManager.registerDisplayListener(displayListener, null)

        batteryReceiver = BatteryStatsReceiver(
            context,
            batteryBtn,
            sharedPreferences.getBoolean("show_battery_level$orientationValue", false)
        )
        updateBatteryBtn()
        ContextCompat.registerReceiver(
            this, batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        wifiStateReceiver = object : BroadcastReceiver() {
            override fun onReceive(p0: Context?, p1: Intent?) {
                updateWiFiStatus()
            }
        }
        ContextCompat.registerReceiver(
            this, wifiStateReceiver,
            IntentFilter(WifiManager.WIFI_STATE_CHANGED_ACTION), ContextCompat.RECEIVER_NOT_EXPORTED
        )

        bluetoothStateReceiver = object : BroadcastReceiver() {
            override fun onReceive(p0: Context?, p1: Intent?) {
                updateBluetoothStatus()
            }
        }
        ContextCompat.registerReceiver(
            this, bluetoothStateReceiver,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED
        )

        connectivityManager.registerNetworkCallback(
            NetworkRequest.Builder().addTransportType(
                NetworkCapabilities.TRANSPORT_WIFI
            ).build(), wifiNetworkCallback
        )


        bindNotificationService()

        //Play startup sound
        DeviceUtils.playEventSound(this, "startup_sound")

        //Show the dock
        if (sharedPreferences.getBoolean("pin_dock", true))
            pinDock()
        else
            Toast.makeText(context, R.string.start_message, Toast.LENGTH_LONG).show()

    }

    private fun getAppActions(app: App): ArrayList<Action> {
        val actions = ArrayList<Action>()
        if (DeepShortcutManager.hasHostPermission(context)) {
            if (!DeepShortcutManager.getShortcuts(app.packageName, context).isNullOrEmpty())
                actions.add(Action(R.drawable.ic_shortcuts, getString(R.string.shortcuts), MenuCommand.SHORTCUTS))
        }
        actions.add(Action(R.drawable.ic_manage, getString(R.string.manage), MenuCommand.MANAGE))
        actions.add(Action(R.drawable.ic_launch_mode, getString(R.string.open_as), MenuCommand.OPEN_AS))
        if (DeviceUtils.getDisplays(this).size > 1)
            actions.add(Action(R.drawable.ic_add_to_desktop, getString(R.string.launch_in), MenuCommand.LAUNCH_IN))
        if (AppUtils.isPinned(context, app, AppUtils.PINNED_LIST))
            actions.add(Action(R.drawable.ic_remove_favorite, getString(R.string.remove), MenuCommand.REMOVE_FAVORITE))
        if (getPinActions(app).isNotEmpty())
            actions.add(Action(R.drawable.ic_pin, getString(R.string.add_to), MenuCommand.ADD_TO))

        return actions
    }

    private fun getDockAppActions(app: DockApp): ArrayList<Action> {
        val actions = ArrayList<Action>()
        if (AppUtils.isPinned(this, app, AppUtils.DOCK_PINNED_LIST)) {
            actions.add(Action(R.drawable.ic_unpin, getString(R.string.unpin), MenuCommand.UNPIN))
            actions.add(Action(R.drawable.ic_arrow_right, getString(R.string.move), MenuCommand.MOVE))
        } else
            actions.add(Action(R.drawable.ic_pin, getString(R.string.pin), MenuCommand.PIN))

        if (app.tasks.isNotEmpty() && app.tasks[0].id != -1) {
            if (DeviceUtils.hasShizukuPermission()) {
                if (app.tasks[0].windowingMode == WINDOWING_MODE_FREEFORM) {
                    actions.add(Action(R.drawable.ic_launch_mode, getString(R.string.resize), MenuCommand.RESIZE))
                    actions.add(Action(R.drawable.ic_snap_top, getString(R.string.snap), MenuCommand.SNAP))
                    actions.add(Action(R.drawable.ic_corners, getString(R.string.remember_window_size), MenuCommand.SAVE_WINDOW_SIZE))
                }
                actions.add(Action(R.drawable.ic_close, getString(R.string.close), MenuCommand.CLOSE))
                actions.add(Action(R.drawable.ic_power, getString(R.string.force_stop), MenuCommand.FORCE_STOP))
            }
            // Moving a running task to another display needs no special
            // privileges: relaunching it with a different launch display
            // reparents the existing task (see sendTaskToDisplay).
            if (DeviceUtils.getDisplays(this).size > 1)
                actions.add(Action(R.drawable.ic_screen, getString(R.string.send_to_display), MenuCommand.SEND_TO_DISPLAY))
        }
        return actions
    }

    private fun getPinActions(app: App): ArrayList<Action> {
        val actions = ArrayList<Action>()
        if (!AppUtils.isPinned(context, app, AppUtils.PINNED_LIST))
            actions.add(Action(R.drawable.ic_add_favorite, getString(R.string.favorites), MenuCommand.FAVORITES))
        if (!AppUtils.isPinned(context, app, AppUtils.DESKTOP_LIST))
            actions.add(Action(R.drawable.ic_add_to_desktop, getString(R.string.desktop), MenuCommand.DESKTOP))
        if (!AppUtils.isPinned(context, app, AppUtils.DOCK_PINNED_LIST))
            actions.add(Action(R.drawable.ic_pin, getString(R.string.dock), MenuCommand.DOCK))
        // Deep shortcuts can be pinned to the dock too (C2): offered
        // whenever the app exposes at least one not already pinned.
        if (DeepShortcutManager.hasHostPermission(context)) {
            val shortcuts = DeepShortcutManager.getShortcuts(app.packageName, context)
            if (!shortcuts.isNullOrEmpty()) {
                val pinnable = shortcuts.any {
                    !AppUtils.isShortcutPinned(context, it, AppUtils.DOCK_PINNED_LIST)
                }
                if (pinnable)
                    actions.add(Action(R.drawable.ic_pin, getString(R.string.pin_shortcut_to_dock), MenuCommand.PIN_SHORTCUT_TO_DOCK))
            }
        }

        return actions
    }

    override fun onDockAppClicked(app: DockApp, anchor: View) {
        val tasks = app.tasks
        if (tasks.size == 1) {
            val taskId = tasks[0].id
            if (taskId == -1) {
                // Pinned deep shortcuts (no running task) launch through
                // LauncherApps.startShortcut; plain pinned apps launch
                // through the normal intent path.
                if (!launchPinnedShortcutIfAny(app.packageName))
                    launchApp(null, app.packageName)
            } else if (getDefaultLaunchMode(app.packageName) == "dynamic") {
                // Already running: bring it in next to the app on screen
                // (or just to the front when it is the one on screen).
                if (appMenuVisible) hideAppMenu()
                launchIntoSplit(
                    app.packageName, null, tasks[0],
                    DropPlan.Split(Display.DEFAULT_DISPLAY, Rect(), SnapZones.SnapZone.RIGHT_HALF),
                    pinnedShortcutOnly = false, quiet = true
                )
            } else
                activityManager.moveTaskToFront(taskId, 0)
        } else if (tasks.size > 1) {
            val view = LayoutInflater.from(context).inflate(R.layout.task_list, null)
            val layoutParams = Utils.makeWindowParams(-2, -2, context, preferSecondaryDisplay)
            ColorUtils.applyMainColor(context, sharedPreferences, view)
            layoutParams.gravity = Gravity.BOTTOM or Gravity.START
            layoutParams.flags = (WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH)
            layoutParams.y = Utils.dpToPx(context, 2) + dockReservedPx()
            val location = IntArray(2)
            anchor.getLocationOnScreen(location)
            layoutParams.x = location[0]
            view.setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    windowManager.removeView(view)
                }
                false
            }
            val tasksLv = view.findViewById<ListView>(R.id.tasks_lv)
            tasksLv.adapter = AppTaskAdapter(context, tasks)
            tasksLv.setOnItemClickListener { adapterView, _, position, _ ->
                activityManager.moveTaskToFront(
                    (adapterView.getItemAtPosition(position) as AppTask).id, 0
                )
                windowManager.removeView(view)
            }
            windowManager.addView(view, layoutParams)
        } else launchApp(getDefaultLaunchMode(app.packageName), app.packageName)
        if (getDefaultLaunchMode(app.packageName) == "fullscreen") {
            if (isPinned && sharedPreferences.getBoolean("auto_unpin", true)) {
                unpinDock()
            }
        } else {
            if (!isPinned && sharedPreferences.getBoolean("auto_pin", true)) {
                pinDock()
            }
        }
    }

    override fun onDockAppLongClicked(app: DockApp, view: View) {
        showDockAppContextMenu(app, view)
    }

    // ---- Drag-to-launch ----
    //
    // Pull an icon up out of the dock (or long-press then drag, from the
    // dock or the app menu) and drop it on the screen: the app opens in a
    // window centered on the drop point, or tiled to a half/quarter when
    // dropped near a side/top edge or corner (DragLaunch). Dropping back on
    // the dock cancels. A running app is brought to front and moved there
    // (the move needs Shizuku/root); otherwise it launches with those bounds.

    private val dragGhostDp = 56

    /** Fingertip drops are less precise than window drags. */
    private val dragEdgeMinDp = 48

    override fun isDockAppDragEnabled() = sharedPreferences.getBoolean("drag_to_launch", true)

    override fun isAppDragEnabled() = sharedPreferences.getBoolean("drag_to_launch", true)

    override fun onDockAppDragStart(app: DockApp, view: View, rawX: Float, rawY: Float) {
        dragPackage = app.packageName
        startAppDrag(iconPackUtils?.getAppThemedIcon(app.packageName) ?: app.icon, false)
    }

    override fun onDockAppDragMove(rawX: Float, rawY: Float) = updateAppDrag(rawX, rawY)

    override fun onDockAppDragEnd(app: DockApp, rawX: Float, rawY: Float, cancelled: Boolean) {
        val target = finishAppDrag(rawX, rawY, cancelled) ?: return
        val running = app.tasks.firstOrNull { it.id != -1 }
        val pinnedOnly = app.tasks.isNotEmpty() && app.tasks[0].id == -1
        launchAtDrop(app.packageName, null, running, target, pinnedOnly)
    }

    override fun onAppDragStart(app: App, item: View, rawX: Float, rawY: Float) {
        dragPackage = app.packageName
        startAppDrag(iconPackUtils?.getAppThemedIcon(app.packageName) ?: app.icon, true)
    }

    override fun onAppDragMove(rawX: Float, rawY: Float) = updateAppDrag(rawX, rawY)

    override fun onAppDragEnd(app: App, rawX: Float, rawY: Float, cancelled: Boolean) {
        val target = finishAppDrag(rawX, rawY, cancelled) ?: return
        // The calculator result row is not an app.
        if (app.packageName == "$packageName.calc") return
        val running = if (::tasks.isInitialized)
            tasks.firstOrNull { it.packageName == app.packageName && it.id != -1 } else null
        launchAtDrop(app.packageName, app, running, target, false)
    }

    /** The display the dock (and its overlays) live on. */
    private fun dockDisplayId(): Int =
        if (preferSecondaryDisplay) DeviceUtils.getSecondaryDisplay(context)?.displayId
            ?: Display.DEFAULT_DISPLAY else Display.DEFAULT_DISPLAY

    private fun dragOverlayParams(width: Int, height: Int) =
        WindowManager.LayoutParams().apply {
            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            format = PixelFormat.TRANSLUCENT
            // Raw touch coordinates are display coordinates: lay the
            // overlays out against the whole display, not the area left
            // between the system bars.
            flags = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            gravity = Gravity.TOP or Gravity.START
            this.width = width
            this.height = height
        }

    private fun startAppDrag(icon: Drawable?, fromMenu: Boolean) {
        removeDragOverlays()
        dragActive = true
        dragFromMenu = fromMenu
        dismissAppContextMenus()
        // Hide the menu without removing its window: the drag's touch
        // stream belongs to that window and would be cancelled with it.
        if (fromMenu && appMenuVisible) appMenu?.alpha = 0f
        dock?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)

        // Preview first, then the icon, so the icon draws above the frame.
        val preview = View(context)
        val background = AppCompatResources.getDrawable(context, R.drawable.round_rect)?.mutate()
        background?.setColorFilter(
            getMainColors(sharedPreferences, this)[0], PorterDuff.Mode.SRC_ATOP
        )
        background?.alpha = 110
        preview.background = background
        preview.visibility = View.INVISIBLE
        try {
            windowManager.addView(preview, dragOverlayParams(1, 1))
            dragPreview = preview
        } catch (e: Exception) {
            Log.e(packageName, "drag preview failed: $e")
        }

        val size = Utils.dpToPx(context, dragGhostDp)
        val ghost = ImageView(context)
        ghost.setImageDrawable(icon?.constantState?.newDrawable()?.mutate() ?: icon)
        ghost.scaleType = ImageView.ScaleType.FIT_CENTER
        ghost.alpha = 0.9f
        try {
            windowManager.addView(ghost, dragOverlayParams(size, size))
            dragGhost = ghost
        } catch (e: Exception) {
            Log.e(packageName, "drag icon failed: $e")
        }
    }

    private fun updateAppDrag(rawX: Float, rawY: Float) {
        if (!dragActive) return
        dragGhost?.let { ghost ->
            val params = ghost.layoutParams as WindowManager.LayoutParams
            params.x = rawX.toInt() - params.width / 2
            params.y = rawY.toInt() - params.height / 2
            try {
                windowManager.updateViewLayout(ghost, params)
            } catch (_: Exception) {
            }
        }
        val preview = dragPreview ?: return
        val plan = dragPlan(rawX, rawY)
        if (plan == null) {
            preview.visibility = View.INVISIBLE
            return
        }
        val bounds = plan.preview
        val params = preview.layoutParams as WindowManager.LayoutParams
        params.x = bounds.left
        params.y = bounds.top
        params.width = bounds.width()
        params.height = bounds.height()
        preview.visibility = View.VISIBLE
        try {
            windowManager.updateViewLayout(preview, params)
        } catch (_: Exception) {
        }
    }

    /**
     * What a drop at (rawX, rawY) will do, with the frame to preview:
     *  - at the very edge of the screen: One UI split screen on that side;
     *  - elsewhere, with tiling on (needs Shizuku): a pop-up column inserted
     *    into the scrolling strip before / after the window it lands on;
     *  - elsewhere, tiling off or unavailable: a floating window (half
     *    screen in the wider edge bands), as before.
     * Null over the dock: the drop is cancelled.
     */
    private fun dragPlan(rawX: Float, rawY: Float): DropPlan? {
        val displayId = dockDisplayId()
        val usable = snapUsableArea(displayId) ?: return null
        val x = rawX.toInt()
        val y = rawY.toInt()
        if (y >= usable.bottom) return null
        if (sharedPreferences.getBoolean("split_on_edge_drop", true)) {
            val display = DeviceUtils.getDisplayBounds(context, displayId)
            val zone = DragLaunch.veryEdgeFor(
                display.width(), display.height(), x - display.left, y - display.top,
                Utils.dpToPx(this, SPLIT_EDGE_DP), usable.bottom - display.top
            )
            if (zone != null) {
                val half = SnapZones.boundsFor(
                    zone, usable.left, usable.top, usable.width(), usable.height()
                )
                return DropPlan.Split(
                    displayId, Rect(half.left, half.top, half.right, half.bottom), zone
                )
            }
        }
        val standard = AppUtils.makeLaunchBounds(context, "standard", dockHeight, displayId)
        val minBand = Utils.dpToPx(this, dragEdgeMinDp)
        val target = DragLaunch.targetFor(
            usable.left, usable.top, usable.width(), usable.height(),
            x, y, standard.width(), standard.height(), minBand
        ) ?: return null
        val b = target.bounds
        return DropPlan.Floating(displayId, Rect(b.left, b.top, b.right, b.bottom))
    }

    /** End the drag; returns the plan, or null to launch nothing. */
    private fun finishAppDrag(
        rawX: Float, rawY: Float, cancelled: Boolean
    ): DropPlan? {
        if (!dragActive) return null
        val target = if (cancelled) null else dragPlan(rawX, rawY)
        removeDragOverlays()
        dragActive = false
        if (dragFromMenu) {
            if (target != null && appMenuVisible) hideAppMenu()
            appMenu?.alpha = 1f
        }
        scheduleDockCollapse()
        return target
    }

    private fun removeDragOverlays() {
        for (view in listOf(dragGhost, dragPreview)) {
            if (view != null && view.isAttachedToWindow) {
                try {
                    windowManager.removeView(view)
                } catch (_: Exception) {
                }
            }
        }
        dragGhost = null
        dragPreview = null
    }

    // ---- Drop plans ----

    /** What a drop does; [preview] is the frame shown while dragging. */
    private sealed class DropPlan(val displayId: Int, val preview: Rect) {
        /** One UI split screen on [zone]'s side. */
        class Split(displayId: Int, preview: Rect, val zone: SnapZones.SnapZone) :
            DropPlan(displayId, preview)

        /** Plain floating window at [preview] (tiling off / no Shizuku). */
        class Floating(displayId: Int, preview: Rect) : DropPlan(displayId, preview)
    }

    // ---- One UI split screen ----

    /**
     * Open [packageName] in One UI's split screen on the side of the edge it
     * was dropped on. The dropped app comes to the front full screen, then
     * WMShell moves the app that was in front before it into the side stage
     * on the opposite side (pairing the two). When a split is already up,
     * the dropped app itself goes into the side stage instead — moving a
     * task that is already split can crash SystemUI. Without Shizuku, falls
     * back to FLAG_ACTIVITY_LAUNCH_ADJACENT.
     */
    private fun launchIntoSplit(
        packageName: String, app: App?, runningTask: AppTask?, plan: DropPlan.Split,
        pinnedShortcutOnly: Boolean, quiet: Boolean = false
    ) {
        val position = DragLaunch.splitPositionFor(plan.zone)
        // Don't wait for the throttle here: try a rebuild right now.
        if (activityWrapperField?.isAlive() != true) initWrappers()
        val wrapper = activityWrapperField
        SplitScreen.beginAttempt("edge drop: $packageName, zone ${plan.zone}, side $position")
        try {
            if (wrapper == null || !wrapper.isAlive() || !DeviceUtils.hasShizukuPermission()) {
                // No task list without Shizuku: assume an app is in front
                // and split it; the toggle itself needs no Shizuku.
                // No task list without Shizuku: the focused app (tracked
                // from accessibility events) is the partner.
                val focused = AppUtils.currentApp.takeIf {
                    it.isNotBlank() && it != packageName && it !in homePackages() &&
                            packageManager.getLaunchIntentForPackage(it) != null
                }
                SplitScreen.log("no Shizuku [${DockServiceState.wrapperStatus}]: partner from focus: ${focused ?: "none"}")
                if (focused != null) splitWithTrampoline(packageName, app, focused, null, null, position)
                else toggleSplitThenAdjacent(packageName, app, null, null, position)
                return
            }
            val home = homePackage()
            val before = wrapper.getRunningTasks(16)
            val modes = before.associate { it.taskId to SplitScreen.windowingMode(it) }
            fun pkgOf(t: ActivityManager.RunningTaskInfo) =
                t.topActivity?.packageName ?: t.baseActivity?.packageName
            SplitScreen.log("home $home; tasks: " + before.take(8).joinToString { t ->
                "#${t.taskId} ${pkgOf(t)} ${SplitScreen.modeName(modes[t.taskId])}" +
                        " type ${SplitScreen.activityType(t) ?: "?"}" +
                        (if (SplitScreen.isVisible(t) == false) " hidden" else "")
            })

            // A split (One UI's own, 2 or 3 apps, 90:10 included) is already
            // up: moving one of its tasks crashes SystemUI, so no shell
            // commands — ask the system to open the app next to it instead.
            val splitTasks = before.filter { modes[it.taskId] == SplitScreen.MODE_MULTI_WINDOW }
            if (splitTasks.isNotEmpty()) {
                SplitScreen.log(
                    "a split is showing (#${splitTasks.joinToString { "${it.taskId}" }}): LAUNCH_ADJACENT, no shell commands"
                )
                SplitScreen.log("split before: " + describeSplit(wrapper))
                if (runningTask != null && modes[runningTask.id] == SplitScreen.MODE_MULTI_WINDOW) {
                    SplitScreen.log("dropped app is already in the split: bringing it forward")
                    activityManager.moveTaskToFront(runningTask.id, 0)
                } else launchAdjacent(packageName, app)
                // Record what One UI did with it (replaced a half, added a
                // third app, or went full screen): read-only.
                splitExecutor.execute {
                    try {
                        Thread.sleep(SPLIT_WAIT_MS / 2)
                        SplitScreen.log("split after: " + describeSplit(wrapper))
                    } catch (_: Throwable) {
                    }
                }
                return
            }

            // Pair with the app on screen: the front-most task that is a
            // normal app (not a home screen or recents) and not hidden.
            // Skip only the dropped app: Smart Dock's own settings is a
            // real app window and a fine partner. If a home screen comes first, the user is on a home screen and there is
            // nothing to split with (One UI won't split a launcher, and
            // picking a background home task is what made moveToSideStage a
            // silent no-op).
            val homes = homePackages()
            val partnerTask = run {
                for (t in before) {
                    val pkg = pkgOf(t) ?: continue
                    if (pkg == packageName) continue
                    // The activity type decides when it can be read: Smart
                    // Dock itself has a home activity, so a package check
                    // threw out its settings screen. Package lists only
                    // stand in when the type is unreadable.
                    val type = SplitScreen.activityType(t)
                    val isHome = if (type != null) type != SplitScreen.ACTIVITY_TYPE_STANDARD
                    else pkg in homes || pkg == home
                    if (SplitScreen.isVisible(t) == false) continue
                    if (isHome) return@run null
                    // System overlays that run as tasks (Samsung's gesture
                    // service "navillera", for one) can't be opened: skip
                    // anything without a launcher entry.
                    if (packageManager.getLaunchIntentForPackage(pkg) == null) continue
                    // A pop-up over the app is not what gets split: look under it.
                    if (modes[t.taskId] == SplitScreen.MODE_FREEFORM) continue
                    return@run t
                }
                null
            }
            val partnerMode = partnerTask?.let { modes[it.taskId] }
            val display = DeviceUtils.getDisplayBounds(context, plan.displayId)
            // Mode unreadable on this build: a task covering the whole
            // display is full screen for our purpose.
            fun isFullscreen(mode: Int?, taskId: Int) = mode == SplitScreen.MODE_FULLSCREEN ||
                    (mode == null && wrapper.getTaskBounds(taskId)?.let {
                        it.width() >= display.width() && it.height() >= display.height()
                    } == true)
            val partner = partnerTask?.taskId?.takeIf { isFullscreen(partnerMode, it) }
            SplitScreen.log(
                "partner: ${partnerTask?.let { "#${it.taskId} ${pkgOf(it)} ${SplitScreen.modeName(partnerMode)}" } ?: "none"}" +
                        (if (partnerTask != null && partner == null) " (not full screen: not moved)" else "") +
                        "; dropped app running: ${runningTask?.id ?: "no"}"
            )
            if (partner == null) {
                // Nothing to pair with: open the app, then (for an edge drop)
                // split it with One UI's own "Select app" picker in the
                // other half. A Dynamic tap just opens it full screen.
                if (runningTask != null) activityManager.moveTaskToFront(runningTask.id, 0)
                else if (!(pinnedShortcutOnly && launchPinnedShortcutIfAny(packageName)))
                    launchPlain(packageName, app, plan.displayId)
                if (!quiet) splitWithPicker(packageName, wrapper, position)
                return
            }
            splitWithTrampoline(packageName, app, pkgOf(partnerTask!!)!!, partner, wrapper, position)
        } catch (t: Throwable) {
            SplitScreen.log("failed: $t")
        }
    }

    /**
     * Native split through [SplitLaunchActivity]: since Android 12L an
     * adjacent launch only splits when it comes from a full-screen activity,
     * so the trampoline opens one app next to itself and the other in its
     * own place. The adjacent app goes to the side stage (right or bottom by
     * default), so the dropped app is the adjacent one for a right-edge drop.
     * With Shizuku the result is checked: the halves are swapped if needed,
     * and if no split came up the accessibility toggle is tried instead.
     */
    private fun splitWithTrampoline(
        packageName: String, app: App?, partnerPkg: String, partnerTask: Int?,
        wrapper: ActivityManagerWrapper?, position: Int
    ) {
        if (app != null && app.userHandle != Process.myUserHandle()) {
            // A work-profile app can't be started from the trampoline.
            toggleSplitThenAdjacent(packageName, app, partnerTask, wrapper, position)
            return
        }
        val (adjacent, stage) =
            if (position == 1) packageName to partnerPkg else partnerPkg to packageName
        SplitScreen.log("trampoline: $adjacent next to it, $stage in its place")
        try {
            SplitLaunchActivity.start(context, adjacent, stage)
        } catch (t: Throwable) {
            SplitScreen.log("trampoline failed to start: $t")
            toggleSplitThenAdjacent(packageName, app, partnerTask, wrapper, position)
            return
        }
        if (wrapper == null) return
        splitExecutor.execute {
            try {
                val up = waitForSplit(wrapper)
                SplitScreen.log("after trampoline: split showing $up")
                if (up) fixSplitSide(wrapper, packageName, partnerTask, position)
                else collapseHandler.post {
                    SplitScreen.log("no split from the trampoline: trying the split toggle")
                    toggleSplitThenAdjacent(packageName, app, partnerTask, wrapper, position)
                }
                collapseHandler.post { updateRunningTasks() }
            } catch (t: Throwable) {
                SplitScreen.log("failed: $t")
            }
        }
    }

    /**
     * Native split the way Splitz does it (github.com/Dee-Hem/Split-Screen,
     * GPL-3.0): with the partner app in front, the accessibility "toggle
     * split screen" action (Android's own split button) splits it, then the
     * dropped app opens in the other half with FLAG_ACTIVITY_LAUNCH_ADJACENT.
     * Smart Dock already is an accessibility service, so this needs no
     * Shizuku; WMShell's moveToSideStage was accepted by One UI but ignored.
     * With Shizuku the waits follow the real split state instead of fixed
     * delays, and the halves are swapped if the dropped app landed on the
     * other side from the edge it was dropped on.
     */
    private fun toggleSplitThenAdjacent(
        packageName: String, app: App?, partner: Int?,
        wrapper: ActivityManagerWrapper?, position: Int
    ) {
        if (partner != null) activityManager.moveTaskToFront(partner, 0)
        collapseHandler.postDelayed({
            val toggled = try {
                performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            } catch (t: Throwable) {
                SplitScreen.log("toggle split screen threw: $t")
                false
            }
            SplitScreen.log("toggle split screen action -> $toggled")
            if (!toggled) {
                launchPlain(packageName, app, Display.DEFAULT_DISPLAY)
                return@postDelayed
            }
            splitExecutor.execute {
                try {
                    val up = waitForSplit(wrapper)
                    SplitScreen.log(if (wrapper == null) "waited (no task list)" else "split showing: $up")
                    collapseHandler.post { launchAdjacent(packageName, app) }
                    if (wrapper != null) fixSplitSide(wrapper, packageName, partner, position)
                    collapseHandler.post { updateRunningTasks() }
                } catch (t: Throwable) {
                    SplitScreen.log("failed: $t")
                }
            }
        }, if (partner != null) SPLIT_FRONT_SETTLE_MS else 0L)
    }

    /** Worker thread: wait until a task is in a split stage (or a fixed delay without Shizuku). */
    private fun waitForSplit(wrapper: ActivityManagerWrapper?): Boolean {
        if (wrapper == null) {
            Thread.sleep(SPLIT_BLIND_WAIT_MS)
            return false
        }
        val deadline = SystemClock.elapsedRealtime() + SPLIT_WAIT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            if (wrapper.getRunningTasks(8).any {
                    SplitScreen.windowingMode(it) == SplitScreen.MODE_MULTI_WINDOW
                }) {
                // Give the divider a moment to finish its transition.
                Thread.sleep(SPLIT_SETTLE_MS)
                return true
            }
            Thread.sleep(100)
        }
        return false
    }

    /** Worker thread: once both halves are up, swap them if the dropped app is on the wrong side. */
    private fun fixSplitSide(
        wrapper: ActivityManagerWrapper, packageName: String, partner: Int?, position: Int
    ) {
        val deadline = SystemClock.elapsedRealtime() + SPLIT_WAIT_MS
        while (SystemClock.elapsedRealtime() < deadline) {
            Thread.sleep(150)
            val dropped = wrapper.getRunningTasks(16).firstOrNull {
                (it.topActivity?.packageName ?: it.baseActivity?.packageName) == packageName &&
                        it.taskId != partner &&
                        SplitScreen.windowingMode(it) == SplitScreen.MODE_MULTI_WINDOW
            } ?: continue
            val bounds = wrapper.getTaskBounds(dropped.taskId) ?: return
            val display = DeviceUtils.getDisplayBounds(context, Display.DEFAULT_DISPLAY)
            // Side by side when the half is clearly narrower than the screen.
            val sideBySide = bounds.width() < display.width() * 0.9f
            val side = if (sideBySide) {
                if (bounds.centerX() < display.centerX()) 0 else 1
            } else {
                if (bounds.centerY() < display.centerY()) 0 else 1
            }
            SplitScreen.log("dropped app #${dropped.taskId} at $bounds: side $side, wanted $position")
            if (side != position) SplitScreen.switchSplitPosition()
            return
        }
        SplitScreen.log("dropped app never showed up in the split")
    }

    /** Started with no window options: a normal full-screen task. */
    private fun launchPlain(packageName: String, app: App?, displayId: Int) {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null || (app != null && app.userHandle != Process.myUserHandle())) {
            launchApp("fullscreen", packageName, null, app, displayId, rememberMode = false)
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            startActivity(intent)
        } catch (e: Exception) {
            launchApp("fullscreen", packageName, null, app, displayId, rememberMode = false)
        }
    }

    /** Open the app in the other half of the split (or next to the app in front). */
    private fun launchAdjacent(packageName: String, app: App?) {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) {
            launchApp("fullscreen", packageName, null, app, rememberMode = false)
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        try {
            startActivity(intent)
        } catch (e: Exception) {
            launchApp("fullscreen", packageName, null, app, rememberMode = false)
        }
    }

    /**
     * The dropped app is opening full screen with nothing to pair it with:
     * once it is in front, Android's own split action (the accessibility
     * "toggle split screen") splits it and One UI fills the other half with
     * its "Select app" picker, as from Recents. With Shizuku the app's side
     * is then matched to the edge it was dropped on.
     */
    private fun splitWithPicker(packageName: String, wrapper: ActivityManagerWrapper?, position: Int) {
        SplitScreen.log("no partner: opening the app, then One UI's app picker")
        splitExecutor.execute {
            try {
                var inFront = false
                if (wrapper == null) Thread.sleep(SPLIT_BLIND_WAIT_MS)
                else {
                    val deadline = SystemClock.elapsedRealtime() + SPLIT_WAIT_MS
                    while (!inFront && SystemClock.elapsedRealtime() < deadline) {
                        val top = wrapper.getRunningTasks(1).firstOrNull()
                        inFront = top != null && (top.topActivity?.packageName
                            ?: top.baseActivity?.packageName) == packageName &&
                                SplitScreen.isVisible(top) != false
                        if (!inFront) Thread.sleep(100)
                    }
                }
                Thread.sleep(SPLIT_FRONT_SETTLE_MS)
                collapseHandler.post {
                    val toggled = try {
                        performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                    } catch (t: Throwable) {
                        SplitScreen.log("split action threw: $t")
                        false
                    }
                    SplitScreen.log("app in front: ${if (wrapper == null) "?" else inFront}; split action -> $toggled")
                    if (!toggled) {
                        Toast.makeText(context, R.string.split_needs_partner, Toast.LENGTH_SHORT).show()
                        return@post
                    }
                    if (wrapper != null) splitExecutor.execute {
                        try {
                            Thread.sleep(SPLIT_SIDE_CHECK_MS)
                            SplitScreen.log("after split action: " + describeSplit(wrapper))
                            fixSplitSide(wrapper, packageName, null, position)
                        } catch (_: Throwable) {
                        }
                    }
                }
            } catch (t: Throwable) {
                SplitScreen.log("failed: $t")
            }
        }
    }

    /** The tasks currently in a split: package, bounds and Samsung stage slot. */
    private fun describeSplit(wrapper: ActivityManagerWrapper): String {
        val split = wrapper.getRunningTasks(16).filter {
            SplitScreen.windowingMode(it) == SplitScreen.MODE_MULTI_WINDOW
        }
        if (split.isEmpty()) return "no split"
        return split.joinToString("; ") {
            "#${it.taskId} ${it.topActivity?.packageName ?: it.baseActivity?.packageName} " +
                    "${wrapper.getTaskBounds(it.taskId)} stage ${SplitScreen.stageConfig(it) ?: "?"}"
        }
    }

    /** Every installed home screen (One UI Home stays alive behind a third-party launcher). */
    private fun homePackages(): Set<String> = try {
        packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_ALL
        ).mapNotNull { it.activityInfo?.packageName }.toSet()
    } catch (_: Exception) {
        emptySet()
    }

    private fun homePackage(): String? = try {
        packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName
    } catch (_: Exception) {
        null
    }

    private fun removeOverlay(view: View) {
        if (view.isAttachedToWindow) try {
            windowManager.removeView(view)
        } catch (_: Exception) {
        }
    }

    // ---- Separate apps button (One UI 9.5 style) ----

    private fun separateAppsButton() =
        sharedPreferences.getBoolean("separate_apps_button", false)

    /**
     * The app menu button as its own round button left of the dock, shown
     * and hidden with the dock, styled like it (solid / blur / glass).
     */
    private fun updateAppsOrb() {
        if (dock == null || !::dockLayoutParams.isInitialized || !::appsBtn.isInitialized) return
        if (!separateAppsButton()) {
            appsOrbContainer?.let { removeOverlay(it) }
            appsOrbContainer = null
            appsOrb = null
            return
        }
        val size = dockHeight
        val headroom = Utils.dpToPx(context, BOUNCE_HEADROOM_DP)
        // The window is a transparent container a little taller than the
        // button, so the button can bounce up into it while animating.
        val container = appsOrbContainer ?: FrameLayout(context).also { appsOrbContainer = it }
        val orb = appsOrb ?: ImageView(context).also { o ->
            o.scaleType = ImageView.ScaleType.CENTER_INSIDE
            o.setOnClickListener { toggleAppMenu() }
            o.setOnLongClickListener {
                launchApp(null, null, Intent(Settings.ACTION_APPLICATION_SETTINGS))
                true
            }
            o.setOnTouchListener { _, e ->
                if (e.actionMasked == MotionEvent.ACTION_DOWN)
                    lastOwnOverlayTouchAt = SystemClock.elapsedRealtime()
                false
            }
            appsOrb = o
            container.addView(o, FrameLayout.LayoutParams(size, size, Gravity.BOTTOM))
        }
        (orb.layoutParams as? FrameLayout.LayoutParams)?.let {
            if (it.width != size || it.height != size) {
                it.width = size
                it.height = size
                orb.layoutParams = it
            }
        }
        val wasAttached = container.isAttachedToWindow
        val styleKey = "$size|${System.identityHashCode(appsBtn.drawable)}|${appsBtn.imageTintList}"
        val restyle = !wasAttached || styleKey != orbStyleKey
        if (restyle) {
            orb.setImageDrawable(appsBtn.drawable?.constantState?.newDrawable()?.mutate())
            orb.imageTintList = appsBtn.imageTintList
            orb.colorFilter = appsBtn.colorFilter
            val pad = size / 4
            orb.setPadding(pad, pad, pad, pad)
        }
        val params = (container.layoutParams as? WindowManager.LayoutParams)
            ?: Utils.makeWindowParams(size, size + headroom, context, preferSecondaryDisplay)
        val shown = dockLayout.isVisible && dock!!.isVisible
        params.width = size
        params.height = size + headroom
        params.gravity = Gravity.BOTTOM or Gravity.START
        params.x = appsOrbX
        params.y = dockOffsetPx()
        // Hidden: let touches through instead of blocking that corner.
        params.flags = if (shown) params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        else params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        container.visibility = if (shown) View.VISIBLE else View.INVISIBLE
        try {
            if (container.isAttachedToWindow) windowManager.updateViewLayout(container, params)
            else windowManager.addView(container, params)
        } catch (e: Exception) {
            Log.e(packageName, "apps button failed: $e")
            return
        }
        if (!restyle) return
        orbStyleKey = styleKey
        // After adding: a blur hangs off the window.
        if (SurfaceStyle.style(sharedPreferences) == SurfaceStyle.SOLID) {
            SurfaceStyle.clear(orb)
            orb.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
            }
            ColorUtils.applyMainColor(context, sharedPreferences, orb)
        } else SurfaceStyle.apply(
            context, sharedPreferences, orb, getMainColors(sharedPreferences, this)[0],
            SurfaceStyle.SHAPE_ROUND, size / 2, size
        )
    }

    /** Slide the separate apps button in (with the dock's bounce) or out. */
    private fun animateAppsOrb(show: Boolean) {
        val orb = appsOrb ?: return
        val travel = (dockHeight + Utils.dpToPx(context, BOUNCE_HEADROOM_DP)).toFloat()
        orb.animate().cancel()
        if (show) {
            orb.translationY = travel
            orb.animate().translationY(0f)
                .setDuration(SHOW_ANIM_MS)
                .setInterpolator(DecelerateInterpolator(SLIDE_DECELERATION))
                .start()
        } else orb.animate().translationY(travel)
            .setDuration(HIDE_ANIM_MS)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    // ---- Pill (handle line) ----
    //
    // While the dock is collapsed with the swipe activation, the dock window
    // shrinks to the pill: a visible line (width, thickness, height from the
    // bottom and color are settings) inside a slightly larger touch area.
    // Swipe up on it or tap it to bring the dock back. Without the pill, the
    // old invisible full-width strip is used.

    private fun pillWidthPx() = Utils.dpToPx(
        context, (DockLooks.getString(sharedPreferences, "pill_width", currentLook, "120").toIntOrNull() ?: 120)
            .coerceIn(PILL_MIN_WIDTH_DP, PILL_MAX_WIDTH_DP)
    )

    private fun pillThicknessPx() = Utils.dpToPx(
        context, (DockLooks.getString(sharedPreferences, "pill_thickness", currentLook, "4").toIntOrNull() ?: 4)
            .coerceIn(PILL_MIN_THICKNESS_DP, PILL_MAX_THICKNESS_DP)
    )

    /**
     * Upward travel that counts as a pill swipe: 3 dp at the highest
     * sensitivity up to 30 dp at the lowest. Gesture navigation steals a
     * swipe from the bottom edge once it passes its own slop (the window
     * then gets ACTION_CANCEL), so a short threshold lets the dock react
     * before the home gesture takes the touch.
     */
    private fun pillSwipeThresholdPx(): Int {
        val level = (sharedPreferences.getString("pill_swipe_sensitivity", "7")!!.toIntOrNull() ?: 7)
            .coerceIn(1, PILL_MAX_SENSITIVITY)
        return Utils.dpToPx(context, (PILL_MAX_SENSITIVITY + 1 - level) * 3)
    }

    private fun pillOffsetPx() = Utils.dpToPx(
        context, (DockLooks.getString(sharedPreferences, "pill_offset", currentLook, "4").toIntOrNull() ?: 4)
            .coerceIn(0, PILL_MAX_OFFSET_DP)
    )

    private fun pillColor(): Int {
        val rgb = ColorUtils.toColor(DockLooks.getString(sharedPreferences, "pill_color", currentLook, "#FFFFFF"))
        val alpha = DockLooks.getInt(sharedPreferences, "pill_alpha", currentLook, 230).coerceIn(0, 255)
        return (rgb and 0x00FFFFFF) or (alpha shl 24)
    }

    private fun styleHandleLine() {
        val line = handleLine ?: return
        val thickness = pillThicknessPx()
        line.background = GradientDrawable().apply {
            cornerRadius = thickness / 2f
            setColor(pillColor())
            // A faint edge keeps a light pill visible on light wallpapers.
            setStroke(Utils.dpToPx(context, 1).coerceAtLeast(1), 0x33000000)
        }
        (line.layoutParams as? FrameLayout.LayoutParams)?.let {
            it.width = pillWidthPx()
            it.height = thickness
            it.bottomMargin = pillLiftPx()
            it.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            line.layoutParams = it
        }
    }

    private fun gestureStripOf(insets: WindowInsets?): Int =
        insets?.getInsets(WindowInsets.Type.mandatorySystemGestures())?.bottom ?: 0

    /**
     * Height of the system's bottom gesture strip. A touch that starts in it
     * belongs to the home gesture whatever window is on top (Android lets no
     * app take that over), so the pill sits right on top of the strip.
     */
    private fun systemGestureStripPx(): Int {
        if (gestureInsetPx <= 0) {
            val fromWindows = maxOf(
                gestureStripOf(pillWindow?.rootWindowInsets),
                gestureStripOf(dock?.rootWindowInsets)
            )
            if (fromWindows > 0) gestureInsetPx = fromWindows
        }
        if (gestureInsetPx > 0) return gestureInsetPx
        val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (id != 0) resources.getDimensionPixelSize(id) else 0
    }

    /** Height of the pill line above the screen bottom: exactly as set. */
    private fun pillLiftPx() = pillOffsetPx()

    /**
     * Height of the pill window. The line may sit low, inside the system
     * gesture strip, but the window always reaches PILL_GRAB_ABOVE_STRIP_DP
     * above that strip: a swipe that starts there (just above the line) is
     * the pill's, not the home gesture's.
     */
    private fun pillWindowHeightPx(): Int {
        val pad = Utils.dpToPx(context, PILL_TOUCH_PAD_DP)
        return maxOf(
            pillLiftPx() + pillThicknessPx() + 2 * pad,
            systemGestureStripPx() + Utils.dpToPx(context, PILL_GRAB_ABOVE_STRIP_DP)
        )
    }

    /**
     * Size the pill window: wider than the line, reaching above it for an
     * easy grab, and down to the screen edge so the line can rise from it.
     * Always bottom-centre, never moved.
     */
    private fun layoutPill() {
        val window = pillWindow ?: return
        styleHandleLine()
        val pad = Utils.dpToPx(context, PILL_TOUCH_PAD_DP)
        pillParams.width = pillWidthPx() + 4 * pad
        pillParams.height = pillWindowHeightPx()
        pillParams.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        pillParams.x = 0
        pillParams.y = 0
        try {
            windowManager.updateViewLayout(window, pillParams)
        } catch (_: Exception) {
        }
    }

    private fun setPillWindowShown(shown: Boolean) {
        val window = pillWindow ?: return
        if (shown == pillWindowShown) return
        pillWindowShown = shown
        // INVISIBLE, not GONE: the window keeps receiving insets.
        window.visibility = if (shown) View.VISIBLE else View.INVISIBLE
        pillParams.flags = if (shown)
            pillParams.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        else pillParams.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        try {
            windowManager.updateViewLayout(window, pillParams)
        } catch (_: Exception) {
        }
    }

    /**
     * Collapsed: the dock window keeps its size and place but stops taking
     * touches (no resize, so nothing jumps); the pill window takes over.
     */
    private fun applyCollapsedGeometry() {
        if (dock != null && ::dockLayoutParams.isInitialized) {
            applyDockWidth(update = false)
            dockLayoutParams.height = dockHeight
            dockLayoutParams.y = dockOffsetPx()
            dockLayoutParams.flags =
                dockLayoutParams.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            dock!!.setPadding(0, 0, 0, 0)
            try {
                windowManager.updateViewLayout(dock, dockLayoutParams)
            } catch (_: Exception) {
            }
        }
        layoutPill()
        updateHandleLine()
    }

    private fun isCollapsedToStrip() = ::dockLayout.isInitialized && dockLayout.isGone &&
            dock?.isVisible == true

    /**
     * Bring the collapsed dock back from a swipe up or a tap on the pill,
     * with a light haptic tick like the One UI taskbar. Uses the view's
     * feedback, so it follows the system "touch interactions" vibration
     * setting.
     */
    private fun summonDock() {
        (pillWindow ?: dock)?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        showDock()
    }

    /**
     * The pill is the only way to bring a hidden dock back now: the swipe
     * strip and the floating handle were folded into it.
     */
    private fun showHandleLine() = true

    /** The pill shows while the dock is collapsed; mid-drag it only fades out. */
    private fun updateHandleLine() {
        val line = handleLine ?: return
        if (pillDragging) {
            // Keep the window touchable: the drag's touches still come here.
            line.alpha = 0f
            return
        }
        line.alpha = 1f
        setPillWindowShown(isCollapsedToStrip())
    }

    /** No slide animation when a window's size or place changes. */
    private fun disableWindowMoveAnimation(params: WindowManager.LayoutParams) {
        params.windowAnimations = 0
        try {
            HiddenApiBypass.addHiddenApiExemptions("L")
            val field = WindowManager.LayoutParams::class.java.getField("privateFlags")
            field.setInt(params, field.getInt(params) or PRIVATE_FLAG_NO_MOVE_ANIMATION)
        } catch (_: Throwable) {
        }
    }

    private fun createPillWindow() {
        val container = FrameLayout(context)
        val line = View(context)
        container.addView(
            line, FrameLayout.LayoutParams(
                pillWidthPx(), pillThicknessPx(), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            )
        )
        handleLine = line
        pillParams = Utils.makeWindowParams(1, 1, context, preferSecondaryDisplay)
        pillParams.flags = pillParams.flags or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        // Placed against the real screen edge, whatever bars an app shows
        // or hides (that is what pushed it off-centre in some apps).
        pillParams.fitInsetsTypes = 0
        pillParams.layoutInDisplayCutoutMode =
            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        disableWindowMoveAnimation(pillParams)
        val pad = Utils.dpToPx(context, PILL_TOUCH_PAD_DP)
        pillParams.width = pillWidthPx() + 4 * pad
        pillParams.height = pillWindowHeightPx()
        pillParams.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        pillParams.x = 0
        pillParams.y = 0
        container.visibility = View.INVISIBLE
        pillWindowShown = false
        container.setOnApplyWindowInsetsListener { view, insets ->
            val strip = gestureStripOf(insets)
            if (strip > 0 && strip != gestureInsetPx) {
                gestureInsetPx = strip
                view.post { layoutPill() }
            }
            insets
        }
        container.setOnTouchListener { _, event -> onPillTouch(event) }
        pillWindow = container
        windowManager.addView(container, pillParams)
        styleHandleLine()
    }

    /** Swipe up on the pill pulls the dock up under the finger; a tap brings it back. */
    private fun onPillTouch(motionEvent: MotionEvent): Boolean {
        val dy = collapsedDownY - motionEvent.rawY
        when (motionEvent.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // A touch that starts inside the system gesture strip can be
                // taken by the home gesture at any moment (ACTION_CANCEL);
                // the pill still follows it until then and keeps the dock
                // if the swipe was already going up.
                collapsedDownX = motionEvent.rawX
                collapsedDownY = motionEvent.rawY
                pillDragging = false
                pillThresholdPx = pillSwipeThresholdPx()
                pillVelocity?.recycle()
                pillVelocity = VelocityTracker.obtain()
                pillVelocity?.addMovement(motionEvent)
            }

            MotionEvent.ACTION_MOVE -> {
                pillVelocity?.addMovement(motionEvent)
                onPillDrag(dy)
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                pillVelocity?.addMovement(motionEvent)
                pillVelocity?.computeCurrentVelocity(1000)
                val upVelocity = -(pillVelocity?.yVelocity ?: 0f)
                pillVelocity?.recycle()
                pillVelocity = null
                val cancelled = motionEvent.actionMasked == MotionEvent.ACTION_CANCEL
                if (pillDragging) {
                    if (cancelled) {
                        pillDragging = false
                        finishDockShow()
                    } else endPillDrag(dy, upVelocity)
                } else if (cancelled) {
                    if (dy >= pillThresholdPx / 2f && dy > 0) summonDock()
                } else {
                    val slop = ViewConfiguration.get(context).scaledTouchSlop
                    if (hypot(motionEvent.rawX - collapsedDownX, dy) < slop) summonDock()
                    else if (upVelocity > ViewConfiguration.get(context).scaledMinimumFlingVelocity)
                        summonDock()
                }
            }
        }
        return true
    }

    private fun dismissAppContextMenus() {
        for (menu in listOf(dockAppContextMenu, appContextMenu)) {
            if (menu != null && menu.isAttachedToWindow) {
                try {
                    windowManager.removeView(menu)
                } catch (_: Exception) {
                }
            }
        }
        dockAppContextMenu = null
        appContextMenu = null
    }

    private fun launchAtDrop(
        packageName: String, app: App?, runningTask: AppTask?,
        plan: DropPlan, pinnedShortcutOnly: Boolean
    ) {
        when (plan) {
            is DropPlan.Split ->
                return launchIntoSplit(packageName, app, runningTask, plan, pinnedShortcutOnly)

            is DropPlan.Floating -> {}
        }
        val displayId = plan.displayId
        val rect = plan.preview
        val wrapper = activityManagerWrapper
        if (runningTask != null && wrapper != null && wrapper.isAlive()) {
            // Already running: bring it up and move it to the drop spot.
            activityManager.moveTaskToFront(runningTask.id, 0)
            collapseHandler.postDelayed({ wrapper.resizeTask(runningTask.id, rect) }, 150)
            if (!isPinned && sharedPreferences.getBoolean("auto_pin", true)) pinDock()
            dockHandler.postDelayed({ updateRunningTasks() }, Timers.RUNNING_TASKS_REFRESH_MS)
            return
        }
        if (pinnedShortcutOnly && launchPinnedShortcutIfAny(packageName)) return
        launchApp(
            "custom", packageName, null, app, displayId,
            rememberMode = false, boundsOverride = rect
        )
    }

    // ---- Auto-collapse ----

    /** (Re)start the idle timer; a delay of 0 means never collapse. */
    private fun scheduleDockCollapse() {
        collapseHandler.removeCallbacks(collapseRunnable)
        val seconds =
            sharedPreferences.getString("auto_collapse_delay", "0")!!.toIntOrNull() ?: 0
        if (seconds <= 0) return
        collapseHandler.postDelayed(collapseRunnable, seconds * 1000L)
    }

    private fun collapseDockIfIdle() {
        if (!::dockLayout.isInitialized || !dockLayout.isVisible) return
        // Never fold the dock away from under something the user is in.
        if (appMenuVisible || quickSettingsPanelVisible || powerMenuVisible ||
            dragActive || dockResizing
        ) {
            scheduleDockCollapse()
            return
        }
        if (isPinned) unpinDock() else hideDock(0)
    }

    // ---- Dock width ----

    private fun applyDockWidth(update: Boolean = true) {
        setDockWidthPercent(
            DockResize.parsePercent(DockLooks.getString(sharedPreferences, "dock_width", currentLook, "100")), update
        )
    }

    private fun setDockWidthPercent(percent: Int, update: Boolean) {
        if (!::dockLayoutParams.isInitialized) return
        // With the separate apps button, the button + gap + dock are centred
        // together and the dock gives up room when it would not fit.
        val orb = if (separateAppsButton()) dockHeight + Utils.dpToPx(context, ORB_GAP_DP) else 0
        if (percent >= DockResize.MAX_PERCENT && orb == 0) {
            dockLayoutParams.width = WindowManager.LayoutParams.MATCH_PARENT
            dockLayoutParams.gravity = Gravity.BOTTOM or Gravity.START
            dockLayoutParams.x = 0
        } else {
            val displayWidth = DeviceUtils.getDisplayBounds(context, dockDisplayId()).width()
            val dockWidth = DockResize.widthPx(percent, displayWidth)
                .coerceAtMost(displayWidth - orb).coerceAtLeast(1)
            val groupLeft = ((displayWidth - dockWidth - orb) / 2).coerceAtLeast(0)
            dockLayoutParams.width = dockWidth
            dockLayoutParams.gravity = Gravity.BOTTOM or Gravity.START
            dockLayoutParams.x = groupLeft + orb
            appsOrbX = groupLeft
        }
        if (update && dock != null) {
            try {
                windowManager.updateViewLayout(dock, dockLayoutParams)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Keep the system back gesture off the dock's resize bands, so dragging
     * an edge resizes instead of going back (the bands sit on the screen
     * edges when the dock is full width).
     */
    private fun updateDockGestureExclusion() {
        val d = dock ?: return
        if (!sharedPreferences.getBoolean("dock_edge_resize", true)) {
            d.systemGestureExclusionRects = emptyList()
            return
        }
        val grip = d.edgeGripPx
        d.systemGestureExclusionRects = listOf(
            Rect(0, 0, grip, d.height), Rect(d.width - grip, 0, d.width, d.height)
        )
    }

    private val dockEdgeResizeListener = object : HoverInterceptorLayout.EdgeResizeListener {
        override fun canResize() = sharedPreferences.getBoolean("dock_edge_resize", true) &&
                ::dockLayout.isInitialized && dockLayout.isVisible

        override fun onResizeStart(rightEdge: Boolean, downRawX: Float) {
            dockResizing = true
            resizeRightEdge = rightEdge
            resizeDownRawX = downRawX
            resizeStartPercent =
                DockResize.parsePercent(DockLooks.getString(sharedPreferences, "dock_width", currentLook, "100"))
            resizePercent = resizeStartPercent
        }

        override fun onResizeMove(rawX: Float) {
            val displayWidth = DeviceUtils.getDisplayBounds(context, dockDisplayId()).width()
            val percent = DockResize.percentFor(
                resizeStartPercent, resizeRightEdge, resizeDownRawX, rawX, displayWidth
            )
            if (percent != resizePercent) {
                resizePercent = percent
                setDockWidthPercent(percent, true)
            }
        }

        override fun onResizeEnd(rawX: Float) {
            onResizeMove(rawX)
            dockResizing = false
            sharedPreferences.edit()
                .putString(DockLooks.key("dock_width", currentLook), resizePercent.toString()).apply()
            scheduleDockCollapse()
        }
    }

    // ---- Blur / liquid glass surfaces ----

    private fun applyDockSurface() {
        val alphaOverride =
            if (sharedPreferences.getBoolean("override_dock_background_alpha", false))
                sharedPreferences.getInt("dock_background_alpha", 255) else null
        SurfaceStyle.apply(
            context, sharedPreferences, dockLayout,
            getMainColors(sharedPreferences, this)[0],
            SurfaceStyle.dockShape(sharedPreferences),
            SurfaceStyle.cornerRadiusPx(context, sharedPreferences),
            dockHeight, alphaOverride
        )
    }

    private fun applyAppMenuSurface() {
        val menu = appMenu ?: return
        val fullscreen = sharedPreferences.getBoolean("app_menu_fullscreen", false)
        SurfaceStyle.apply(
            context, sharedPreferences, menu,
            getMainColors(sharedPreferences, this)[0],
            if (fullscreen) SurfaceStyle.SHAPE_FLAT else SurfaceStyle.SHAPE_ROUND,
            SurfaceStyle.cornerRadiusPx(context, sharedPreferences), 0
        )
    }

    /** Plain (solid-style) app menu background, before the theme tint. */
    private fun appMenuSolidShape() = SurfaceStyle.solidShape(
        if (sharedPreferences.getBoolean("app_menu_fullscreen", false)) SurfaceStyle.SHAPE_FLAT
        else SurfaceStyle.SHAPE_ROUND,
        SurfaceStyle.cornerRadiusPx(context, sharedPreferences), 0
    )

    // ---- Dock vertical position ----

    /** Gap between the dock and the bottom of the screen while it is shown. */
    private fun dockOffsetPx(): Int = Utils.dpToPx(
        context,
        (DockLooks.getString(sharedPreferences, "dock_bottom_offset", currentLook, "0").toIntOrNull() ?: 0)
            .coerceIn(0, MAX_DOCK_OFFSET_DP)
    )

    /** Screen height taken by the dock: windows tile above this. */
    private fun dockReservedPx(): Int = dockHeight + dockOffsetPx()

    private fun applyDockOffset() {
        if (!::dockLayoutParams.isInitialized || dock == null) return
        val y = dockOffsetPx()
        if (dockLayoutParams.y != y) {
            dockLayoutParams.y = y
            try {
                windowManager.updateViewLayout(dock, dockLayoutParams)
            } catch (_: Exception) {
            }
        }
    }

    // ---- Tap outside to collapse ----

    private fun onDockOutsideTouch() {
        if (!sharedPreferences.getBoolean("collapse_on_outside_touch", true)) return
        if (!::dockLayout.isInitialized || !dockLayout.isVisible || dragActive || dockResizing) return
        val touchedAt = SystemClock.elapsedRealtime()
        // The app menu gets its own copy of the same touch; wait a moment so
        // we know whether the touch landed inside it.
        collapseHandler.postDelayed({
            if (SystemClock.elapsedRealtime() - lastOwnOverlayTouchAt < OUTSIDE_TOUCH_WINDOW_MS * 2)
                return@postDelayed
            if (appMenuVisible) {
                // No outside event on the menu = the touch was in the menu.
                if (lastAppMenuOutsideAt < touchedAt - OUTSIDE_TOUCH_WINDOW_MS) return@postDelayed
                hideAppMenu()
            }
            // Panels with their own outside handling close themselves; the
            // dock stays while one of them is still up.
            if (quickSettingsPanelVisible || powerMenuVisible) return@postDelayed
            if (isPinned) unpinDock() else hideDock(0)
        }, OUTSIDE_TOUCH_WINDOW_MS)
    }

    // Pinned deep shortcuts carry no component and no running task; when the
    // dock pin list has a "shortcut:pkg id" line for this package, launch it.
    private fun launchPinnedShortcutIfAny(packageName: String): Boolean {
        val file = File(filesDir, AppUtils.DOCK_PINNED_LIST)
        if (!file.exists()) return false
        for (line in file.readLines()) {
            if (!line.startsWith("shortcut:")) continue
            val parts = line.removePrefix("shortcut:").split(" ")
            if (parts.size < 2 || parts[0] != packageName) continue
            if (DeepShortcutManager.startShortcutById(parts[0], parts[1], this)) {
                if (isPinned && sharedPreferences.getBoolean("auto_unpin", true)) unpinDock()
                return true
            }
        }
        return false
    }

    override fun onAppClicked(app: App, item: View) {
        if (app.packageName == "$packageName.calc") {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("results", app.name))
            Toast.makeText(context, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
        } else launchApp(null, app.packageName, null, app)
    }

    override fun onAppLongClicked(app: App, view: View) {
        if (app.packageName != "$packageName.calc") {
            showAppContextMenu(app, view)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // A window moved or resized: wake the snap-zone watcher (it sleeps
        // while nothing moves).
        if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED &&
            event.windowChanges and AccessibilityEvent.WINDOWS_CHANGE_BOUNDS != 0
        ) {
            wakeSnapWatcher()
            checkForThreeAppSplit()
        }
        if (!isPinned)
            return

        if (event.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            if (event.windowChanges.and(AccessibilityEvent.WINDOWS_CHANGE_REMOVED) == AccessibilityEvent.WINDOWS_CHANGE_REMOVED ||
                event.windowChanges.and(
                    AccessibilityEvent.WINDOWS_CHANGE_ADDED
                ) == AccessibilityEvent.WINDOWS_CHANGE_ADDED
            )
                updateRunningTasks()
        } else if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            // The real focused window (C1): the dock used to infer the
            // "current app" from the first entry of the running-tasks list,
            // which is a recency order, not a focus order — the indicator
            // under the dock icon could point at the wrong app. The event
            // carries the package that actually owns the focused window.
            val pkg = event.packageName?.toString()
            if (!pkg.isNullOrBlank() && pkg != packageName && pkg != AppUtils.currentApp) {
                AppUtils.currentApp = pkg
                if (::tasksGv.isInitialized && dockLayout.isVisible)
                    (tasksGv.adapter as? DockAppAdapter)?.notifyDataSetChanged()
                else runningTasksStale = true
            }
        } else if (sharedPreferences.getBoolean(
                "custom_toasts",
                false
            ) && event.eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED && event.parcelableData !is Notification && event.text.isNotEmpty()
        ) {
            val text = event.text[0].toString()
            val app = event.packageName.toString()
            showToast(app, text)
        }
    }

    private fun showToast(app: String, text: String) {
        val layoutParams = Utils.makeWindowParams(-2, -2, context, preferSecondaryDisplay)
        layoutParams.gravity = Gravity.BOTTOM or Gravity.CENTER
        layoutParams.y = dock!!.measuredHeight + Utils.dpToPx(context, 4)
        val toast = LayoutInflater.from(context).inflate(R.layout.toast, null)
        ColorUtils.applyMainColor(context, sharedPreferences, toast)
        val textTv = toast.findViewById<TextView>(R.id.toast_tv)
        val iconIv = toast.findViewById<ImageView>(R.id.toast_iv)
        textTv.text = text
        val notificationIcon = AppUtils.getAppIcon(context, app)
        iconIv.setImageDrawable(notificationIcon)
        ColorUtils.applyColor(iconIv, ColorUtils.getDrawableDominantColor(notificationIcon))
        toast.alpha = 0f
        toast.animate().alpha(1f).setDuration(250).interpolator = AccelerateDecelerateInterpolator()
        Handler(Looper.getMainLooper()).postDelayed({
            toast.animate().alpha(0f).setDuration(400)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .setListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        windowManager.removeView(toast)
                    }
                })
        }, 5000)
        windowManager.addView(toast, layoutParams)
    }

    override fun onInterrupt() {}

    //Handle keyboard shortcuts
    override fun onKeyEvent(event: KeyEvent): Boolean {
        // Track Meta presses to distinguish "Meta pressed alone" (open the
        // app menu) from "Meta held while other keys were used" (a modifier:
        // its release must do nothing). Without this, every Meta+X shortcut
        // was followed by the app menu opening on Meta's release (#267).
        metaTracker.onKey(event.action, event.keyCode, event.repeatCount)

        // AltGr (right Alt) reaches the app as Ctrl+Alt, or with
        // META_ALT_RIGHT_ON set: the shortcut block below fired on every
        // such chord, so typing AltGr+Q ("@" on many layouts) opened quick
        // settings and AltGr+L locked the desktop while the character was
        // still delivered to the app (#167). Dock shortcuts never use
        // Ctrl+Alt, so an AltGr chord is passed through untouched.
        if (KeyboardModifiers.isAltGrPassThrough(
                event.action, event.metaState, event.isAltPressed, event.isCtrlPressed
            )
        )
            return super.onKeyEvent(event)

        if (event.action == KeyEvent.ACTION_UP) {
            // F8: user bindings dispatch first — a custom chord shadows the
            // fixed defaults for that chord only; chords without a custom
            // binding fall through to the fixed block below, so bindings
            // and defaults coexist. The AltGr pass-through above already
            // kept Ctrl+Alt chords (unsavable by the editor) out of here.
            if (dispatchCustomShortcut(event)) return true
            if (event.isAltPressed) {
                if (event.keyCode == KeyEvent.KEYCODE_L && sharedPreferences.getBoolean(
                        "enable_lock_desktop",
                        true
                    )
                )
                    lockScreen()
                else if (event.keyCode == KeyEvent.KEYCODE_P && sharedPreferences.getBoolean(
                        "enable_open_settings",
                        true
                    )
                )
                    launchApp(
                        null, null,
                        Intent(Settings.ACTION_SETTINGS)
                    )
                else if (event.keyCode == KeyEvent.KEYCODE_T && sharedPreferences.getBoolean(
                        "enable_open_terminal",
                        false
                    )
                )
                    launchApp(null, sharedPreferences.getString("app_terminal", "com.termux")!!)
                else if (event.keyCode == KeyEvent.KEYCODE_Q && sharedPreferences.getBoolean(
                        "enable_expand_notifications",
                        true
                    )
                )
                    performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
                else if (event.keyCode == KeyEvent.KEYCODE_W && sharedPreferences.getBoolean(
                        "enable_toggle_pin",
                        true
                    )
                )
                    togglePin()
                else if (event.keyCode == KeyEvent.KEYCODE_M && sharedPreferences.getBoolean(
                        "enable_open_music",
                        true
                    )
                )
                    launchApp(null, sharedPreferences.getString("app_music", "")!!)
                else if (event.keyCode == KeyEvent.KEYCODE_B && sharedPreferences.getBoolean(
                        "enable_open_browser",
                        true
                    )
                )
                    launchApp(null, sharedPreferences.getString("app_browser", "")!!)
                else if (event.keyCode == KeyEvent.KEYCODE_A && sharedPreferences.getBoolean(
                        "enable_open_assist",
                        true
                    )
                )
                    launchApp(null, sharedPreferences.getString("app_assistant", "")!!)
                else if (event.keyCode == KeyEvent.KEYCODE_R && sharedPreferences.getBoolean(
                        "enable_open_rec",
                        true
                    )
                )
                    launchApp(null, sharedPreferences.getString("app_rec", "")!!)
                else if (event.keyCode == KeyEvent.KEYCODE_D)
                    startActivity(
                        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                else if (event.keyCode == KeyEvent.KEYCODE_O) {
                    toggleSoftKeyboard()
                } else if (event.keyCode == KeyEvent.KEYCODE_F12) {
                    // The Alt+F12 soft-reboot switch in Advanced settings is
                    // real again: it gates the shortcut here (the manual
                    // "Soft reboot" entry in the same screen stays
                    // unconditional).
                    if (sharedPreferences.getBoolean("enable_soft_reboot", false))
                        DeviceUtils.softReboot()
                }
                //Window management
                else if (event.keyCode == KeyEvent.KEYCODE_F3) {
                    if (tasks.isNotEmpty()) {
                        val task = tasks[0]
                        AppUtils.resizeTask(
                            context, "portrait", task.id, dockHeight, task.displayId
                        )
                    }
                } else if (event.keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                    if (tasks.isNotEmpty()) {
                        val task = tasks[0]
                        if (event.isShiftPressed)
                            launchApp(
                                "maximized",
                                task.packageName,
                                newInstance = true,
                                rememberMode = false
                            )
                        else
                            AppUtils.resizeTask(
                                context, "maximized", task.id, dockHeight, task.displayId
                            )
                    }
                } else if (event.keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                    if (tasks.isNotEmpty()) {
                        val task = tasks[0]
                        if (event.isShiftPressed)
                            launchApp(
                                "tiled-left",
                                task.packageName,
                                newInstance = true,
                                rememberMode = false
                            )
                        else
                            AppUtils.resizeTask(
                                context, "tiled-left", task.id, dockHeight, task.displayId
                            )
                        return true
                    }
                } else if (event.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                    if (tasks.isNotEmpty()) {
                        val task = tasks[0]
                        if (event.isShiftPressed)
                            launchApp(
                                "tiled-right",
                                task.packageName,
                                newInstance = true,
                                rememberMode = false
                            )
                        else
                            AppUtils.resizeTask(
                                context, "tiled-right", task.id, dockHeight, task.displayId
                            )
                        return true
                    }
                } else if (event.keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                    if (tasks.isNotEmpty()) {
                        val task = tasks[0]
                        if (event.isShiftPressed)
                            launchApp(
                                "standard",
                                task.packageName,
                                newInstance = true,
                                rememberMode = false
                            )
                        else
                            AppUtils.resizeTask(
                                context, "standard", task.id, dockHeight, task.displayId
                            )
                    }
                } else if (event.isShiftPressed) {
                    val index = when (event.keyCode) {
                        KeyEvent.KEYCODE_1 -> 0
                        KeyEvent.KEYCODE_2 -> 1
                        KeyEvent.KEYCODE_3 -> 2
                        KeyEvent.KEYCODE_4 -> 3
                        KeyEvent.KEYCODE_N -> 4
                        else -> -1
                    }
                    if (index == 4 && sharedPreferences.getBoolean("enable_new_instance", true)) {
                        if (tasks.isNotEmpty()) {
                            val task = tasks[0]
                            launchApp(null, task.packageName, newInstance = true)
                        }
                    } else if (index != -1 && sharedPreferences.getBoolean("enable_tiling", true)) {
                        val displays = DeviceUtils.getDisplays(this)
                        if (tasks.isNotEmpty() && displays.size > index) {
                            val task = tasks[0]
                            launchApp(null, task.packageName, displayId = displays[index].displayId)
                        }
                    }
                }
            } else {
                if (event.keyCode == KeyEvent.KEYCODE_CTRL_RIGHT && sharedPreferences.getBoolean(
                        "enable_ctrl_back",
                        true
                    )
                ) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    return true
                } else if (event.keyCode == KeyEvent.KEYCODE_MENU && sharedPreferences.getBoolean(
                        "enable_menu_recents",
                        false
                    )
                ) {
                    performGlobalAction(GLOBAL_ACTION_RECENTS)
                    return true
                } else if (event.keyCode == KeyEvent.KEYCODE_F10 && sharedPreferences.getBoolean(
                        "enable_f10",
                        true
                    )
                ) {
                    performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
                    return true
                } else if ((event.keyCode == KeyEvent.KEYCODE_HOME || event.keyCode == KeyEvent.KEYCODE_META_LEFT) && sharedPreferences.getBoolean(
                        "enable_open_menu",
                        true
                    )
                ) {
                    if (event.keyCode == KeyEvent.KEYCODE_META_LEFT && metaTracker.usedAsModifier) {
                        // Meta was used as a modifier (Meta+X shortcut); its
                        // release is not a menu press (#267).
                        return super.onKeyEvent(event)
                    }
                    toggleAppMenu()
                    return true
                }
            }
        }

        return super.onKeyEvent(event)
    }

    /**
     * F8 shortcut editor: resolve the chord against the user's custom
     * bindings and dispatch. The behaviors here must keep mirroring the
     * fixed block below (single actions, same toasts/pref gates) — the
     * catalog's prefKey/defaultEnabled pair mirrors the "enable_*" switches
     * so a custom binding never bypasses a toggle the user turned off.
     * Returns false when no binding matches, leaving the event to the fixed
     * defaults.
     */
    private fun dispatchCustomShortcut(event: KeyEvent): Boolean {
        val raw = PreferenceManager.getDefaultSharedPreferences(this)
            .getString(ShortcutBindings.PREF_KEY, null)
        if (raw != shortcutBindingsRaw) {
            shortcutBindingsRaw = raw
            shortcutBindings = ShortcutBindings.fromJson(raw)
        }
        if (shortcutBindings.isEmpty()) return false

        val mods = ShortcutBindings.modsOf(
            event.isCtrlPressed, event.isAltPressed, event.isShiftPressed, event.isMetaPressed
        )
        val action = ShortcutBindings.resolve(shortcutBindings, mods, event.keyCode)
            ?: return false
        if (!ShortcutBindingsStore.isActionEnabled(this, action)) return false
        return dispatchShortcutAction(action, event)
    }

    private fun dispatchShortcutAction(
        action: ShortcutBindings.ShortcutAction, event: KeyEvent
    ): Boolean = when (action) {
        ShortcutBindings.ShortcutAction.LOCK_DESKTOP -> {
            lockScreen(); true
        }
        ShortcutBindings.ShortcutAction.OPEN_SETTINGS -> {
            launchApp(null, null, Intent(Settings.ACTION_SETTINGS)); true
        }
        ShortcutBindings.ShortcutAction.OPEN_TERMINAL -> {
            launchApp(null, sharedPreferences.getString("app_terminal", "com.termux")!!); true
        }
        ShortcutBindings.ShortcutAction.EXPAND_NOTIFICATIONS -> {
            performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS); true
        }
        ShortcutBindings.ShortcutAction.TOGGLE_PIN -> {
            togglePin(); true
        }
        ShortcutBindings.ShortcutAction.OPEN_MUSIC -> {
            launchApp(null, sharedPreferences.getString("app_music", "")!!); true
        }
        ShortcutBindings.ShortcutAction.OPEN_BROWSER -> {
            launchApp(null, sharedPreferences.getString("app_browser", "")!!); true
        }
        ShortcutBindings.ShortcutAction.OPEN_ASSIST -> {
            launchApp(null, sharedPreferences.getString("app_assistant", "")!!); true
        }
        ShortcutBindings.ShortcutAction.OPEN_REC -> {
            launchApp(null, sharedPreferences.getString("app_rec", "")!!); true
        }
        ShortcutBindings.ShortcutAction.GO_HOME -> {
            startActivity(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ); true
        }
        ShortcutBindings.ShortcutAction.TOGGLE_KEYBOARD -> {
            toggleSoftKeyboard(); true
        }
        ShortcutBindings.ShortcutAction.SOFT_REBOOT -> {
            // Same gate as the fixed Alt+F12: the soft-reboot switch in
            // Advanced settings must be on even for a custom binding.
            if (sharedPreferences.getBoolean("enable_soft_reboot", false))
                DeviceUtils.softReboot()
            true
        }
        ShortcutBindings.ShortcutAction.WINDOW_PORTRAIT -> {
            resizeFirstTask("portrait")
        }
        ShortcutBindings.ShortcutAction.WINDOW_MAXIMIZE ->
            windowActionWithShift(event, "maximized")
        ShortcutBindings.ShortcutAction.WINDOW_TILED_LEFT ->
            windowActionWithShift(event, "tiled-left")
        ShortcutBindings.ShortcutAction.WINDOW_TILED_RIGHT ->
            windowActionWithShift(event, "tiled-right")
        ShortcutBindings.ShortcutAction.WINDOW_STANDARD ->
            windowActionWithShift(event, "standard")
        ShortcutBindings.ShortcutAction.NEW_INSTANCE -> {
            if (tasks.isNotEmpty())
                launchApp(null, tasks[0].packageName, newInstance = true)
            true
        }
        ShortcutBindings.ShortcutAction.SEND_DISPLAY_1 -> sendFocusedToDisplay(0)
        ShortcutBindings.ShortcutAction.SEND_DISPLAY_2 -> sendFocusedToDisplay(1)
        ShortcutBindings.ShortcutAction.SEND_DISPLAY_3 -> sendFocusedToDisplay(2)
        ShortcutBindings.ShortcutAction.SEND_DISPLAY_4 -> sendFocusedToDisplay(3)
    }

    /** Resize the first running task to a fixed mode (window actions). */
    private fun resizeFirstTask(mode: String): Boolean {
        if (tasks.isNotEmpty()) {
            val task = tasks[0]
            AppUtils.resizeTask(context, mode, task.id, dockHeight, task.displayId)
        }
        return true
    }

    /**
     * Window action with the fixed block's Shift variant: Shift turns the
     * resize into a new instance launched in that mode (same behavior as
     * Alt+arrow).
     */
    private fun windowActionWithShift(event: KeyEvent, mode: String): Boolean {
        if (tasks.isNotEmpty()) {
            val task = tasks[0]
            if (event.isShiftPressed)
                launchApp(mode, task.packageName, newInstance = true, rememberMode = false)
            else
                AppUtils.resizeTask(context, mode, task.id, dockHeight, task.displayId)
        }
        return true
    }

    /** Send the first running task to the display at [index] (Alt+Shift+1..4). */
    private fun sendFocusedToDisplay(index: Int): Boolean {
        val displays = DeviceUtils.getDisplays(this)
        if (tasks.isNotEmpty() && displays.size > index) {
            val task = tasks[0]
            launchApp(null, task.packageName, displayId = displays[index].displayId)
        }
        return true
    }

    // ---- F5: snap zones (drag a window near a display edge to tile it) ----
    //
    // The dock cannot intercept the system's own freeform drag, so the
    // watcher polls the focused task's bounds (the privileged getTaskBounds
    // mirror): changing bounds = a drag is happening, bounds stable for
    // ~400 ms = the drag ended (or the user is holding the window still —
    // snapping a held window into the shown preview is the accepted v1
    // trade-off, documented in REGISTRO). While dragging, the pure model
    // SnapZones classifies the window center against the display's usable
    // area and a non-touchable preview overlay shows where the window will
    // land; at rest with an active zone, resizeTask applies it.

    private var snapPreview: View? = null
    private var snapPreviewZone: SnapZones.SnapZone? = null
    private var snapPreviewDisplayId = Int.MIN_VALUE
    private var snapLastBounds: Rect? = null
    private var snapLastMoveAt = 0L
    private var snapDragging = false
    private var snapAppliedAt = 0L

    // The watcher used to poll every 200 ms forever, even with snap zones
    // off. Now it only runs while snap zones are on and a window has moved
    // in the last few seconds; window-bounds events wake it up again.
    private val snapHandler = Handler(Looper.getMainLooper())
    private var snapRunning = false

    private var lastSplitCheckAt = 0L

    /**
     * Windows changed size: if three or more apps share a native split,
     * save one snapshot of how One UI laid them out (see
     * SplitScreen.captureLayoutSnapshot). Throttled, off the main thread,
     * and only with Shizuku.
     */
    private fun checkForThreeAppSplit() {
        val now = SystemClock.uptimeMillis()
        if (now - lastSplitCheckAt < SPLIT_CHECK_EVERY_MS) return
        lastSplitCheckAt = now
        val wrapper = activityWrapperField?.takeIf { it.isAlive() } ?: return
        splitExecutor.execute {
            try {
                val split = wrapper.getRunningTasks(16).filter {
                    SplitScreen.windowingMode(it) == SplitScreen.MODE_MULTI_WINDOW
                }
                if (split.size < 3) return@execute
                val lines = split.joinToString("\n") {
                    "  #${it.taskId} ${it.topActivity?.packageName ?: it.baseActivity?.packageName} " +
                            "${wrapper.getTaskBounds(it.taskId)} stage ${SplitScreen.stageConfig(it) ?: "?"}"
                }
                SplitScreen.captureLayoutSnapshot(lines)
            } catch (_: Throwable) {
            }
        }
    }

    private fun startSnapWatcher() = wakeSnapWatcher()

    private fun wakeSnapWatcher() {
        if (snapRunning) return
        if (!sharedPreferences.getBoolean("enable_snap_zones", false)) return
        snapRunning = true
        snapLastMoveAt = SystemClock.elapsedRealtime()
        snapHandler.postDelayed({ snapTick() }, 120)
    }

    private fun snapTick() {
        val idle = SystemClock.elapsedRealtime() - snapLastMoveAt > SNAP_IDLE_MS && !snapDragging
        if (idle || !sharedPreferences.getBoolean("enable_snap_zones", false)) {
            snapRunning = false
            if (snapPreview != null) hideSnapPreview()
            return
        }
        snapHandler.postDelayed({ snapTick() }, 200)
        val wrapper = activityManagerWrapper
        if (!::tasks.isInitialized || !sharedPreferences.getBoolean(
                "enable_snap_zones", false
            ) || wrapper == null || tasks.isEmpty()
        ) {
            if (snapPreview != null) hideSnapPreview()
            snapDragging = false
            snapLastBounds = null
            return
        }
        val task = tasks[0]
        val bounds = wrapper.getTaskBounds(task.id)
        if (bounds == null || bounds.isEmpty) {
            snapDragging = false
            snapLastBounds = null
            if (snapPreview != null) hideSnapPreview()
            return
        }
        val now = SystemClock.elapsedRealtime()
        // Our own applied snap echoes back as a bounds change; ignore that
        // window so the watcher never re-snaps its own result.
        if (now - snapAppliedAt < 800) {
            snapLastBounds = Rect(bounds)
            return
        }
        if (snapLastBounds == null || bounds != snapLastBounds) {
            snapLastBounds = Rect(bounds)
            snapLastMoveAt = now
            snapDragging = true
        }
        if (!snapDragging) return
        if (now - snapLastMoveAt > 400) {
            // Bounds stable: the drag ended. An active zone applies now.
            snapDragging = false
            val zone = snapPreviewZone
            hideSnapPreview()
            if (zone != null) applySnap(task, zone)
        } else {
            updateSnapPreview(task, bounds)
        }
    }

    /**
     * Usable area of a display for tiling: below the status bar, above the
     * dock (the same computation the preset geometry uses), as absolute
     * coordinates ready for resizeTask. Null when the display list is not
     * ready (boot race, vanished display) — the caller just skips a tick.
     */
    private fun snapUsableArea(displayId: Int): Rect? {
        val displayBounds = DeviceUtils.getDisplayBounds(this, displayId)
        if (displayBounds.isEmpty) return null
        val statusBar = DeviceUtils.getStatusBarHeight(this)
        val navHeight = DeviceUtils.getNavBarHeight(this)
        val usableHeight = if (DeviceUtils.shouldApplyNavbarFix())
            displayBounds.height() - max(dockReservedPx(), navHeight) - statusBar
        else displayBounds.height() - dockReservedPx() - statusBar
        return Rect(
            displayBounds.left, displayBounds.top + statusBar,
            displayBounds.left + displayBounds.width(),
            displayBounds.top + statusBar + usableHeight
        )
    }

    private fun updateSnapPreview(task: AppTask, bounds: Rect) {
        val displayId = AppUtils.resolveDisplayId(this, task.displayId)
        val usable = snapUsableArea(displayId)
        if (usable == null) {
            if (snapPreview != null) hideSnapPreview()
            return
        }
        val threshold = Utils.dpToPx(
            this,
            sharedPreferences.getString("snap_zone_threshold", "24")!!.toIntOrNull() ?: 24
        )
        val zone = SnapZones.zoneFor(
            usable.width(), usable.height(),
            bounds.centerX() - usable.left, bounds.centerY() - usable.top,
            threshold
        )
        snapPreviewZone = zone
        if (zone == null) {
            if (snapPreview != null) hideSnapPreview()
            return
        }
        // The preview can only be drawn where the dock draws overlays: the
        // default display or its configured secondary. On any other display
        // the resize still applies — the preview is the only part skipped.
        if (displayId != Display.DEFAULT_DISPLAY &&
            displayId != DeviceUtils.getSecondaryDisplay(this)?.displayId
        ) {
            if (snapPreview != null) hideSnapPreview()
            return
        }
        val target = SnapZones.boundsFor(
            zone, usable.left, usable.top, usable.width(), usable.height()
        )
        showSnapPreview(
            displayId, Rect(target.left, target.top, target.right, target.bottom)
        )
    }

    /**
     * Apply the shown zone to the dragged task: percent-of-usable-area
     * bounds through the same Shizuku resize path as the window presets. A
     * failed resize is logged, never fatal; a successful one is muted for
     * 800 ms so the echo of our own resize is not read as a new drag.
     */
    private fun applySnap(task: AppTask, zone: SnapZones.SnapZone) {
        val displayId = AppUtils.resolveDisplayId(this, task.displayId)
        val usable = snapUsableArea(displayId) ?: return
        val snapRect = SnapZones.boundsFor(
            zone, usable.left, usable.top, usable.width(), usable.height()
        )
        try {
            activityManagerWrapper?.resizeTask(
                task.id, Rect(snapRect.left, snapRect.top, snapRect.right, snapRect.bottom)
            )
            snapAppliedAt = SystemClock.elapsedRealtime()
        } catch (e: Exception) {
            Log.e(packageName, "applySnap failed: $e")
        }
    }

    /**
     * Non-touchable, non-focusable overlay frame on the task's display
     * (window-context routing, fork.9 precedent). The frame is updated in
     * place as the zone changes and removed on drag end / idle.
     */
    private fun showSnapPreview(displayId: Int, rect: Rect) {
        if (snapPreview != null && snapPreviewDisplayId != displayId) hideSnapPreview()
        snapPreviewDisplayId = displayId
        val params = WindowManager.LayoutParams().apply {
            type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            format = PixelFormat.TRANSLUCENT
            flags = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
            gravity = Gravity.TOP or Gravity.START
            width = rect.width()
            height = rect.height()
            x = rect.left
            y = rect.top
        }
        val existing = snapPreview
        if (existing == null) {
            val preview = View(this)
            val background = AppCompatResources
                .getDrawable(this, R.drawable.round_rect)?.mutate()
            val colors = getMainColors(sharedPreferences, this)
            background?.setColorFilter(colors[0], PorterDuff.Mode.SRC_ATOP)
            background?.alpha = 90
            preview.background = background
            windowManager.addView(preview, params)
            snapPreview = preview
        } else {
            windowManager.updateViewLayout(existing, params)
        }
    }

    private fun hideSnapPreview() {
        snapPreview?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        snapPreview = null
        snapPreviewZone = null
        snapPreviewDisplayId = Int.MIN_VALUE
    }

    private fun toggleSoftKeyboard() {
        //TODO
        val kc = softKeyboardController
        val mode = kc.showMode
        if (mode == SHOW_MODE_AUTO || mode == SHOW_MODE_HIDDEN)
            kc.showMode = SHOW_MODE_IGNORE_HARD_KEYBOARD
        else
            kc.showMode = SHOW_MODE_HIDDEN
    }

    private fun togglePin() {
        if (isPinned) unpinDock() else pinDock()
    }

    private fun showDock() {
        prepareDockShow()
        animateAppsOrb(true)
        finishDockShow()
    }

    /**
     * Grow the window back from the pill to the full dock, with the dock
     * parked just below its resting place (out of sight); returns how far
     * below. Shared by [showDock] and the pill drag, where the finger then
     * moves the dock up.
     */
    private fun prepareDockShow(): Float {
        //User interaction wins over a pending screenshot restore (#266)
        screenshotRestorePending = false
        //Hack to hide the dock on the lockscreen at boot
        dock!!.isVisible = !keyguardManager.isKeyguardLocked
        dockHandle!!.visibility = View.GONE

        // Back to the full dock (collapsed, the window is only the pill),
        // with some headroom above it so the bounce is not clipped.
        val headroom = Utils.dpToPx(context, BOUNCE_HEADROOM_DP)
        applyDockWidth(update = false)
        dockLayoutParams.height = dockHeight + headroom
        dockLayoutParams.y = dockOffsetPx()
        dockLayoutParams.flags =
            dockLayoutParams.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        dock!!.setPadding(0, headroom, 0, 0)
        windowManager.updateViewLayout(dock, dockLayoutParams)

        dockHandler.removeCallbacksAndMessages(null)
        dockLayout.clearAnimation()
        dockLayout.animate().cancel()
        handleLine?.animate()?.cancel()
        val travel = (dockHeight + headroom).toFloat()
        dockLayout.translationY = travel
        dockLayout.visibility = View.VISIBLE
        updateRunningTasks()
        updateHandleLine()
        updateAppsOrb()
        return travel
    }

    /** Slide the dock (and apps button) from wherever they are to rest. */
    private fun finishDockShow() {
        updateHandleLine()
        dockLayout.animate().translationY(0f)
            .setDuration(SHOW_ANIM_MS)
            .setInterpolator(DecelerateInterpolator(SLIDE_DECELERATION))
            .withEndAction { settleDockWindow() }
            .start()
        appsOrb?.animate()?.translationY(0f)
            ?.setDuration(SHOW_ANIM_MS)
            ?.setInterpolator(DecelerateInterpolator(SLIDE_DECELERATION))
            ?.start()
        scheduleDockCollapse()
    }

    /** Back to the pill after a drag that did not go far enough. */
    private fun cancelDockShow() {
        val travel = pillDragTravel
        appsOrb?.animate()?.translationY(travel)?.setDuration(HIDE_ANIM_MS)
            ?.setInterpolator(DecelerateInterpolator())?.start()
        dockLayout.animate().translationY(travel)
            .setDuration(HIDE_ANIM_MS)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                dockLayout.visibility = View.GONE
                dockLayout.translationY = 0f
                dock?.setPadding(0, 0, 0, 0)
                applyCollapsedGeometry()
                updateHandleLine()
                updateAppsOrb()
                animatePillIn()
            }
            .start()
    }

    /** The pill rises into place from below the screen edge. */
    private fun animatePillIn() {
        val line = handleLine ?: return
        if (!line.isVisible) return
        line.animate().cancel()
        // From just below the screen edge: the window reaches down to it.
        line.translationY = (pillLiftPx() + pillThicknessPx()).toFloat()
        line.animate().translationY(0f)
            .setDuration(SHOW_ANIM_MS)
            .setInterpolator(DecelerateInterpolator(SLIDE_DECELERATION))
            .start()
    }

    /** Finger moved [dy] px up from the pill: start following once past slop. */
    private fun onPillDrag(dy: Float) {
        if (!pillDragging) {
            if (dy < pillThresholdPx) return
            pillDragging = true
            dock?.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            pillDragTravel = prepareDockShow()
        }
        val t = (pillDragTravel - dy).coerceIn(0f, pillDragTravel)
        dockLayout.translationY = t
        appsOrb?.translationY = t
    }

    /** Finger lifted: finish if it went far or fast enough, else back to the pill. */
    private fun endPillDrag(dy: Float, upVelocity: Float) {
        pillDragging = false
        val minFling = ViewConfiguration.get(context).scaledMinimumFlingVelocity * 2
        if (dy > pillDragTravel * PILL_DRAG_COMMIT || upVelocity > minFling) finishDockShow()
        else cancelDockShow()
    }

    /** After the show animation: drop the bounce headroom. */
    private fun settleDockWindow() {
        if (dock == null || !dockLayout.isVisible) return
        dock!!.setPadding(0, 0, 0, 0)
        if (dockLayoutParams.height != dockHeight) {
            dockLayoutParams.height = dockHeight
            try {
                windowManager.updateViewLayout(dock, dockLayoutParams)
            } catch (_: Exception) {
            }
        }
    }

    fun pinDock() {
        isPinned = true
        pinBtn.setImageResource(R.drawable.ic_pin)
        if (dockLayout.isGone)
            showDock()
        scheduleDockCollapse()
    }

    private fun unpinDock() {
        pinBtn.setImageResource(R.drawable.ic_unpin)
        isPinned = false
        if (dockLayout.isVisible)
            hideDock(500)
    }

    private fun hideDock(delay: Int) {
        //User interaction wins over a pending screenshot restore (#266)
        screenshotRestorePending = false
        dockHandler.removeCallbacksAndMessages(null)
        dockHandler.postDelayed({
            if (!isPinned) {
                dockLayout.animate().cancel()
                dockLayout.translationY = 0f
                settleDockWindow()
                animateAppsOrb(false)
                val animation = AnimationUtils.loadAnimation(context, R.anim.slide_down)
                animation.setAnimationListener(object : Animation.AnimationListener {
                    override fun onAnimationStart(p1: Animation) {}
                    override fun onAnimationEnd(p1: Animation) {
                        dockLayout.visibility = View.GONE
                        val activationMethod = "swipe"
                        if (activationMethod == "swipe") {
                            applyCollapsedGeometry()
                            updateHandleLine()
                            animatePillIn()
                        } else {
                            dock!!.visibility = View.GONE
                            dockHandle!!.visibility = View.VISIBLE
                        }
                        updateAppsOrb()
                                        if (sharedPreferences.getBoolean("first_hide", true))
                            showFirstDockHideDialog(activationMethod)
                    }

                    override fun onAnimationRepeat(p1: Animation) {}
                })
                dockLayout.startAnimation(animation)
            }
        }, delay.toLong())
    }

    private fun getDefaultLaunchMode(app: String?): String {
        if (app == null)
            return "standard"
        // Dynamic as the default applies to every app: a mode remembered
        // from an earlier "Open as" choice would otherwise replace it, which
        // is why taps still opened apps full screen over the one on screen.
        if (sharedPreferences.getString("launch_mode", "standard") == "dynamic")
            return if (AppUtils.isGame(packageManager, app) &&
                sharedPreferences.getBoolean("launch_games_fullscreen", true)
            ) "fullscreen" else "dynamic"
        val mode: String? = db.getLaunchMode(app)
        return if (sharedPreferences.getBoolean("remember_launch_mode", true) && mode != null)
            mode
        else if (AppUtils.isGame(
                packageManager,
                app
            ) && sharedPreferences.getBoolean("launch_games_fullscreen", true)
        )
            "fullscreen"
        else
            sharedPreferences.getString("launch_mode", "standard")!!
    }

    private fun launchApp(
        mode: String?,
        packageName: String?,
        intent: Intent? = null,
        app: App? = null,
        displayId: Int = Display.DEFAULT_DISPLAY,
        newInstance: Boolean = false,
        rememberMode: Boolean = true,
        allowSecondary: Boolean = true,
        boundsOverride: Rect? = null
    ) {
        var launchMode = mode
        if (launchMode == null)
            launchMode = getDefaultLaunchMode(packageName)
        else
            if (rememberMode && sharedPreferences.getBoolean(
                    "remember_launch_mode",
                    true
                ) && packageName != null
            )
                db.saveLaunchMode(packageName, launchMode)

        // Dynamic: split next to the app on screen (native, the tapped app
        // on the right); from a home screen it opens full screen.
        if (launchMode == "dynamic" && boundsOverride == null) {
            if (packageName != null && intent == null && !newInstance &&
                displayId == Display.DEFAULT_DISPLAY &&
                (app == null || app.userHandle == Process.myUserHandle())
            ) {
                if (appMenuVisible) hideAppMenu()
                launchIntoSplit(
                    packageName, app, null,
                    DropPlan.Split(displayId, Rect(), SnapZones.SnapZone.RIGHT_HALF),
                    pinnedShortcutOnly = false, quiet = true
                )
                return
            }
            launchMode = "fullscreen"
        }

        // F7: a remembered per-app geometry launches as the "custom"
        // mode; if the geometry is gone (old DB, cleared row) the standard
        // window is used instead of passing unusable bounds.
        var customBounds: Rect? = null
        if (boundsOverride != null) {
            // Drag-to-launch: one-off bounds from the drop point.
            launchMode = "custom"
            customBounds = boundsOverride
        } else if (launchMode == "custom" && packageName != null) {
            val saved = db.getWindowGeometry(packageName)
            if (saved != null && saved.width() > 0 && saved.height() > 0)
                customBounds = saved
            else
                launchMode = "standard"
        }

        val options = AppUtils.makeActivityOptions(
            context, launchMode, dockHeight, displayId, allowSecondary, customBounds
        )

        //Used only for work apps
        if (app != null && app.userHandle != Process.myUserHandle()) {
            try {
                launcherApps.startMainActivity(
                    app.componentName,
                    app.userHandle,
                    null,
                    options.toBundle()
                )
            } catch (e: Exception) {
                // The target display rejected the launch (a virtual display
                // apps are not allowed on, a display that disappeared in
                // between, freeform not supported there). Retry on the main
                // screen instead of taking the whole dock down with it (#263).
                try {
                    launcherApps.startMainActivity(
                        app.componentName,
                        app.userHandle,
                        null,
                        AppUtils.makeActivityOptions(
                            context, launchMode, dockHeight,
                            Display.DEFAULT_DISPLAY, allowSecondary = false
                        ).toBundle()
                    )
                    Toast.makeText(this, R.string.launched_on_main_display, Toast.LENGTH_LONG)
                        .show()
                } catch (e2: Exception) {
                    Toast.makeText(this, R.string.cannot_launch_on_display, Toast.LENGTH_LONG)
                        .show()
                }
            }
        } else {
            val launchIntent: Intent? = if (intent == null && packageName != null)
                packageManager.getLaunchIntentForPackage(packageName)
            else
                intent!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            if (launchIntent == null)
                return

            if (newInstance)
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_MULTIPLE_TASK or Intent.FLAG_ACTIVITY_NEW_TASK)

            try {
                context.startActivity(launchIntent, options.toBundle())
            } catch (e: Exception) {
                fallbackLaunch(launchIntent, launchMode)
            }
        }

        if (appMenuVisible)
            hideAppMenu()

        if (launchMode == "fullscreen" && sharedPreferences.getBoolean("auto_unpin", true)) {
            if (isPinned)
                unpinDock()
        } else {
            if (!isPinned && sharedPreferences.getBoolean("auto_pin", true))
                pinDock()
        }
        //Hack to ensure the launched app is already on the top of the stack
        dockHandler.postDelayed({ updateRunningTasks() }, Timers.RUNNING_TASKS_REFRESH_MS)

        if (quickSettingsPanelVisible)
            hideQuickSettingsPanel()
    }

    /**
     * Last-resort launch after the preferred display rejected it: without
     * this, one failed launch on a secondary/virtual display took the whole
     * dock down with an unhandled exception, and nothing happened at all on
     * every attempt afterwards (#263).
     */
    private fun fallbackLaunch(launchIntent: Intent, launchMode: String) {
        try {
            val options = AppUtils.makeActivityOptions(
                context, launchMode, dockHeight,
                Display.DEFAULT_DISPLAY, allowSecondary = false
            )
            context.startActivity(launchIntent, options.toBundle())
            Toast.makeText(this, R.string.launched_on_main_display, Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            // Not even a regular launch worked; launch without any options
            // so the app at least opens, if possible.
            try {
                context.startActivity(launchIntent)
                Toast.makeText(this, R.string.launched_on_main_display, Toast.LENGTH_LONG)
                    .show()
            } catch (e2: Exception) {
                Toast.makeText(this, R.string.cannot_launch_on_display, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun setOrientation() {
        dockLayoutParams.screenOrientation =
            if (sharedPreferences.getBoolean("lock_landscape", false))
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

        windowManager.updateViewLayout(dock, dockLayoutParams)
    }

    private fun toggleAppMenu() {
        if (appMenuVisible)
            hideAppMenu()
        else
            showAppMenu()
    }

    fun showAppMenu() {
        val layoutParams: WindowManager.LayoutParams?
        val displayId =
            if (preferSecondaryDisplay) DeviceUtils.getSecondaryDisplay(context)?.displayId
                ?: Display.DEFAULT_DISPLAY else Display.DEFAULT_DISPLAY
        val deviceWidth = DeviceUtils.getDisplayBounds(context, displayId).width()
        val deviceHeight = DeviceUtils.getDisplayBounds(context, displayId).height()
        val margins = Utils.dpToPx(context, 2)
        val statusBarHeight = DeviceUtils.getStatusBarHeight(context)
        val usableHeight = deviceHeight - dockReservedPx() - statusBarHeight - margins
        if (sharedPreferences.getBoolean("app_menu_fullscreen", false)) {
            layoutParams =
                Utils.makeWindowParams(
                    -1,
                    usableHeight + margins,
                    context,
                    preferSecondaryDisplay
                )
            layoutParams.y = dockReservedPx()
            if (sharedPreferences.getInt("dock_layout", -1) != 0) {
                val padding = Utils.dpToPx(context, 24)
                appMenu!!.setPadding(padding, padding, padding, padding)
                searchEntry.gravity = Gravity.CENTER
                searchLayout.gravity = Gravity.CENTER
                appsGv.layoutManager = GridLayoutManager(context, 10)
                favoritesGv.layoutManager = GridLayoutManager(context, 10)
            } else {
                appsGv.layoutManager = GridLayoutManager(context, 5)
                favoritesGv.layoutManager = GridLayoutManager(context, 5)
            }
            SurfaceStyle.clear(appMenu!!)
            appMenu!!.background = appMenuSolidShape()
        } else {
            val width = Utils.dpToPx(
                context,
                sharedPreferences.getString("app_menu_width", "650")!!.toInt()
            )
            val height = Utils.dpToPx(
                context,
                sharedPreferences.getString("app_menu_height", "540")!!.toInt()
            )
            layoutParams = Utils.makeWindowParams(
                width.coerceAtMost(deviceWidth - margins * 2), height.coerceAtMost(usableHeight),
                context, preferSecondaryDisplay
            )
            layoutParams.x = if (separateAppsButton() && appsOrb != null) appsOrbX else margins
            layoutParams.y = margins + dockReservedPx()
            appsGv.layoutManager = GridLayoutManager(
                context,
                sharedPreferences.getString("num_columns", "5")!!.toInt()
            )
            favoritesGv.layoutManager = GridLayoutManager(
                context,
                sharedPreferences.getString("num_columns", "5")!!.toInt()
            )
            val padding = Utils.dpToPx(context, 10)
            appMenu!!.setPadding(padding, padding, padding, padding)
            searchEntry.gravity = Gravity.START
            searchLayout.gravity = Gravity.START
            SurfaceStyle.clear(appMenu!!)
            appMenu!!.background = appMenuSolidShape()
        }
        layoutParams.flags = (WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH)
        val hAlign = if (sharedPreferences.getBoolean(
                "center_app_menu",
                false
            )
        ) Gravity.CENTER_HORIZONTAL else Gravity.START
        layoutParams.gravity = Gravity.BOTTOM or hAlign
        ColorUtils.applyMainColor(context, sharedPreferences, appMenu!!)
        ColorUtils.applyColor(appsSeparator, getMainColors(sharedPreferences, this)[4])

        //Load apps
        updateAppMenu()
        loadFavoriteApps()

        //Load user info
        val avatarIv = appMenu!!.findViewById<ImageView>(R.id.avatar_iv)
        val userNameTv = appMenu!!.findViewById<TextView>(R.id.user_name_tv)

        if (AppUtils.isSystemApp(context, packageName)) {
            val name = DeviceUtils.getUserName(context)
            if (name != null) userNameTv.text = name
            val icon = DeviceUtils.getUserIcon(context)
            if (icon != null) avatarIv.setImageBitmap(icon)
        } else {
            val name = sharedPreferences.getString("user_name", "")
            if (name!!.isNotEmpty()) userNameTv.text = name
            val iconUri = sharedPreferences.getString("user_icon_uri", "default")
            if (iconUri != "default") {
                val bitmap = Utils.getBitmapFromUri(context, Uri.parse(iconUri))
                val icon = Utils.getCircularBitmap(bitmap)
                if (icon != null)
                    avatarIv.setImageBitmap(icon)
            } else avatarIv.setImageResource(R.drawable.ic_user)
        }

        //Work around android showing the ime system ui bar
        val softwareKeyboard =
            context.resources.configuration.keyboard == Configuration.KEYBOARD_NOKEYS
        val tabletMode = sharedPreferences.getInt("dock_layout", -1) == 1
        // Optional override: force the soft IME on even when a physical
        // keyboard is attached (e.g. Bluetooth keyboard on a phone). Default
        // off preserves the auto behavior above.
        val forceSoftInput =
            sharedPreferences.getBoolean("show_software_keyboard_in_menu", false)

        searchEt.showSoftInputOnFocus = softwareKeyboard || tabletMode || forceSoftInput
        searchEt.requestFocus()

        windowManager.addView(appMenu, layoutParams)
        appMenuVisible = true
        // Blur hangs off the window, so the glass surface goes on after
        // the menu's window exists.
        if (SurfaceStyle.style(sharedPreferences) != SurfaceStyle.SOLID)
            applyAppMenuSurface()
    }

    fun hideAppMenu() {
        searchEt.setText("")
        // Reset filter
        val adapter = appsGv.adapter
        if (adapter is AppAdapter) {
            adapter.filter("")
        }
        windowManager.removeView(appMenu)
        appMenuVisible = false
        appMenu?.alpha = 1f
        scheduleDockCollapse()
    }

    private suspend fun fetchInstalledApps(): ArrayList<App> = withContext(Dispatchers.Default) {
        return@withContext AppUtils.getInstalledApps(context)
    }

    // The web search entry in the app menu used to hardcode google.com in two
    // places; both now resolve the query against the user's preferred engine.
    private fun performWebSearch() {
        val query = searchEt.text.toString()
        if (query.length < 2) return
        val url = when (sharedPreferences.getString("search_engine", "google")) {
            "duckduckgo" -> "https://duckduckgo.com/?q="
            "bing" -> "https://www.bing.com/search?q="
            else -> "https://www.google.com/search?q="
        } + URLEncoder.encode(query, "UTF-8")
        launchApp(null, null, Intent(Intent.ACTION_VIEW, url.toUri()))
    }

    private fun searchEngineLabel(): String {
        return when (sharedPreferences.getString("search_engine", "google")) {
            "duckduckgo" -> getString(R.string.on_duckduckgo)
            "bing" -> getString(R.string.on_bing)
            else -> getString(R.string.on_google)
        }
    }

    private fun updateAppMenu(recreateAdapter: Boolean = false) {
        CoroutineScope(Dispatchers.Default).launch {
            val hiddenApps = sharedPreferences.getStringSet(
                "hidden_apps_grid",
                setOf()
            )!!
            val apps = fetchInstalledApps().filterNot { hiddenApps.contains(it.packageName) }

            withContext(Dispatchers.Main) {
                val menuFullscreen = sharedPreferences.getBoolean("app_menu_fullscreen", false)
                val phoneLayout = sharedPreferences.getInt("dock_layout", -1) == 0
                val existingAdapter = appsGv.adapter
                if (existingAdapter is AppAdapter && !recreateAdapter) {
                    existingAdapter.updateApps(apps)
                } else {
                    appsGv.adapter = AppAdapter(
                        context, apps, this@DockService,
                        menuFullscreen && !phoneLayout, iconPackUtils
                    )
                }
            }
        }
    }

    /**
     * Resizes a running task to one of the launch modes (the Resize and
     * Snap entries of a running app's context menu).
     *
     * The bounds must be computed for the display the task actually lives
     * on: with apps on a secondary display (a USB-C monitor), tablet-screen
     * bounds produced windows larger than the monitor that could no longer
     * be used. A failed resize (binder hiccup, dead Shizuku, vanished task)
     * must never take the whole dock down.
     */
    /**
     * Remember the current window geometry of a running task for its app
     * (F7): the stored bounds become the app's per-app "custom" launch
     * mode that getDefaultLaunchMode picks up on the next launch. Bounds
     * come from the Shizuku getTaskBounds mirror of resizeTask — same
     * hidden API family, same degradation contract. A save that cannot
     * read the bounds toasts instead of failing silently.
     */
    private fun rememberWindowSize(app: DockApp) {
        val task = app.tasks.firstOrNull() ?: return
        val bounds = activityManagerWrapper?.getTaskBounds(task.id)
        if (bounds == null || bounds.width() <= 0 || bounds.height() <= 0) {
            Toast.makeText(this, R.string.window_size_unavailable, Toast.LENGTH_SHORT).show()
            return
        }
        db.saveWindowGeometry(app.packageName, bounds)
        Toast.makeText(this, R.string.window_size_remembered, Toast.LENGTH_SHORT).show()
    }

    /**
     * Builds the Resize submenu (F5 adds the Custom… dialog and the saved
     * presets of #209 below the fixed modes).
     */
    private fun getResizeActions(): ArrayList<Action> {
        val actions = ArrayList<Action>()
        actions.add(Action(R.drawable.ic_arrow_back, "", MenuCommand.BACK))
        actions.add(Action(R.drawable.ic_standard, getString(R.string.standard), MenuCommand.STANDARD))
        actions.add(Action(R.drawable.ic_maximized, getString(R.string.maximized), MenuCommand.MAXIMIZED))
        actions.add(Action(R.drawable.ic_portrait, getString(R.string.portrait), MenuCommand.PORTRAIT))
        actions.add(Action(R.drawable.ic_fullscreen, getString(R.string.fullscreen), MenuCommand.FULLSCREEN))
        actions.add(Action(R.drawable.ic_corners, getString(R.string.window_custom), MenuCommand.WINDOW_CUSTOM))
        for (preset in WindowPresets.list(this))
            actions.add(Action(
                R.drawable.ic_snap_top, preset,
                MenuCommand.WINDOW_PRESET, preset
            ))
        if (WindowPresets.list(this).isNotEmpty())
            actions.add(Action(
                R.drawable.ic_close, getString(R.string.window_presets_delete),
                MenuCommand.WINDOW_PRESET_DELETE
            ))
        return actions
    }

    /**
     * Apply a saved preset to a running task (F5): the stored percents
     * are resolved against the display the task actually lives on — same
     * per-display reasoning as resizeTask — and sent through the same
     * Shizuku resize path. A preset that vanished between building the
     * menu and the click is a no-op, not a crash.
     */
    private fun applyWindowPreset(app: DockApp, name: String?) {
        val task = app.tasks.firstOrNull() ?: return
        if (name == null) return
        val percents = WindowPresets.get(this, name) ?: return
        val displayId = AppUtils.resolveDisplayId(this, task.displayId)
        val displayBounds = DeviceUtils.getDisplayBounds(this, displayId)
        val statusBar = DeviceUtils.getStatusBarHeight(this)
        val navHeight = DeviceUtils.getNavBarHeight(this)
        val usableHeight = if (DeviceUtils.shouldApplyNavbarFix())
            displayBounds.height() - max(dockReservedPx(), navHeight) - statusBar
        else displayBounds.height() - dockReservedPx() - statusBar
        val bounds = WindowPresets.toBounds(
            displayBounds.left, displayBounds.width(),
            displayBounds.top + statusBar, usableHeight, percents
        )
        try {
            activityManagerWrapper?.resizeTask(task.id, bounds)
            Toast.makeText(this, R.string.window_preset_applied, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Log.e(packageName, "applyWindowPreset failed: $e")
        }
    }

    /**
     * Delete-presets submenu (F5): one entry per saved preset, tap to
     * remove it and stay in the submenu so several can be cleaned up in
     * one visit; Back returns to the Resize submenu (it is rebuilt, so
     * gone presets disappear from it).
     */
    private fun showDeletePresetsDialog(view: View) {
        val actions = ArrayList<Action>()
        actions.add(Action(R.drawable.ic_arrow_back, "", MenuCommand.BACK))
        for (preset in WindowPresets.list(this))
            actions.add(Action(
                R.drawable.ic_close, preset,
                MenuCommand.WINDOW_PRESET_DELETE, preset
            ))
        view.findViewById<ListView>(R.id.tasks_lv).adapter =
            AppActionsAdapter(context, actions)
    }

    /**
     * Custom window geometry dialog (F5, upstream #209): four sliders
     * (left/top/width/height as percents of the usable display) with a
     * live preview of the resulting bounds, Apply to resize the running
     * task, and Save as preset to store the named geometry for the
     * Resize submenu. The menu window closes before the dialog opens
     * (overlap over system windows otherwise).
     */
    private fun showCustomWindowDialog(view: View, app: DockApp) {
        val task = app.tasks.firstOrNull() ?: return
        windowManager.removeView(view)

        val displayId = AppUtils.resolveDisplayId(this, task.displayId)
        val displayBounds = DeviceUtils.getDisplayBounds(this, displayId)
        val dock = dockReservedPx()
        val statusBar = DeviceUtils.getStatusBarHeight(this)
        val navHeight = DeviceUtils.getNavBarHeight(this)
        val usableHeight = if (DeviceUtils.shouldApplyNavbarFix())
            displayBounds.height() - max(dock, navHeight) - statusBar
        else displayBounds.height() - dock - statusBar

        val dialogView = LayoutInflater.from(this)
            .inflate(R.layout.custom_window_dialog, null)
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.window_custom)
            .setView(dialogView)
            .setPositiveButton(R.string.window_save_preset, null)
            .setNegativeButton(android.R.string.cancel, null)
            .create()

        // Slider percent values; bounds are computed from them on every
        // change so the preview never drifts from what Apply will send.
        var leftPct = 10
        var topPct = 10
        var widthPct = 50
        var heightPct = 60

        fun currentBounds(): Rect {
            val w = displayBounds.width() * widthPct / 100
            val h = usableHeight * heightPct / 100
            val left = displayBounds.left + displayBounds.width() * leftPct / 100
            val top = displayBounds.top + statusBar + usableHeight * topPct / 100
            return Rect(left, top, left + w, top + h)
        }

        fun clampPct(which: Int, value: Int): Int {
            // width/height sliders depend on the position ones: clamp so
            // left+width and top+height never exceed 100%.
            val cap = if (which == 2) 100 - leftPct else if (which == 3) 100 - topPct else 100
            return value.coerceIn(0, cap)
        }

        fun updatePreview() {
            val b = currentBounds()
            dialogView.findViewById<TextView>(R.id.preview_tv).text =
                getString(R.string.window_custom_preview, b.width(), b.height(), b.left, b.top)
        }

        // Keep the pairings coherent when a position slider moves: the
        // width/height sliders re-clamp against the new cap.
        val seekBars = arrayOfNulls<SeekBar>(4)
        val leftSb = dialogView.findViewById<SeekBar>(R.id.left_sb)
        seekBars[0] = leftSb
        val topSb = dialogView.findViewById<SeekBar>(R.id.top_sb)
        seekBars[1] = topSb
        val widthSb = dialogView.findViewById<SeekBar>(R.id.width_sb)
        seekBars[2] = widthSb
        val heightSb = dialogView.findViewById<SeekBar>(R.id.height_sb)
        seekBars[3] = heightSb

        val listener = object : OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                when (seekBar) {
                    leftSb -> { leftPct = clampPct(0, progress) }
                    topSb -> { topPct = clampPct(1, progress) }
                    widthSb -> { widthPct = clampPct(2, progress) }
                    heightSb -> { heightPct = clampPct(3, progress) }
                }
                updatePreview()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) {}
            override fun onStopTrackingTouch(seekBar: SeekBar) {}
        }
        for (sb in seekBars) sb?.setOnSeekBarChangeListener(listener)

        dialogView.findViewById<Button>(R.id.apply_btn).setOnClickListener {
            activityManagerWrapper?.resizeTask(task.id, currentBounds())
        }

        // "Save as preset" stores the four percents (not the resolved
        // pixel bounds) under the name the user types: re-applied against
        // whichever display the task is on, so a preset survives screen
        // changes. A dialog-within-a-dialog is fine here — the preset
        // dialog closes the geometry one first.
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val nameEt = dialogView.findViewById<EditText>(R.id.preset_name_et)
            val name = nameEt.text.toString().trim()
            if (name.isEmpty()) {
                nameEt.error = getString(R.string.window_preset_name_empty)
                return@setOnClickListener
            }
            WindowPresets.save(this, name, leftPct, topPct, widthPct, heightPct)
            Toast.makeText(this, R.string.window_preset_saved, Toast.LENGTH_SHORT).show()
            dialog.dismiss()
        }
        updatePreview()
    }

    private fun resizeTask(app: DockApp, mode: String) {
        val task = app.tasks.firstOrNull() ?: return
        try {
            activityManagerWrapper?.resizeTask(
                task.id,
                AppUtils.makeLaunchBounds(
                    this, mode, dockHeight, AppUtils.resolveDisplayId(this, task.displayId)
                )
            )
        } catch (e: Exception) {
            Log.e(packageName, "resizeTask failed: $e")
        }
    }

    private fun closeTask(app: DockApp) {
        val task = app.tasks.firstOrNull() ?: return
        try {
            activityManagerWrapper?.removeTask(task.id)
        } catch (e: Exception) {
            Log.e(packageName, "removeTask failed: $e")
        }
    }

    /**
     * Force-stop a running app's process (upstream #123): stronger than
     * [closeTask], which only drops the task from recents. Uses the
     * ActivityManager wrapper (Shizuku) — the menu entry is gated on
     * hasShizukuPermission, the same privilege CLOSE needs; if the wrapper
     * is dead or the call throws, the user gets an "unavailable" toast
     * instead of a silent no-op (the Wi-Fi wrapper degradation pattern).
     */
    private fun forceStopApp(app: DockApp) {
        val stopped = activityManagerWrapper?.forceStop(app.packageName) == true
        Toast.makeText(
            context,
            if (stopped) R.string.force_stopped else R.string.force_stop_unavailable,
            Toast.LENGTH_SHORT
        ).show()
    }

    /**
     * Moves a running task to another display. Relaunching an app with a
     * different launch display reparents the existing task to the target
     * display (ActivityStarter reuses the found task and moves it to the
     * launch display's root task), so this needs no root, Shizuku or other
     * special privileges. Floating windows are re-placed with bounds
     * computed for the target display; fullscreen tasks stay fullscreen.
     * The per-app launch mode is not modified.
     */
    private fun sendTaskToDisplay(task: AppTask, displayId: Int) {
        // Work profile apps cannot be resolved through
        // getLaunchIntentForPackage; they can still be launched on the
        // target display through the app menu's "Launch in".
        if (packageManager.getLaunchIntentForPackage(task.packageName) == null) {
            Toast.makeText(context, R.string.cannot_move_task, Toast.LENGTH_LONG).show()
            return
        }
        val mode =
            if (task.windowingMode == WINDOWING_MODE_FREEFORM) "standard" else "fullscreen"
        launchApp(
            mode,
            task.packageName,
            displayId = displayId,
            allowSecondary = false,
            rememberMode = false
        )
        Toast.makeText(context, R.string.task_moved_to_display, Toast.LENGTH_SHORT).show()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showDockAppContextMenu(app: DockApp, anchor: View) {
        val view = LayoutInflater.from(context).inflate(R.layout.task_list, null)
        ColorUtils.applyMainColor(context, sharedPreferences, view)
        val layoutParams = Utils.makeWindowParams(-2, -2, context, preferSecondaryDisplay)
        view.setBackgroundResource(R.drawable.round_rect)
        ColorUtils.applyMainColor(context, sharedPreferences, view)
        layoutParams.gravity = Gravity.BOTTOM or Gravity.START
        layoutParams.flags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        layoutParams.y = Utils.dpToPx(context, 2) + dockReservedPx()
        val location = IntArray(2)
        anchor.getLocationOnScreen(location)
        layoutParams.x = location[0]
        view.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE)
                windowManager.removeView(view)

            false
        }
        val actionsLv = view.findViewById<ListView>(R.id.tasks_lv)
        actionsLv.adapter = AppActionsAdapter(context, getDockAppActions(app))
        actionsLv.setOnItemClickListener { adapterView, _, position, _ ->
            if (adapterView.getItemAtPosition(position) is Action) {
                val action = adapterView.getItemAtPosition(position) as Action
                if (action.command == MenuCommand.PIN || action.command == MenuCommand.UNPIN) {
                    if (AppUtils.isPinned(context, app, AppUtils.DOCK_PINNED_LIST))
                        AppUtils.unpinApp(
                            context,
                            app.packageName,
                            AppUtils.DOCK_PINNED_LIST
                        ) else
                        AppUtils.pinApp(context, app, AppUtils.DOCK_PINNED_LIST)
                    loadPinnedApps()
                    if (isPinned)
                        updateRunningTasks()
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.LEFT) {
                    AppUtils.moveApp(this, app, AppUtils.DOCK_PINNED_LIST, 0)
                    loadPinnedApps()
                    updateRunningTasks()
                } else if (action.command == MenuCommand.RIGHT) {
                    AppUtils.moveApp(this, app, AppUtils.DOCK_PINNED_LIST, 1)
                    loadPinnedApps()
                    updateRunningTasks()
                } else if (action.command == MenuCommand.MOVE) {
                    val actions = ArrayList<Action>()
                    actions.add(Action(R.drawable.ic_arrow_back, "", MenuCommand.BACK))
                    actions.add(Action(R.drawable.ic_arrow_back, getString(R.string.left), MenuCommand.LEFT))
                    actions.add(Action(R.drawable.ic_arrow_right, getString(R.string.right), MenuCommand.RIGHT))
                    actionsLv.adapter = AppActionsAdapter(context, actions)
                } else if (action.command == MenuCommand.RESIZE) {
                    actionsLv.adapter = AppActionsAdapter(context, getResizeActions())
                } else if (action.command == MenuCommand.SNAP) {
                    val actions = ArrayList<Action>()
                    actions.add(Action(R.drawable.ic_arrow_back, "", MenuCommand.BACK))
                    actions.add(Action(R.drawable.ic_snap_top, getString(R.string.top), MenuCommand.TOP))
                    actions.add(Action(R.drawable.ic_snap_bottom, getString(R.string.bottom), MenuCommand.BOTTOM))
                    actions.add(Action(R.drawable.ic_snap_left, getString(R.string.left), MenuCommand.LEFT))
                    actions.add(Action(R.drawable.ic_snap_right, getString(R.string.right), MenuCommand.RIGHT))
                    actionsLv.adapter = AppActionsAdapter(context, actions)
                } else if (action.command == MenuCommand.SEND_TO_DISPLAY) {
                    val task = app.tasks.firstOrNull()
                    if (task != null && task.id != -1) {
                        // Only offer the screens the task is not already on.
                        val currentDisplay =
                            AppUtils.resolveDisplayId(context, task.displayId)
                        val targets = DeviceUtils.getDisplays(this)
                            .filter { it.displayId != currentDisplay }
                        if (targets.isNotEmpty())
                            actionsLv.adapter = DisplaysAdapter(context, targets.toTypedArray())
                    }
                } else if (action.command == MenuCommand.STANDARD) {
                    resizeTask(app, "standard")
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.MAXIMIZED) {
                    resizeTask(app, "maximized")
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.PORTRAIT) {
                    resizeTask(app, "portrait")
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.FULLSCREEN) {
                    resizeTask(app, "fullscreen")
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.SAVE_WINDOW_SIZE) {
                    rememberWindowSize(app)
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.WINDOW_CUSTOM) {
                    showCustomWindowDialog(view, app)
                } else if (action.command == MenuCommand.WINDOW_PRESET) {
                    applyWindowPreset(app, action.payload)
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.WINDOW_PRESET_DELETE) {
                    // No payload: the "Delete presets…" entry opens the
                    // deletion submenu; with one it deletes that preset
                    // and stays there for more deletions.
                    if (action.payload == null)
                        showDeletePresetsDialog(view)
                    else {
                        WindowPresets.delete(this, action.payload)
                        Toast.makeText(this, R.string.window_preset_deleted, Toast.LENGTH_SHORT).show()
                        showDeletePresetsDialog(view)
                    }
                } else if (action.command == MenuCommand.TOP) {
                    resizeTask(app, "tiled-top")
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.BOTTOM) {
                    resizeTask(app, "tiled-bottom")
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.CLOSE) {
                    closeTask(app)
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.FORCE_STOP) {
                    forceStopApp(app)
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.BACK) {
                    actionsLv.adapter = AppActionsAdapter(context, getDockAppActions(app))
                }
            } else if (adapterView.getItemAtPosition(position) is Display) {
                val display = adapterView.getItemAtPosition(position) as Display
                windowManager.removeView(view)
                val task = app.tasks.firstOrNull()
                if (task != null && task.id != -1)
                    sendTaskToDisplay(task, display.displayId)
            }
        }
        windowManager.addView(view, layoutParams)
        dockAppContextMenu = view
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showAppContextMenu(app: App, anchor: View) {
        val view = LayoutInflater.from(context).inflate(R.layout.task_list, null)
        val layoutParams = Utils.makeWindowParams(-2, -2, context, preferSecondaryDisplay)
        ColorUtils.applyMainColor(context, sharedPreferences, view)
        layoutParams.gravity = Gravity.START or Gravity.TOP
        layoutParams.flags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        val location = IntArray(2)
        anchor.getLocationOnScreen(location)
        layoutParams.x = location[0]
        layoutParams.y = location[1] + Utils.dpToPx(context, anchor.measuredHeight / 2)
        view.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE)
                windowManager.removeView(view)

            false
        }
        val actionsLv = view.findViewById<ListView>(R.id.tasks_lv)
        actionsLv.adapter = AppActionsAdapter(context, getAppActions(app))
        actionsLv.setOnItemClickListener { adapterView, _, position, _ ->
            if (adapterView.getItemAtPosition(position) is Action) {
                val action = adapterView.getItemAtPosition(position) as Action
                if (action.command == MenuCommand.MANAGE) {
                    val actions = ArrayList<Action>()
                    actions.add(Action(R.drawable.ic_arrow_back, "", MenuCommand.BACK))
                    actions.add(Action(R.drawable.ic_info, getString(R.string.app_info), MenuCommand.APP_INFO))
                    if (sharedPreferences.getBoolean("enable_app_hiding_grid", false))
                        actions.add(
                            Action(
                                R.drawable.ic_hide,
                                getString(R.string.hide)
                            )
                        )
                    if (!AppUtils.isSystemApp(
                            context,
                            app.packageName
                        ) || sharedPreferences.getBoolean("allow_sysapp_uninstall", false)
                    ) actions.add(Action(R.drawable.ic_uninstall, getString(R.string.uninstall), MenuCommand.UNINSTALL))
                    if (sharedPreferences.getBoolean("allow_app_freeze", false))
                        actions.add(
                            Action(
                                R.drawable.ic_freeze,
                                getString(R.string.freeze)
                            )
                        )
                    actionsLv.adapter = AppActionsAdapter(context, actions)
                } else if (action.command == MenuCommand.SHORTCUTS) {
                    // The shortcut list itself: tapping a shortcut launches
                    // it (the ShortcutInfo branch below). The list is shown
                    // through AppShortcutAdapter.
                    actionsLv.adapter = AppShortcutAdapter(
                        context,
                        DeepShortcutManager.getShortcuts(app.packageName, context)!!
                    )
                } else if (action.command == MenuCommand.PIN_SHORTCUT_TO_DOCK) {
                    // The "add to dock" submenu for deep shortcuts: pin the
                    // shortcut itself (not the app) to the dock pin list.
                    val shortcuts = DeepShortcutManager.getShortcuts(app.packageName, context)!!
                    val actions = ArrayList<Action>()
                    actions.add(Action(R.drawable.ic_arrow_back, "", MenuCommand.BACK))
                    appShortcutsPinning.clear()
                    for (shortcut in shortcuts) {
                        if (!AppUtils.isShortcutPinned(context, shortcut, AppUtils.DOCK_PINNED_LIST)) {
                            val label = (shortcut.shortLabel ?: shortcut.id).toString()
                            actions.add(Action(R.drawable.ic_pin, label, MenuCommand.PIN_SHORTCUT))
                            appShortcutsPinning.add(label)
                        }
                    }
                    actionsLv.adapter = AppActionsAdapter(context, actions)
                } else if (action.command == MenuCommand.PIN_SHORTCUT && action.text in appShortcutsPinning) {
                    // A shortcut entry inside the pin-shortcut submenu: the
                    // icon + label pair is only used there, so pin it now.
                    val shortcuts = DeepShortcutManager.getShortcuts(app.packageName, context)!!
                    val shortcut = shortcuts.firstOrNull {
                        (it.shortLabel ?: it.id).toString() == action.text
                    }
                    if (shortcut != null) {
                        AppUtils.pinShortcut(context, shortcut, AppUtils.DOCK_PINNED_LIST)
                        loadPinnedApps()
                        updateRunningTasks()
                        windowManager.removeView(view)
                        if (appMenuVisible) hideAppMenu()
                    }
                } else if (action.command == MenuCommand.BACK) {
                    actionsLv.adapter = AppActionsAdapter(context, getAppActions(app))
                } else if (action.command == MenuCommand.OPEN_AS) {
                    val actions = ArrayList<Action>()
                    actions.add(Action(R.drawable.ic_arrow_back, "", MenuCommand.BACK))
                    actions.add(Action(R.drawable.ic_standard, getString(R.string.standard), MenuCommand.STANDARD))
                    actions.add(Action(R.drawable.ic_maximized, getString(R.string.maximized), MenuCommand.MAXIMIZED))
                    actions.add(Action(R.drawable.ic_portrait, getString(R.string.portrait), MenuCommand.PORTRAIT))
                    actions.add(Action(R.drawable.ic_fullscreen, getString(R.string.fullscreen), MenuCommand.FULLSCREEN))
                    actionsLv.adapter = AppActionsAdapter(context, actions)
                } else if (action.command == MenuCommand.ADD_TO) {
                    val actions = ArrayList<Action>()
                    actions.add(Action(R.drawable.ic_arrow_back, "", MenuCommand.BACK))
                    actions.addAll(getPinActions(app))
                    actionsLv.adapter = AppActionsAdapter(context, actions)
                } else if (action.command == MenuCommand.LAUNCH_IN) {
                    actionsLv.adapter = DisplaysAdapter(context, DeviceUtils.getDisplays(this))
                } else if (action.command == MenuCommand.APP_INFO) {
                    launchApp(
                        null, null, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData("package:${app.packageName}".toUri())
                    )
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.HIDE) {
                    val savedApps = sharedPreferences.getStringSet(
                        "hidden_apps_grid",
                        setOf()
                    )!!
                    val hiddenApps = mutableSetOf<String>()
                    hiddenApps.addAll(savedApps)
                    hiddenApps.add(app.packageName)

                    sharedPreferences.edit {
                        putStringSet("hidden_apps_grid", hiddenApps)
                    }

                    if (AppUtils.isPinned(this, app, AppUtils.PINNED_LIST))
                        AppUtils.unpinApp(this, app.packageName, AppUtils.PINNED_LIST)
                    if (AppUtils.isPinned(this, app, AppUtils.DOCK_PINNED_LIST))
                        AppUtils.unpinApp(this, app.packageName, AppUtils.DOCK_PINNED_LIST)
                    if (AppUtils.isPinned(this, app, AppUtils.DESKTOP_LIST))
                        AppUtils.unpinApp(this, app.packageName, AppUtils.DESKTOP_LIST)
                    updateAppMenu()
                    loadFavoriteApps()
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.UNINSTALL) {
                    AppUtils.uninstallApp(this, app.packageName)
                    if (appMenuVisible)
                        hideAppMenu()
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.FREEZE) {
                    val status = DeviceUtils.runAsRoot("pm disable ${app.packageName}")
                    if (status != "error") Toast.makeText(
                        context,
                        R.string.app_frozen,
                        Toast.LENGTH_SHORT
                    ).show() else Toast.makeText(
                        context,
                        R.string.something_wrong,
                        Toast.LENGTH_SHORT
                    ).show()
                    windowManager.removeView(view)
                    if (appMenuVisible) hideAppMenu()
                } else if (action.command == MenuCommand.FAVORITES) {
                    AppUtils.pinApp(context, app, AppUtils.PINNED_LIST)
                    windowManager.removeView(view)
                    loadFavoriteApps()
                } else if (action.command == MenuCommand.REMOVE_FAVORITE) {
                    AppUtils.unpinApp(context, app.packageName, AppUtils.PINNED_LIST)
                    windowManager.removeView(view)
                    loadFavoriteApps()
                } else if (action.command == MenuCommand.DESKTOP) {
                    AppUtils.pinApp(context, app, AppUtils.DESKTOP_LIST)
                    sendBroadcast(
                        Intent(DOCK_SERVICE_ACTION)
                            .setPackage(packageName)
                            .putExtra("action", DESKTOP_APP_PINNED)
                    )
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.DOCK) {
                    AppUtils.pinApp(context, app, AppUtils.DOCK_PINNED_LIST)
                    loadPinnedApps()
                    updateRunningTasks()
                    windowManager.removeView(view)
                } else if (action.command == MenuCommand.STANDARD) {
                    windowManager.removeView(view)
                    launchApp("standard", app.packageName, null, app, newInstance = true)
                } else if (action.command == MenuCommand.MAXIMIZED) {
                    windowManager.removeView(view)
                    launchApp("maximized", app.packageName, null, app, newInstance = true)
                } else if (action.command == MenuCommand.PORTRAIT) {
                    windowManager.removeView(view)
                    launchApp("portrait", app.packageName, null, app, newInstance = true)
                } else if (action.command == MenuCommand.FULLSCREEN) {
                    windowManager.removeView(view)
                    launchApp("fullscreen", app.packageName, null, app, newInstance = true)
                }
            } else if (adapterView.getItemAtPosition(position) is ShortcutInfo) {
                val shortcut = adapterView.getItemAtPosition(position) as ShortcutInfo
                windowManager.removeView(view)
                DeepShortcutManager.startShortcut(shortcut, context)
            } else if (adapterView.getItemAtPosition(position) is Display) {
                val display = adapterView.getItemAtPosition(position) as Display
                windowManager.removeView(view)
                launchApp(
                    null,
                    app.packageName,
                    null,
                    app,
                    display.displayId,
                    sharedPreferences.getBoolean("launch_new_instance_secondary", true),
                    // An explicit display choice must not be overridden by
                    // "prefer secondary displays", otherwise picking the
                    // main screen still sends the app to the monitor.
                    allowSecondary = false
                )
            }
        }
        windowManager.addView(view, layoutParams)
        appContextMenu = view
    }

    override fun onSharedPreferenceChanged(p1: SharedPreferences, preference: String?) {
        if (preference == null)
            return
        // Any setting may change the apps button's look (theme, surface,
        // blur, colours): restyle it on its next update.
        orbStyleKey = null
        if (preference.startsWith("theme"))
            applyTheme()
        else if (preference == "menu_icon_uri")
            updateMenuIcon()
        else if (preference.startsWith("icon_")) {
            val iconPack = sharedPreferences.getString("icon_pack", "")!!
            iconPackUtils = if (iconPack.isNotEmpty()) {
                IconPackUtils(this)
            } else
                null

            updateRunningTasks(true)
            updateAppMenu(true)
            loadFavoriteApps()
        } else if (preference == "tint_indicators") {
            updateRunningTasks(true)
        } else if (preference == "lock_landscape")
            setOrientation()
        else if (preference == "center_running_apps") {
            placeRunningApps()
            updateRunningTasks()
        } else if (preference == "dock_activation_area")
            updateDockTrigger()
        else if (preference.startsWith("enable_corner_"))
            updateCorners()
        else if (preference.startsWith("enable_nav_")) {
            updateNavigationBar()
        } else if (preference.startsWith("enable_qs_")) {
            updateQuickSettings()
        } else if (preference == "round_dock")
            updateDockShape()
        else if (preference.startsWith("max_running_apps")) {
            maxApps = sharedPreferences.getString("max_running_apps", "10")!!.toInt()
            maxAppsLandscape =
                sharedPreferences.getString("max_running_apps_landscape", "10")!!.toInt()
            updateRunningTasks()
        } else if (preference == "activation_method") {
            updateActivationMethod()
        } else if (preference == "handle_opacity")
            dockHandle!!.alpha = sharedPreferences.getString("handle_opacity", "0.5")!!.toFloat()
        else if (preference == "dock_height") {
            updateDockHeight()
            // The tab shape's flare depends on the dock's height.
            updateDockShape()
            applyDockWidth()
            updateAppsOrb()
        }
        else if (DockLooks.baseOf(preference) == "dock_width") {
            if (!dockResizing) applyDockWidth()
        } else if (preference == "dock_edge_resize")
            updateDockGestureExclusion()
        else if (preference == "auto_collapse_delay")
            scheduleDockCollapse()
        else if (preference.startsWith("surface_")) {
            applyTheme()
            updateAppsOrb()
        }
        else if (preference == "dock_shape" || preference == "corner_radius") {
            updateDockShape()
            applyTheme()
            updateAppsOrb()
        } else if (DockLooks.baseOf(preference) == "dock_bottom_offset") {
            applyDockOffset()
            updateAppsOrb()
        } else if (preference == "separate_apps_button") {
            updateNavigationBar()
            applyDockWidth()
            updateAppsOrb()
        } else if (preference == "enable_snap_zones") {
            wakeSnapWatcher()
        } else if (preference == "show_handle_line" || preference.startsWith("pill_")) {
            if (isCollapsedToStrip()) applyCollapsedGeometry() else layoutPill()
            updateHandleLine()
            }
        else if (preference == "handle_position")
            updateHandlePosition()
        else if (preference.startsWith("show_battery_level"))
            updateBatteryBtn()
        else if (preference == "dock_background_alpha")
            applyDockAlpha()
        else if (preference == "override_dock_background_alpha")
            updateDockBackgroundColor()
        else if (preference == "dock_display_placement") {
            preferSecondaryDisplay = sharedPreferences.getString("dock_display_placement", "primary") == "external"
            if (DeviceUtils.getDisplays(this).size > 1)
                restartUI()
        }
    }

    private fun updateDockTrigger() {
        if (!isPinned && ::dockLayout.isInitialized && dockLayout.isGone) applyCollapsedGeometry()
    }

    private fun updateActivationMethod() {
        if (!isPinned) {
            val method = "swipe"
            if (method == "swipe") {
                dockHandle!!.visibility = View.GONE
                updateDockTrigger()
                dock!!.visibility = View.VISIBLE
            } else {
                dock!!.visibility = View.GONE
                dockHandle!!.visibility = View.VISIBLE
            }
        }
    }

    private fun updateDockHeight() {
        dockHeight =
            Utils.dpToPx(context, sharedPreferences.getString("dock_height", "56")!!.toInt())
        if (isPinned) {
            dockLayoutParams.height = dockHeight
            windowManager.updateViewLayout(dock, dockLayoutParams)
        }
    }

    private fun placeRunningApps() {
        val layoutParams = RelativeLayout.LayoutParams(
            RelativeLayout.LayoutParams.MATCH_PARENT,
            RelativeLayout.LayoutParams.WRAP_CONTENT
        )
        if (sharedPreferences.getBoolean("center_running_apps", true)) {
            layoutParams.addRule(RelativeLayout.CENTER_IN_PARENT)
        } else {
            layoutParams.addRule(RelativeLayout.END_OF, R.id.nav_panel)
            layoutParams.addRule(RelativeLayout.START_OF, R.id.system_tray)
        }
        tasksGv.layoutParams = layoutParams
    }

    private fun loadPinnedApps() {
        pinnedApps = AppUtils.getPinnedApps(context, AppUtils.DOCK_PINNED_LIST)
    }

    private fun updateRunningTasks(recreateAdapter: Boolean = false) {
        if (!::dockLayout.isInitialized || !::tasksGv.isInitialized) return
        if (dockLayout.isGone && !recreateAdapter) {
            runningTasksStale = true
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastUpdate < 500 && !recreateAdapter && !runningTasksStale) {
            runningTasksHandler.removeCallbacks(deferredRunningTasks)
            runningTasksHandler.postDelayed(deferredRunningTasks, 500 - (now - lastUpdate))
            return
        }
        runningTasksHandler.removeCallbacks(deferredRunningTasks)
        runningTasksStale = false
        lastUpdate = now

        val apps = ArrayList<DockApp>()
        if (::pinnedApps.isInitialized)
            pinnedApps.forEach { pinnedApp ->
                apps.add(DockApp(pinnedApp.name, pinnedApp.packageName, pinnedApp.icon))
            }

        val gridSize = Utils.dpToPx(context, 52)

        val nApps =
            if (orientation == Configuration.ORIENTATION_PORTRAIT) maxApps else maxAppsLandscape
        // A limit of 0 means "no limit". The platform clamps
        // ActivityManager.getRunningTasks(0) to a single task, so users who
        // set the running-apps count to 0 saw the strip capped at one app
        // (#250). Pass a high cap instead; getRecentTasks skips its limit
        // the same way.
        val maxTasks = if (nApps > 0) nApps else MAX_RUNNING_TASKS
        if (systemApp || (DeviceUtils.hasShizukuPermission() && activityManagerWrapper?.isAlive() == true)) {
            tasks = try {
                AppUtils.getRunningTasks(
                    activityManager,
                    if (systemApp) null else activityManagerWrapper,
                    packageManager,
                    maxTasks
                )
            } catch (t: Throwable) {
                // A framework whose task info no longer matches what the
                // list expects must not take the dock down: log it once
                // and use the usage-stats list instead.
                if (!runningTasksFailed) CrashLog.log("RunningTasks", t)
                runningTasksFailed = true
                AppUtils.getRecentTasks(context, maxTasks)
            }
            for (j in 1..tasks.size) {
                val task = tasks[tasks.size - j]
                val index = AppUtils.containsTask(apps, task)
                if (index != -1)
                    apps[index].addTask(task)
                else
                    apps.add(DockApp(task))
            }
        } else {
            tasks = AppUtils.getRecentTasks(context, maxTasks)
            tasks.reversed().forEach { task ->
                val index = AppUtils.containsTask(apps, task)
                if (index == -1)
                    apps.add(DockApp(task))
            }
        }

        val stripWidth = gridSize * apps.size
        if (tasksGv.layoutParams.width != stripWidth) {
            tasksGv.layoutParams.width = stripWidth
            tasksGv.requestLayout()
        }
        val adapter = tasksGv.adapter
        if (adapter is DockAppAdapter && !recreateAdapter)
            adapter.updateApps(apps)
        else
            tasksGv.adapter = DockAppAdapter(context, apps, this, iconPackUtils)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)

        // Everything this update touches is born in createViews(), which runs
        // from onServiceConnected(). Until then, a configuration change —
        // easy to hit when an external display is connected while the
        // service is still starting — crashed the service on the lateinit
        // properties (#270). createViews() builds from the current
        // configuration, so nothing is lost by skipping the update here.
        if (!::context.isInitialized) return

        // Folded / unfolded / landscape: each has its own look.
        applyLook(newConfig)
        orientation = newConfig.orientation
        orientationValue =
            if (orientation == Configuration.ORIENTATION_PORTRAIT) "" else "_landscape"
        updateRunningTasks()
        updateNavigationBar()
        updateQuickSettings()
        updateBatteryBtn()
        // The width is a percent of the display width, which rotation
        // changes.
        applyDockWidth()
        layoutPill()
        updateAppsOrb()
        if (appMenuVisible)
            hideAppMenu()
    }

    private var dockBasePaddingStart = -1
    private var dockBasePaddingEnd = -1

    private fun updateDockShape() {
        val shape = SurfaceStyle.dockShape(sharedPreferences)
        val corner = SurfaceStyle.cornerRadiusPx(context, sharedPreferences)
        SurfaceStyle.clear(dockLayout)
        dockLayout.background = SurfaceStyle.solidShape(shape, corner, dockHeight)
        // The tab's flared corners take room on each side: keep the dock's
        // content inside the body.
        if (dockBasePaddingStart < 0) {
            dockBasePaddingStart = dockLayout.paddingStart
            dockBasePaddingEnd = dockLayout.paddingEnd
        }
        val flare = if (shape == SurfaceStyle.SHAPE_TAB)
            SurfaceStyle.tabFlarePx(corner, dockHeight) else 0
        dockLayout.setPaddingRelative(
            dockBasePaddingStart + flare, dockLayout.paddingTop,
            dockBasePaddingEnd + flare, dockLayout.paddingBottom
        )
        updateDockBackgroundColor()
    }

    private fun updateNavigationBar() {
        appsBtn.visibility =
            if (sharedPreferences.getBoolean(
                    "enable_nav_apps$orientationValue",
                    true
                ) && !separateAppsButton()
            ) View.VISIBLE else View.GONE
        backBtn.visibility =
            if (sharedPreferences.getBoolean(
                    "enable_nav_back$orientationValue",
                    true
                )
            ) View.VISIBLE else View.GONE
        homeBtn.visibility =
            if (sharedPreferences.getBoolean(
                    "enable_nav_home$orientationValue",
                    true
                )
            ) View.VISIBLE else View.GONE
        recentBtn.visibility = if (sharedPreferences.getBoolean(
                "enable_nav_recents$orientationValue",
                true
            )
        ) View.VISIBLE else View.GONE
        assistBtn.visibility = if (sharedPreferences.getBoolean(
                "enable_nav_assist$orientationValue",
                false
            )
        ) View.VISIBLE else View.GONE
    }

    private fun updateQuickSettings() {
        val notifEnabled = sharedPreferences.getBoolean("enable_qs_notif$orientationValue", true)
        notificationBtn.isVisible = notifEnabled

        val bluetoothEnabled =
            sharedPreferences.getBoolean("enable_qs_bluetooth$orientationValue", false)
        bluetoothBtn.isVisible = bluetoothEnabled

        val batteryEnabled =
            sharedPreferences.getBoolean("enable_qs_battery$orientationValue", false)
        batteryBtn.isVisible = batteryEnabled

        val wifiEnabled = sharedPreferences.getBoolean("enable_qs_wifi$orientationValue", true)
        wifiBtn.isVisible = wifiEnabled

        pinBtn.isVisible = sharedPreferences.getBoolean("enable_qs_pin$orientationValue", true)

        val volumeEnabled = sharedPreferences.getBoolean("enable_qs_vol$orientationValue", true)
        volumeBtn.isVisible = volumeEnabled

        dateTv.isVisible = sharedPreferences.getBoolean("enable_qs_date$orientationValue", true)

        val statusEnabled = bluetoothEnabled || batteryEnabled || wifiEnabled || volumeEnabled
        statusArea.isVisible = notifEnabled || statusEnabled
        statusArea.setPadding(if (statusEnabled) Utils.dpToPx(context, 4) else 0)
    }

    private fun launchAssistant() {
        val assistant = sharedPreferences.getString("app_assistant", "")
        if (assistant!!.isNotEmpty()) launchApp(null, assistant) else {
            try {
                startActivity(Intent(Intent.ACTION_ASSIST).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: ActivityNotFoundException) {
            }
        }
    }

    private fun openBluetoothSettings() {
        launchApp(
            null, null,
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        )
    }

    private fun openWiFiSettings() {
        launchApp(
            null, null,
            Intent(Settings.ACTION_WIFI_SETTINGS)
        )
    }

    private fun showSystemWiFiPanel() {
        startActivity(Intent(Settings.Panel.ACTION_WIFI).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // Own Wi-Fi networks panel (B2): the quick settings Wi-Fi tile opened the
    // system panel even when the Shizuku wrapper was alive. With the wrapper
    // the dock scans and lists the networks itself; tapping one opens the
    // system connect flow for credentials (a third-party app cannot complete
    // the WPA handshake). Falls back to the system panel without Shizuku.
    @SuppressLint("MissingPermission")
    private fun showWiFiNetworksPanel() {
        if (wifiManagerWrapper == null || wifiManagerWrapper?.isAlive() != true) {
            showSystemWiFiPanel()
            return
        }
        try {
            wifiManagerWrapper!!.startScan()
            val results = wifiManagerWrapper!!.getScanResults()
                .sortedByDescending { it.level }
                .distinctBy { it.SSID }
            if (results.isEmpty()) {
                showSystemWiFiPanel()
                return
            }
            val view = LayoutInflater.from(context).inflate(R.layout.wifi_networks_panel, null)
            val layoutParams = Utils.makeWindowParams(-2, -2, context, preferSecondaryDisplay)
            ColorUtils.applyMainColor(context, sharedPreferences, view)
            layoutParams.gravity = Gravity.BOTTOM or Gravity.END
            layoutParams.y = Utils.dpToPx(context, 2) + dockReservedPx()
            layoutParams.x = Utils.dpToPx(context, 2)
            layoutParams.flags = (WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH)
            view.setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE)
                    windowManager.removeView(view)
                false
            }
            val networksLv = view.findViewById<ListView>(R.id.wifi_networks_lv)
            networksLv.adapter = WifiNetworkAdapter(context, results)
            networksLv.setOnItemClickListener { _, _, position, _ ->
                val network = networksLv.adapter.getItem(position) as android.net.wifi.ScanResult
                windowManager.removeView(view)
                // Connecting to a specific SSID still goes through the system
                // panel: entering WPA credentials is not possible for a
                // third-party app.
                showSystemWiFiPanel()
            }
            windowManager.addView(view, layoutParams)
        } catch (_: Exception) {
            showSystemWiFiPanel()
        }
    }

    private fun toggleQuickSettingsPanel(selectedTab: Int = 0) {
        if (!quickSettingsPanelVisible)
            showQuickSettingsPanel(selectedTab)
        else
            hideQuickSettingsPanel()
    }

    private fun hideQuickSettingsPanel() {
        windowManager.removeView(quickSettingsPanel)
        quickSettingsPanelVisible = false
        quickSettingsPanel = null
        notificationsLv = null
        wifiButton = null
        bluetoothButton = null
    }

    @SuppressLint("ClickableViewAccessibility", "MissingPermission")
    private fun showQuickSettingsPanel(selectedTab: Int = 0) {
        val audioManager = getSystemService(AUDIO_SERVICE) as AudioManager
        val layoutParams = Utils.makeWindowParams(
            Utils.dpToPx(context, 400), Utils.dpToPx(context, 305), context,
            preferSecondaryDisplay
        )
        layoutParams.flags =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        layoutParams.y = Utils.dpToPx(context, 2) + dockReservedPx()
        layoutParams.x = Utils.dpToPx(context, 2)
        layoutParams.gravity = Gravity.BOTTOM or Gravity.END
        quickSettingsPanel =
            LayoutInflater.from(ContextThemeWrapper(context, R.style.AppTheme_Dock))
                .inflate(R.layout.quick_settings_panel, null) as LinearLayout
        quickSettingsPanel!!.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE
                && (event.y < quickSettingsPanel!!.measuredHeight || event.x < quickSettingsPanel!!.x)
            )
                hideQuickSettingsPanel()

            false
        }
        val tabLayout = quickSettingsPanel!!.findViewById<TabLayout>(R.id.qs_tab_layout)
        val notificationArea =
            quickSettingsPanel!!.findViewById<LinearLayout>(R.id.notifications_layout)
        val quickSettingsArea =
            quickSettingsPanel!!.findViewById<LinearLayout>(R.id.quick_settings_layout)
        val cancelAllButton = quickSettingsPanel!!.findViewById<ImageView>(R.id.cancel_all_n_btn)
        cancelAllButton.setOnClickListener { notificationBridge?.cancelAll() }
        val volumeButton = quickSettingsPanel!!.findViewById<ImageView>(R.id.volume_btn)
        val volumeSeekbar = quickSettingsPanel!!.findViewById<SeekBar>(R.id.volume_seekbar)
        val brightnessButton = quickSettingsPanel!!.findViewById<ImageView>(R.id.brightness_btn)
        val brightnessSeekbar = quickSettingsPanel!!.findViewById<SeekBar>(R.id.brightness_seekbar)
        brightnessSeekbar.progress =
            DeviceUtils.getSystemSetting(this, Settings.System.SCREEN_BRIGHTNESS, "0").toInt()
        val canWriteSettings = DeviceUtils.canWriteSettings(this)
        brightnessSeekbar.setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
            override fun onProgressChanged(
                p0: SeekBar?,
                p1: Int,
                p2: Boolean
            ) {
                if (canWriteSettings) {
                    DeviceUtils.putSystemSetting(
                        this@DockService,
                        Settings.System.SCREEN_BRIGHTNESS,
                        p1.toString()
                    )
                } else
                    showSettingsPermissionDialog()
            }

            override fun onStartTrackingTouch(p0: SeekBar?) {

            }

            override fun onStopTrackingTouch(p0: SeekBar?) {

            }
        })
        volumeSeekbar.max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        volumeSeekbar.progress = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        volumeSeekbar.setOnSeekBarChangeListener(object : OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, progress, 0)
            }

            override fun onStartTrackingTouch(p1: SeekBar) {}
            override fun onStopTrackingTouch(p1: SeekBar) {}
        })

        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(p0: TabLayout.Tab?) {
                notificationArea.isVisible = p0!!.position == 0
                cancelAllButton.isVisible = p0.position == 0
                quickSettingsArea.isVisible = p0.position == 1
            }

            override fun onTabUnselected(p0: TabLayout.Tab?) {

            }

            override fun onTabReselected(p0: TabLayout.Tab?) {

            }

        })
        tabLayout.selectTab(tabLayout.getTabAt(selectedTab))
        ColorUtils.applySecondaryColor(context, sharedPreferences, volumeButton)
        wifiButton = quickSettingsPanel!!.findViewById(R.id.wifi_btn)
        val wifiTile = quickSettingsPanel!!.findViewById<LinearLayout>(R.id.wifi_tile)
        bluetoothButton = quickSettingsPanel!!.findViewById<ImageView>(R.id.bluetooth_btn)
        val bluetoothTile = quickSettingsPanel!!.findViewById<LinearLayout>(R.id.bluetooth_tile)
        val notificationsBtn = quickSettingsPanel!!.findViewById<ImageView>(R.id.notifications_btn)
        val orientationBtn = quickSettingsPanel!!.findViewById<ImageView>(R.id.btn_orientation)
        val touchModeBtn = quickSettingsPanel!!.findViewById<ImageView>(R.id.btn_touch_mode)
        val screenshotBtn = quickSettingsPanel!!.findViewById<ImageView>(R.id.btn_screenshot)
        val screencapBtn = quickSettingsPanel!!.findViewById<ImageView>(R.id.btn_screencast)
        val settingsBtn = quickSettingsPanel!!.findViewById<ImageView>(R.id.btn_settings)
        wifiButton!!.setOnClickListener {
            if (DeviceUtils.hasShizukuPermission() && wifiManagerWrapper?.isAlive() == true)
                wifiManagerWrapper?.setWifiEnabled(!wifiManager.isWifiEnabled)
            else {
                showSystemWiFiPanel()
                hideQuickSettingsPanel()
            }
        }
        wifiTile.setOnClickListener {
            showWiFiNetworksPanel()
            hideQuickSettingsPanel()
        }

        bluetoothButton?.setOnClickListener {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                if (!bluetoothManager.adapter.isEnabled)
                    bluetoothManager.adapter?.enable()
                else
                    bluetoothManager.adapter?.disable()
            } else {
                if (DeviceUtils.hasShizukuPermission() && bluetoothManagerWrapper?.isAlive() == true)
                    bluetoothManagerWrapper?.setBluetoothEnabled(!bluetoothManager.adapter.isEnabled)
                else {
                    openBluetoothSettings()
                }
            }
        }
        bluetoothTile.setOnClickListener {
            openBluetoothSettings()
        }

        notificationsLv = quickSettingsPanel!!.findViewById(R.id.notification_lv)

        ColorUtils.applySecondaryColor(context, sharedPreferences, wifiTile)
        ColorUtils.applySecondaryColor(context, sharedPreferences, bluetoothTile)
        ColorUtils.applySecondaryColor(context, sharedPreferences, brightnessButton)
        ColorUtils.applySecondaryColor(context, sharedPreferences, notificationsBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, orientationBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, touchModeBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, screencapBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, screenshotBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, settingsBtn)
        touchModeBtn.setOnClickListener {
            hideQuickSettingsPanel()
            DockLayoutDialog(context, true)
        }
        orientationBtn.setImageResource(
            if (sharedPreferences.getBoolean(
                    "lock_landscape",
                    true
                )
            ) R.drawable.ic_screen_rotation_off else R.drawable.ic_screen_rotation_on
        )
        orientationBtn.setOnClickListener {
            sharedPreferences.edit {
                putBoolean("lock_landscape", !sharedPreferences.getBoolean("lock_landscape", true))
            }
            orientationBtn
                .setImageResource(
                    if (sharedPreferences.getBoolean(
                            "lock_landscape",
                            true
                        )
                    ) R.drawable.ic_screen_rotation_off else R.drawable.ic_screen_rotation_on
                )
        }
        screenshotBtn.setOnClickListener {
            hideQuickSettingsPanel()
            takeScreenshotClean()
        }
        screencapBtn.setOnClickListener {
            hideQuickSettingsPanel()
            launchApp("standard", sharedPreferences.getString("app_rec", "")!!)
        }
        settingsBtn.setOnClickListener {
            hideQuickSettingsPanel()
            launchApp("standard", packageName)
        }
        notificationsBtn.setImageResource(
            if (sharedPreferences.getBoolean(
                    "show_notifications",
                    true
                )
            ) R.drawable.ic_notifications else R.drawable.ic_notifications_off
        )
        notificationsBtn.setOnClickListener {
            val showNotifications = sharedPreferences.getBoolean("show_notifications", true)
            sharedPreferences.edit { putBoolean("show_notifications", !showNotifications) }
            notificationsBtn.setImageResource(
                if (!showNotifications) R.drawable.ic_notifications else R.drawable.ic_notifications_off
            )
            if (showNotifications) Toast.makeText(
                context,
                R.string.popups_disabled,
                Toast.LENGTH_LONG
            ).show()
        }
        ColorUtils.applyMainColor(context, sharedPreferences, quickSettingsPanel!!)
        windowManager.addView(quickSettingsPanel, layoutParams)
        quickSettingsPanelVisible = true
        updateNotificationArea()
        updateWiFiStatus()
        updateBluetoothStatus()
    }

    private fun updateNotificationArea() {
        if (notificationBridge?.notifications != null) {
            val ignoredApps =
                sharedPreferences.getStringSet("ignored_notifications_panel", setOf())!!
            val notifications =
                notificationBridge?.notifications!!.filterNot { ignoredApps.contains(it.packageName) }
                    .sortedWith(
                        compareByDescending { AppUtils.isMediaNotification(it.notification) && it.isOngoing })
                    .toTypedArray<StatusBarNotification>()
            var adapter = notificationsLv!!.adapter
            if (adapter is NotificationAdapter)
                adapter.updateNotifications(notifications)
            else {
                adapter = NotificationAdapter(
                    context,
                    notifications,
                    this
                )
                notificationsLv!!.adapter = adapter
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun showPowerMenu() {
        val layoutParams = Utils.makeWindowParams(
            Utils.dpToPx(context, 400),
            Utils.dpToPx(context, 120), context, preferSecondaryDisplay
        )
        layoutParams.gravity = Gravity.CENTER
        layoutParams.x = Utils.dpToPx(context, 10)
        layoutParams.flags = (WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH)
        powerMenu = LayoutInflater.from(context).inflate(R.layout.power_menu, null) as LinearLayout
        powerMenu!!.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE)
                hidePowerMenu()

            false
        }
        val powerOffBtn = powerMenu!!.findViewById<ImageButton>(R.id.power_off_btn)
        val restartBtn = powerMenu!!.findViewById<ImageButton>(R.id.restart_btn)
        val softRestartBtn = powerMenu!!.findViewById<ImageButton>(R.id.soft_restart_btn)
        val lockBtn = powerMenu!!.findViewById<ImageButton>(R.id.lock_btn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, powerOffBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, restartBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, softRestartBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, lockBtn)
        powerOffBtn.setOnClickListener {
            hidePowerMenu()
            DeviceUtils.shutdown()
        }
        restartBtn.setOnClickListener {
            hidePowerMenu()
            DeviceUtils.reboot()
        }
        softRestartBtn.setOnClickListener {
            hidePowerMenu()
            DeviceUtils.softReboot()
        }
        lockBtn.setOnClickListener {
            hidePowerMenu()
            lockScreen()
        }
        ColorUtils.applyMainColor(context, sharedPreferences, powerMenu!!)
        windowManager.addView(powerMenu, layoutParams)
        topRightCorner!!.visibility = if (sharedPreferences.getBoolean(
                "enable_corner_top_right",
                false
            )
        ) View.VISIBLE else View.GONE
        powerMenuVisible = true
    }

    private fun hidePowerMenu() {
        windowManager.removeView(powerMenu)
        powerMenuVisible = false
        powerMenu = null
    }

    fun applyTheme() {
        orbStyleKey = null
        updateDockBackgroundColor()
        if (SurfaceStyle.style(sharedPreferences) == SurfaceStyle.SOLID) {
            // Coming back from blur/glass: give the menu its plain shape
            // again before tinting it (the tint flattens a layered surface).
            SurfaceStyle.clear(appMenu!!)
            appMenu!!.background = appMenuSolidShape()
            ColorUtils.applyMainColor(context, sharedPreferences, appMenu!!)
        } else if (appMenuVisible) applyAppMenuSurface()
        ColorUtils.applySecondaryColor(context, sharedPreferences, searchEntry)
        ColorUtils.applySecondaryColor(context, sharedPreferences, backBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, homeBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, recentBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, assistBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, pinBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, powerBtn)
        ColorUtils.applySecondaryColor(context, sharedPreferences, statusArea)
    }

    private fun updateCorners() {
        topRightCorner!!.visibility = if (sharedPreferences.getBoolean(
                "enable_corner_top_right",
                false
            )
        ) View.VISIBLE else View.GONE
        bottomRightCorner!!.visibility = if (sharedPreferences.getBoolean(
                "enable_corner_bottom_right",
                false
            )
        ) View.VISIBLE else View.GONE
    }

    private fun updateMenuIcon() {
        val iconUri = sharedPreferences.getString("menu_icon_uri", "default")
        if (iconUri == "default") appsBtn.setImageResource(R.drawable.ic_apps_menu) else {
            try {
                val icon = iconUri?.toUri()
                if (icon != null)
                    appsBtn.setImageURI(icon)
            } catch (_: Exception) {
            }
        }
    }

    private fun updateBatteryBtn() {
        if (sharedPreferences.getBoolean("show_battery_level$orientationValue", false)) {
            batteryReceiver.showLevel = true
            batteryBtn.text = "${batteryReceiver.level}%"
        } else {
            batteryReceiver.showLevel = false
            batteryBtn.text = ""
        }
    }

    private fun toggleFavorites(visible: Boolean) {
        favoritesGv.visibility = if (visible) View.VISIBLE else View.GONE
        appsSeparator.visibility = if (visible) View.VISIBLE else View.GONE
    }

    private fun loadFavoriteApps() {
        val apps = AppUtils.getPinnedApps(context, AppUtils.PINNED_LIST)
        toggleFavorites(apps.isNotEmpty())
        val menuFullscreen = sharedPreferences.getBoolean("app_menu_fullscreen", false)
        val phoneLayout = sharedPreferences.getInt("dock_layout", -1) == 0
        favoritesGv.adapter =
            AppAdapter(context, apps, this, menuFullscreen && !phoneLayout, iconPackUtils)
    }

    fun takeScreenshot() {
        performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
    }

    /**
     * Screenshots taken from quick settings captured the panel itself: the
     * window is removed synchronously, but the compositor still had the
     * previous frame on screen when GLOBAL_ACTION_TAKE_SCREENSHOT ran
     * (#266). The same report asked for the dock to be hidden during the
     * capture, so the dock (and the handle, when it is the visible
     * activation control) is hidden here, the capture runs once the removal
     * has definitely been composed, and everything is restored after the
     * system screenshot flash. Any show/hide started by the user cancels
     * the restore.
     */
    private fun takeScreenshotClean() {
        val dockWasVisible = dockLayout.isVisible
        val handleWasVisible = dockHandle?.visibility == View.VISIBLE
        if (dockWasVisible)
            dockLayout.visibility = View.GONE
        if (handleWasVisible)
            dockHandle?.visibility = View.GONE
        screenshotRestorePending = true
        // Timers run on the view's own handler on purpose: hideDock() wipes
        // dockHandler, and a scheduled capture must survive it. The capture
        // delay is generous on purpose: see Timers.SCREENSHOT_CAPTURE_DELAY_MS.
        dockLayout.postDelayed({ takeScreenshot() }, Timers.SCREENSHOT_CAPTURE_DELAY_MS)
        dockLayout.postDelayed({
            if (!screenshotRestorePending)
                return@postDelayed
            screenshotRestorePending = false
            if (dockWasVisible && !dockLayout.isVisible)
                dockLayout.visibility = View.VISIBLE
            if (handleWasVisible && dockHandle?.visibility == View.GONE)
                dockHandle?.visibility = View.VISIBLE
        }, Timers.SCREENSHOT_RESTORE_DELAY_MS)
    }

    private fun lockScreen() {
        performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
    }

    private fun updateHandlePositionValues() {
        val position = sharedPreferences.getString("handle_position", "start")
        handleLayoutParams.gravity =
            Gravity.BOTTOM or if (position == "start") Gravity.START else Gravity.END
        // Push the handle inward from the screen corner: on devices with
        // rounded corners the flush-corner placement left parts of the
        // handle outside the touchable area, making it nearly impossible to
        // click (#200). With BOTTOM|START/END gravity, positive x/y are
        // distances inward from the corner edges.
        val edgeOffset =
            Utils.dpToPx(context, sharedPreferences.getString("handle_edge_offset", "8")!!.toInt())
        handleLayoutParams.x = edgeOffset
        handleLayoutParams.y = edgeOffset
        if (position == "end") {
            dockHandle!!.setBackgroundResource(R.drawable.dock_handle_bg_end)
            dockHandle!!.setCompoundDrawablesRelativeWithIntrinsicBounds(
                R.drawable.ic_expand_left,
                0,
                0,
                0
            )
        } else {
            dockHandle!!.setBackgroundResource(R.drawable.dock_handle_bg_start)
            dockHandle!!.setCompoundDrawablesRelativeWithIntrinsicBounds(
                R.drawable.ic_expand_right,
                0,
                0,
                0
            )
        }
    }

    private fun updateHandlePosition() {
        updateHandlePositionValues()
        windowManager.updateViewLayout(dockHandle, handleLayoutParams)
    }

    private fun updateDockBackgroundColor() {
        if (SurfaceStyle.style(sharedPreferences) != SurfaceStyle.SOLID) {
            applyDockSurface()
            return
        }
        // Coming back from blur/glass: restore the plain shape first.
        if (dockLayout.background is LayerDrawable || dockLayout.background == null) {
            SurfaceStyle.clear(dockLayout)
            dockLayout.background = SurfaceStyle.solidShape(
                SurfaceStyle.dockShape(sharedPreferences),
                SurfaceStyle.cornerRadiusPx(context, sharedPreferences), dockHeight
            )
        }
        ColorUtils.applyMainColor(context, sharedPreferences, dockLayout)
        if (sharedPreferences.getBoolean("override_dock_background_alpha", false))
            applyDockAlpha()
    }

    private fun applyDockAlpha() {
        if (SurfaceStyle.style(sharedPreferences) != SurfaceStyle.SOLID) {
            applyDockSurface()
            return
        }
        val alpha = sharedPreferences.getInt("dock_background_alpha", 255)
        dockLayout.background.alpha = alpha
    }

    override fun onTouch(view: View, motionEvent: MotionEvent): Boolean {
        if (motionEvent.action == MotionEvent.ACTION_OUTSIDE) {
            if (view === dock) onDockOutsideTouch()
            return false
        }
        gestureDetector.onTouchEvent(motionEvent)
        return false
    }

    override fun onDestroy() {
        isRunning = false
        DockServiceState.reset()
        runningTasksHandler.removeCallbacksAndMessages(null)
        Shizuku.removeBinderReceivedListener(shizukuBinderReceived)
        Shizuku.removeBinderDeadListener(shizukuBinderDead)
        Shizuku.removeRequestPermissionResultListener(shizukuPermissionResult)
        sharedPreferences.unregisterOnSharedPreferenceChangeListener(this)
        // Unregister every registered receiver: a recreated service left the
        // anonymous ones registered, leaking (and double-firing) them.
        for (receiver in listOf(
            launcherMessageReceiver, notificationServiceReceiver,
            wallpaperReceiver, packageRemovedReceiver, wifiStateReceiver,
            bluetoothStateReceiver
        )) {
            if (receiver != null) unregisterReceiver(receiver)
        }
        if (::batteryReceiver.isInitialized)
            unregisterReceiver(batteryReceiver)
        if (::soundEventsReceiver.isInitialized)
            unregisterReceiver(soundEventsReceiver)
        if (::displayListener.isInitialized && ::displayManager.isInitialized)
            displayManager.unregisterDisplayListener(displayListener)
        connectivityManager.unregisterNetworkCallback(wifiNetworkCallback)
        hideSnapPreview()
        collapseHandler.removeCallbacksAndMessages(null)
        removeDragOverlays()
        splitExecutor.shutdownNow()
        for (v in listOf<View?>(appsOrbContainer)) {
            if (v != null && v.isAttachedToWindow) try {
                windowManager.removeView(v)
            } catch (_: Exception) {
            }
        }
        removeAllViews()
        unbindService(notificationServiceConnection)
        super.onDestroy()
    }

    fun performNavAction(key: String) {
        val action = sharedPreferences.getString("${key}_long_action", "none")
        when (action) {
            NAV_LONG_ACTIONS[0] -> return
            NAV_LONG_ACTIONS[1] -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            NAV_LONG_ACTIONS[2] -> launchAssistant()
            NAV_LONG_ACTIONS[3] -> lockScreen()
            NAV_LONG_ACTIONS[4] -> performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
        }
    }


    /** Folded, unfolded or landscape changed: lay out the dock and pill with that look. */
    private fun applyLook(config: Configuration) {
        val look = DockLooks.of(config)
        if (look == currentLook) return
        currentLook = look
        if (dock == null || !::dockLayoutParams.isInitialized || !::dockLayout.isInitialized) return
        if (dockLayout.isGone) applyCollapsedGeometry() else {
            applyDockWidth(update = false)
            dockLayoutParams.y = dockOffsetPx()
            try {
                windowManager.updateViewLayout(dock, dockLayoutParams)
            } catch (_: Exception) {
            }
        }
        layoutPill()
        updateAppsOrb()
    }

    private fun createViews(preferSecondary: Boolean = preferSecondaryDisplay) {
        context = DeviceUtils.getDisplayContext(this, preferSecondary)
        windowManager = context.getSystemService(WINDOW_SERVICE) as WindowManager
        currentLook = DockLooks.of(context.resources.configuration)
        orientation = context.resources.configuration.orientation
        orientationValue =
            if (orientation == Configuration.ORIENTATION_PORTRAIT) "" else "_landscape"

        createDock()
        createHotCorners()
        createAppMenu()
        notificationLayout = NotificationLayout(
            context,
            sharedPreferences,
            object : NotificationLayout.NotificationCancelListener {
                override fun onNotificationCancel(key: String) {
                    notificationBridge?.mCancelNotification(key)
                }
            })
        windowManager.addView(
            notificationLayout!!.notificationLayout,
            notificationLayout!!.notificationLayoutParams
        )
        applyTheme()
    }

    private fun createDock() {
        dock = LayoutInflater.from(
            androidx.appcompat.view.ContextThemeWrapper(
                context,
                R.style.AppTheme_Dock
            )
        ).inflate(R.layout.dock, null) as HoverInterceptorLayout

        dockLayout = dock!!.findViewById(R.id.dock_layout)
        dockHandle = LayoutInflater.from(context).inflate(R.layout.dock_handle, null) as Button
        appsBtn = dock!!.findViewById(R.id.apps_btn)
        tasksGv = dock!!.findViewById(R.id.apps_lv)
        val layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)
        tasksGv.layoutManager = layoutManager
        backBtn = dock!!.findViewById(R.id.back_btn)
        homeBtn = dock!!.findViewById(R.id.home_btn)
        recentBtn = dock!!.findViewById(R.id.recents_btn)
        assistBtn = dock!!.findViewById(R.id.assist_btn)
        notificationBtn = dock!!.findViewById(R.id.notifications_btn)
        pinBtn = dock!!.findViewById(R.id.pin_btn)
        statusArea = dock!!.findViewById(R.id.status_area)
        bluetoothBtn = dock!!.findViewById(R.id.bluetooth_btn)
        wifiBtn = dock!!.findViewById(R.id.wifi_btn)
        volumeBtn = dock!!.findViewById(R.id.volume_btn)
        batteryBtn = dock!!.findViewById(R.id.battery_btn)
        dateTv = dock!!.findViewById(R.id.date_btn)
        dock!!.setOnHoverListener { _, event ->
            if (event.action == MotionEvent.ACTION_HOVER_ENTER) {
                if (dockLayout.isGone) showDock()
            } else if (event.action == MotionEvent.ACTION_HOVER_EXIT) if (dockLayout.isVisible) {
                hideDock(500)
            }
            false
        }
        gestureDetector = GestureDetector(context, object : OnSwipeListener() {
            override fun onSwipe(direction: Direction): Boolean {
                if (direction == Direction.DOWN) {
                    if (appMenuVisible) hideAppMenu() else unpinDock()
                } else if (direction == Direction.LEFT) {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                } else if (direction == Direction.UP) {
                    // The swipe activation method promises this in its own
                    // hint dialog ("Swiping up from the bottom of the
                    // screen"), but it was never implemented: only the
                    // pointer's hover could reveal the hidden dock (#264).
                    if (dockLayout.isGone) summonDock()
                }
                return true
            }
        })
        dock!!.setOnTouchListener(this)
        dockLayout.setOnTouchListener(this)
        dockHandle!!.alpha = sharedPreferences.getString("handle_opacity", "0.5")!!.toFloat()
        dockHandle!!.setOnClickListener { pinDock() }
        appsBtn.setOnClickListener { toggleAppMenu() }
        appsBtn.setOnLongClickListener {
            launchApp(
                null, null,
                Intent(Settings.ACTION_APPLICATION_SETTINGS)
            )
            true
        }
        assistBtn.setOnClickListener { launchAssistant() }

        backBtn.setOnClickListener { performGlobalAction(GLOBAL_ACTION_BACK) }
        backBtn.setOnLongClickListener {
            performNavAction("enable_nav_back")
            true
        }
        homeBtn.setOnClickListener { performGlobalAction(GLOBAL_ACTION_HOME) }
        homeBtn.setOnLongClickListener {
            performNavAction("enable_nav_home")
            true
        }
        recentBtn.setOnClickListener { performGlobalAction(GLOBAL_ACTION_RECENTS) }
        recentBtn.setOnLongClickListener {
            performNavAction("enable_nav_recents")
            true
        }

        notificationBtn.setOnClickListener {
            if (sharedPreferences.getBoolean("enable_notif_panel", true)) {
                if (DeviceUtils.isServiceRunning(this, NotificationService::class.java)) {
                    toggleQuickSettingsPanel()
                } else {
                    NotificationPermissionDialog(this, true)
                }
            } else performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
        }
        pinBtn.setOnClickListener { togglePin() }
        statusArea.setOnClickListener {
            toggleQuickSettingsPanel(1)
        }
        dateTv.setOnClickListener {
            launchApp(
                null,
                sharedPreferences.getString("app_clock", "com.android.deskclock")!!
            )
        }
        dateTv.setOnLongClickListener {
            launchApp(
                null, null,
                Intent(Settings.ACTION_DATE_SETTINGS)
            )
            true
        }

        dockHeight =
            Utils.dpToPx(context, sharedPreferences.getString("dock_height", "56")!!.toInt())
        dockLayoutParams =
            Utils.makeWindowParams(-1, dockHeight, context, preferSecondaryDisplay)
        dockLayoutParams.screenOrientation =
            if (sharedPreferences.getBoolean("lock_landscape", false))
                ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            else
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED


        updateNavigationBar()
        updateQuickSettings()
        updateDockShape()
        updateMenuIcon()
        loadPinnedApps()
        placeRunningApps()

        dockLayoutParams.gravity = Gravity.BOTTOM or Gravity.START
        applyDockWidth(update = false)
        dockLayoutParams.flags =
            dockLayoutParams.flags or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        dock!!.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        disableWindowMoveAnimation(dockLayoutParams)
        dock!!.edgeGripPx = Utils.dpToPx(context, DockResize.GRIP_DP)
        dock!!.edgeResizeListener = dockEdgeResizeListener
        dock!!.onUserInteraction = { scheduleDockCollapse() }
        dock!!.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            updateDockGestureExclusion()
        }
        windowManager.addView(dock, dockLayoutParams)
        createPillWindow()
        dock!!.post { updateAppsOrb() }

        //Dock handle
        handleLayoutParams = Utils.makeWindowParams(
            Utils.dpToPx(context, 22), -2, context,
            preferSecondaryDisplay
        )
        updateHandlePositionValues()
        windowManager.addView(dockHandle, handleLayoutParams)
    }

    private fun createHotCorners() {
        topRightCorner = Button(context)
        topRightCorner!!.setBackgroundResource(R.drawable.corner_background)
        bottomRightCorner = Button(context)
        bottomRightCorner!!.setBackgroundResource(R.drawable.corner_background)
        topRightCorner!!.setOnHoverListener(HotCornersHoverListener("enable_corner_top_right"))
        bottomRightCorner!!.setOnHoverListener(HotCornersHoverListener("enable_corner_bottom_right"))
        updateCorners()
        val cornersLayoutParams = Utils.makeWindowParams(
            Utils.dpToPx(context, 2), -2, context,
            preferSecondaryDisplay
        )
        cornersLayoutParams.gravity = Gravity.TOP or Gravity.END
        windowManager.addView(topRightCorner, cornersLayoutParams)
        cornersLayoutParams.gravity = Gravity.BOTTOM or Gravity.END
        windowManager.addView(bottomRightCorner, cornersLayoutParams)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createAppMenu() {
        appMenu = LayoutInflater.from(ContextThemeWrapper(context, R.style.AppTheme_Dock))
            .inflate(R.layout.apps_menu, null) as LinearLayout
        searchEntry = appMenu!!.findViewById(R.id.search_entry)
        searchEt = appMenu!!.findViewById(R.id.menu_et)
        powerBtn = appMenu!!.findViewById(R.id.power_btn)
        appsGv = appMenu!!.findViewById(R.id.menu_applist_lv)
        appsGv.setHasFixedSize(true)
        appsGv.layoutManager = GridLayoutManager(context, 5)
        favoritesGv = appMenu!!.findViewById(R.id.fav_applist_lv)
        favoritesGv.layoutManager = GridLayoutManager(context, 5)
        searchLayout = appMenu!!.findViewById(R.id.search_layout)
        searchTv = appMenu!!.findViewById(R.id.search_tv)
        appsSeparator = appMenu!!.findViewById(R.id.apps_separator)
        val avatarIv = appMenu!!.findViewById<ImageView>(R.id.avatar_iv)
        powerBtn.setOnClickListener {
            if (sharedPreferences.getBoolean("enable_power_menu", false)) {
                if (powerMenuVisible) hidePowerMenu() else showPowerMenu()
            } else performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
            hideAppMenu()
        }
        searchTv.setOnClickListener {
            performWebSearch()
        }

        searchEt.addTextChangedListener { text ->
            if (text != null) {
                val appAdapter = appsGv.adapter as AppAdapter
                appAdapter.filter(text.toString())
                if (text.length > 1) {
                    searchLayout.visibility = View.VISIBLE
                    searchTv.text =
                        getString(R.string.search_for) + " \"" + text + "\" " + searchEngineLabel()
                    toggleFavorites(false)
                } else {
                    searchLayout.visibility = View.GONE
                    toggleFavorites(
                        AppUtils.getPinnedApps(
                            context,
                            AppUtils.PINNED_LIST
                        ).isNotEmpty()
                    )
                }
            }
        }

        searchEt.setOnKeyListener { _, code, event ->
            if (event.action == KeyEvent.ACTION_DOWN) {
                if (code == KeyEvent.KEYCODE_ENTER && searchEt.text.toString().length > 1) {
                    performWebSearch()
                    true
                } else if (code == KeyEvent.KEYCODE_DPAD_DOWN)
                    appsGv.requestFocus()
            }
            false
        }

        avatarIv.setOnClickListener {
            if (AppUtils.isSystemApp(context, packageName))
                launchApp(null, null, Intent("android.settings.USER_SETTINGS"))
            else
                launchApp(null, null, Intent(this, MainActivity::class.java))
        }

        updateAppMenu()

        //TODO: Filter app button menu click only
        appMenu!!.setOnTouchListener { _, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) {
                lastAppMenuOutsideAt = SystemClock.elapsedRealtime()
                if (event.y < appMenu!!.measuredHeight || event.x > appMenu!!.measuredWidth)
                    hideAppMenu()
            }
            false
        }
    }

    private fun restartUI() {
        removeAllViews()
        try {
            createViews()
        } catch (t: Throwable) {
            // The display the dock was moving to rejected its windows — some
            // OEMs stop non-system apps from adding windows to certain
            // virtual or external displays, and a hidden-API link that
            // resurfaced throws an Error, not an Exception. Catch Throwable
            // and fall back to the main screen instead of taking the whole
            // service down (#263).
            CrashLog.log(packageName, "createViews failed, falling back to main display", t)
            try {
                removeAllViews()
                createViews(preferSecondary = false)
            } catch (t2: Throwable) {
                CrashLog.log(packageName, "createViews fallback also failed", t2)
            }
        }
        updateBatteryBtn()
        if (sharedPreferences.getBoolean("pin_dock", true))
            pinDock()
        else
            Toast.makeText(context, R.string.start_message, Toast.LENGTH_LONG).show()
    }

    fun showFirstDockHideDialog(activationMethod: String) {
        val dialog = DockDialog(context, true)
        dialog.setTitle(R.string.dock_hidden)
        val message =
            if (activationMethod == "swipe") R.string.dock_hidden_message_swipe else R.string.dock_hidden_message_handle
        dialog.setMessage(message)
        dialog.setPositiveButton(R.string.close, null)
        dialog.setCancelable(false)
        dialog.show()
        sharedPreferences.edit { putBoolean("first_hide", false) }
    }

    private fun updateWiFiStatus() {
        val wifiIcon = AppCompatResources.getDrawable(this, R.drawable.ic_wifi_on)!!
        val enabled = wifiManager.isWifiEnabled
        if (quickSettingsPanelVisible) {
            if (enabled) {
                wifiIcon.setColorFilter(
                    getMainColors(sharedPreferences, context)[0],
                    PorterDuff.Mode.SRC_ATOP
                )
                ColorUtils.applyColor(wifiButton!!, getColor(R.color.action))
            } else {
                ColorUtils.applyMainColor(context, sharedPreferences, wifiButton!!)
            }
            wifiButton?.setImageDrawable(wifiIcon)
            val wifiSsidTv = quickSettingsPanel!!.findViewById<TextView>(R.id.wifi_ssid_tv)
            wifiManagerWrapper?.getConnectionInfo()?.let {
                if (it.ssid.startsWith("<") && it.ssid.endsWith(">"))
                    wifiSsidTv.isVisible = false
                else {
                    wifiSsidTv.isVisible = true
                    wifiSsidTv.text = it.ssid.replace("\"", "")
                }
            }
        }
        wifiBtn.setImageResource(if (enabled) R.drawable.ic_wifi_on else R.drawable.ic_wifi_off)
    }

    private fun updateBluetoothStatus() {
        val bluetoothIcon = AppCompatResources.getDrawable(this, R.drawable.ic_bluetooth)!!
        val enabled = bluetoothManager.adapter?.isEnabled ?: false
        if (quickSettingsPanelVisible) {
            if (enabled) {
                bluetoothIcon.setColorFilter(
                    getMainColors(sharedPreferences, context)[0],
                    PorterDuff.Mode.SRC_ATOP
                )
                ColorUtils.applyColor(bluetoothButton!!, getColor(R.color.action))
            } else {
                ColorUtils.applyMainColor(context, sharedPreferences, bluetoothButton!!)
            }
            bluetoothButton?.setImageDrawable(bluetoothIcon)
        }
        bluetoothBtn.setImageResource(if (enabled) R.drawable.ic_bluetooth else R.drawable.ic_bluetooth_off)
    }

    private fun removeAllViews() {
        try {
            dock?.let { windowManager.removeViewImmediate(it) }
            pillWindow?.let { windowManager.removeViewImmediate(it) }
            dockHandle?.let { windowManager.removeViewImmediate(it) }
            appMenu?.let { windowManager.removeViewImmediate(it) }
            topRightCorner?.let { windowManager.removeViewImmediate(it) }
            bottomRightCorner?.let { windowManager.removeViewImmediate(it) }
            notificationLayout?.let { windowManager.removeViewImmediate(it.notificationLayout) }
        } catch (_: Exception) {
        }

        dock = null
        pillWindow = null
        pillWindowShown = false
        handleLine = null
        dockHandle = null
        appMenu = null
        topRightCorner = null
        bottomRightCorner = null
        notificationLayout = null
    }

    inner class HotCornersHoverListener(val key: String) : View.OnHoverListener {
        override fun onHover(
            v: View?,
            event: MotionEvent
        ): Boolean {
            if (event.action == MotionEvent.ACTION_HOVER_ENTER) {
                val handler = Handler(mainLooper)
                handler.postDelayed({
                    if (topRightCorner!!.isHovered)
                        performNavAction(key)
                }, sharedPreferences.getString("hot_corners_delay", "300")!!.toInt().toLong())
            }
            return false
        }
    }

    private fun bindNotificationService() {
        if (notificationBridge != null)
            return
        bindService(
            Intent(
                this,
                NotificationService::class.java
            ).setAction(ACTION_BIND_NOTIFICATION_SERVICE), notificationServiceConnection,
            BIND_AUTO_CREATE
        )
    }

    private val notificationServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(
            p0: ComponentName?,
            p1: IBinder?
        ) {
            notificationBridge = INotificationServiceBridge.Stub.asInterface(p1)
            notificationBridge?.registerCallback(object : INotificationCallback.Stub() {
                override fun onNotificationPosted(sbn: StatusBarNotification?) {
                    if (quickSettingsPanelVisible)
                        updateNotificationArea()
                    updateNotificationCount()
                    notificationLayout?.let {
                        it.updateNotificationLayout(sbn!!)
                        windowManager.updateViewLayout(
                            it.notificationLayout,
                            it.notificationLayoutParams
                        )
                    }
                }

                override fun onNotificationRemoved(sbn: StatusBarNotification?) {
                    if (quickSettingsPanelVisible)
                        updateNotificationArea()
                    updateNotificationCount()
                }

            })
        }

        override fun onServiceDisconnected(p0: ComponentName?) {
            notificationBridge = null
        }

    }

    override fun onNotificationClicked(sbn: StatusBarNotification, item: View) {
        val notification = sbn.notification
        if (notification.contentIntent != null) {
            try {
                notification.contentIntent.send()
                if (sbn.isClearable)
                    notificationBridge?.mCancelNotification(sbn.key)
            } catch (_: CanceledException) {
            }
        }
    }

    override fun onNotificationLongClicked(notification: StatusBarNotification, item: View) {
        item.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        val dialog = DockDialog(context, true)
        dialog.setTitle(R.string.hide_notifications)
        dialog.setMessage(R.string.hide_notification_panel)
        dialog.setNegativeButton(R.string.cancel, null)
        dialog.setPositiveButton(
            R.string.hide
        ) { dialog, which ->
            val savedApps = sharedPreferences.getStringSet(
                "ignored_notifications_panel",
                setOf()
            )!!
            val ignoredApps = mutableSetOf<String>()
            ignoredApps.addAll(savedApps)
            ignoredApps.add(notification.packageName)
            Toast.makeText(this, ignoredApps.toString(), Toast.LENGTH_LONG).show()
            sharedPreferences.edit { putStringSet("ignored_notifications_panel", ignoredApps) }
            Toast.makeText(
                this@DockService,
                R.string.silenced_notifications,
                Toast.LENGTH_LONG
            )
                .show()
        }
        dialog.show()
    }

    override fun onNotificationCancelClicked(notification: StatusBarNotification, item: View) {
        notificationBridge?.mCancelNotification(notification.key)
    }

    private fun updateNotificationCount() {
        val count = notificationBridge?.notificationCount ?: 0
        if (count > 0) {
            notificationBtn.setBackgroundResource(R.drawable.circle)
            notificationBtn.text = count.toString()
        } else {
            notificationBtn.setBackgroundResource(R.drawable.ic_expand_up_circle)
            notificationBtn.text = ""
        }
    }

    private fun showSettingsPermissionDialog() {
        val dialog = DockDialog(context, true)
        dialog.setTitle(R.string.missing_permission)
        dialog.setMessage(R.string.write_settings_desc)
        dialog.setNegativeButton(R.string.cancel, null)
        dialog.setPositiveButton(
            R.string.manage
        ) { dialog, which ->
            launchApp(
                null, null, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData("package:${packageName}".toUri())
            )
        }
        dialog.show()
    }

    private val wifiNetworkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            CoroutineScope(Dispatchers.Main).launch {
                if (quickSettingsPanelVisible)
                    updateWiFiStatus()
            }
        }

        override fun onLost(network: Network) {
            CoroutineScope(Dispatchers.Main).launch {
                if (quickSettingsPanelVisible)
                    updateWiFiStatus()
            }
        }

    }
}
