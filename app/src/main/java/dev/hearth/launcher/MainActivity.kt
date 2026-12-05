package dev.hearth.launcher

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.format.DateFormat
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Hearth: a small Android TV home screen.
 *
 * Registers as a HOME activity, lists every launchable app, and keeps a
 * recently-used row in SharedPreferences.
 */
class MainActivity : Activity() {

    private lateinit var clockView: TextView
    private lateinit var dateView: TextView
    private lateinit var recentLabel: TextView
    private lateinit var recentRow: LinearLayout
    private lateinit var appsLabel: TextView
    private lateinit var gridContainer: LinearLayout
    private lateinit var appScroll: ScrollView
    private lateinit var emptyState: View

    private val prefs by lazy { LauncherPrefs(this) }
    private val handler = Handler(Looper.getMainLooper())

    private var apps: List<AppInfo> = emptyList()
    private var packageReceiver: BroadcastReceiver? = null
    private var loading = false
    private var firstResume = true

    private val clockTick = object : Runnable {
        override fun run() {
            updateClock()
            handler.postDelayed(this, 30_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        setContentView(R.layout.activity_main)
        bindViews()
        loadApps()
    }

    override fun onResume() {
        super.onResume()
        updateClock()
        handler.removeCallbacks(clockTick)
        handler.post(clockTick)
        registerPackageReceiver()
        if (firstResume) {
            firstResume = false
        } else {
            loadApps()
        }
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(clockTick)
        unregisterPackageReceiver()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        unregisterPackageReceiver()
    }

    /** A home screen must never fall through to a black screen. */
    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        // Intentionally do nothing. HOME is not an app to back out of.
    }

    private fun bindViews() {
        clockView = findViewById(R.id.clock)
        dateView = findViewById(R.id.date)
        recentLabel = findViewById(R.id.recent_label)
        recentRow = findViewById(R.id.recent_row)
        appsLabel = findViewById(R.id.apps_label)
        gridContainer = findViewById(R.id.grid_container)
        appScroll = findViewById(R.id.app_scroll)
        emptyState = findViewById(R.id.empty_state)
    }

    private fun hideSystemBars() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    private fun updateClock() {
        val now = Date()
        val clockPattern = if (DateFormat.is24HourFormat(this)) "HH:mm" else "h:mm a"
        clockView.text = SimpleDateFormat(clockPattern, Locale.getDefault()).format(now)
        dateView.text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now)
    }

    private fun loadApps() {
        if (loading || isFinishing) return
        loading = true
        val focusedPkg = (currentFocus as? AppTileView)?.app?.packageName

        Thread {
            val loaded = try {
                AppLoader.load(applicationContext)
            } catch (_: Throwable) {
                emptyList()
            }
            runOnUiThread {
                loading = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                apps = loaded
                render(focusedPkg)
            }
        }.start()
    }

    private fun render(focusedPkg: String?) {
        val columns = columnsForWidth()

        recentRow.removeAllViews()
        gridContainer.removeAllViews()

        val recentApps = prefs.recentPackages()
            .mapNotNull { pkg -> apps.firstOrNull { it.packageName == pkg } }
            .distinctBy { it.packageName }
            .take(minOf(columns, MAX_RECENT_TILES))

        val recentTiles = recentApps.map { makeTile(it) }
        recentTiles.forEach { recentRow.addView(it) }

        val rows = ArrayList<List<AppTileView>>()
        apps.chunked(columns).forEach { chunk ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                clipChildren = false
                clipToPadding = false
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            val tiles = chunk.map { makeTile(it) }
            tiles.forEach { row.addView(it) }
            gridContainer.addView(row)
            rows.add(tiles)
        }

        val hasApps = apps.isNotEmpty()
        recentRow.visibility = if (recentTiles.isNotEmpty()) View.VISIBLE else View.GONE
        recentLabel.visibility = if (recentTiles.isNotEmpty()) View.VISIBLE else View.GONE
        appsLabel.visibility = if (hasApps) View.VISIBLE else View.GONE
        appScroll.visibility = if (hasApps) View.VISIBLE else View.INVISIBLE
        emptyState.visibility = if (hasApps) View.GONE else View.VISIBLE

        wireFocus(recentTiles, rows)

        val allTiles = recentTiles + rows.flatten()
        val target = focusedPkg?.let { pkg -> allTiles.firstOrNull { it.app.packageName == pkg } }
            ?: allTiles.firstOrNull()

        if (target != null) {
            target.requestFocus()
            if (currentFocus !== target) {
                target.post { if (!isFinishing) target.requestFocus() }
            }
        }
    }

    private fun makeTile(app: AppInfo): AppTileView {
        val tile = AppTileView(
            context = this,
            app = app,
            onOpen = ::launchApp,
            onInfo = ::openAppInfo
        )
        tile.layoutParams = LinearLayout.LayoutParams(
            dp(TILE_WIDTH_DP),
            dp(TILE_HEIGHT_DP)
        ).apply {
            setMargins(dp(TILE_GAP_DP), dp(TILE_GAP_DP), dp(TILE_GAP_DP), dp(TILE_GAP_DP))
        }
        return tile
    }

    private fun columnsForWidth(): Int {
        val available = resources.displayMetrics.widthPixels - dp(96)
        val cell = dp(TILE_WIDTH_DP + TILE_GAP_DP * 2)
        return (available / cell).coerceIn(3, 10)
    }

    /**
     * Explicit D-pad graph. FocusFinder alone can jump rows on sparse last rows,
     * so left/right stay in the row and up/down stay in the column when possible.
     */
    private fun wireFocus(recents: List<AppTileView>, rows: List<List<AppTileView>>) {
        recents.forEachIndexed { index, tile ->
            tile.nextFocusLeftId = if (index > 0) recents[index - 1].id else tile.id
            tile.nextFocusRightId = if (index < recents.size - 1) recents[index + 1].id else tile.id
            tile.nextFocusUpId = tile.id
            tile.nextFocusDownId = rows.firstOrNull()
                ?.getOrNull(minOf(index, rows.first().lastIndex))
                ?.id ?: tile.id
        }

        rows.forEachIndexed { rowIndex, row ->
            row.forEachIndexed { columnIndex, tile ->
                tile.nextFocusLeftId =
                    if (columnIndex > 0) row[columnIndex - 1].id else tile.id
                tile.nextFocusRightId =
                    if (columnIndex < row.lastIndex) row[columnIndex + 1].id else tile.id

                val upTarget = if (rowIndex > 0) {
                    rows[rowIndex - 1].getOrNull(columnIndex) ?: rows[rowIndex - 1].last()
                } else {
                    recents.getOrNull(minOf(columnIndex, recents.lastIndex))
                }
                tile.nextFocusUpId = upTarget?.id ?: tile.id

                val downTarget = if (rowIndex < rows.lastIndex) {
                    rows[rowIndex + 1].getOrNull(columnIndex) ?: rows[rowIndex + 1].last()
                } else {
                    null
                }
                tile.nextFocusDownId = downTarget?.id ?: tile.id
            }
        }
    }

    private fun launchApp(app: AppInfo) {
        val intent = app.launchIntent ?: packageManager.getLaunchIntentForPackage(app.packageName)
        if (intent == null) {
            toast("Can't open ${app.label}")
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        prefs.recordLaunch(app.packageName)
        try {
            startActivity(intent)
        } catch (_: Exception) {
            toast("Can't open ${app.label}")
        }
    }

    private fun openAppInfo(app: AppInfo) {
        try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", app.packageName, null)
            )
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (_: Exception) {
            toast("Can't open app info")
        }
    }

    private fun registerPackageReceiver() {
        if (packageReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                loadApps()
            }
        }
        packageReceiver = receiver
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(receiver, filter)
        }
    }

    private fun unregisterPackageReceiver() {
        val receiver = packageReceiver ?: return
        packageReceiver = null
        try {
            unregisterReceiver(receiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered.
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private companion object {
        const val TILE_WIDTH_DP = 148
        const val TILE_HEIGHT_DP = 148
        const val TILE_GAP_DP = 6
        const val MAX_RECENT_TILES = 6
    }
}
