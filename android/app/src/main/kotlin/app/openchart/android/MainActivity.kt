package app.openchart.android

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.openchart.android.data.AlertNotifier
import app.openchart.android.data.ChartOpenTarget
import app.openchart.android.data.CrashLogger
import app.openchart.android.data.WatchlistStore
import app.openchart.android.ui.theme.OpenChartTheme

class MainActivity : ComponentActivity() {
    private var pendingDeepLink by mutableStateOf<ChartOpenTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashLogger.install(this)
        enableHighRefreshRate()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        pendingDeepLink = AlertNotifier.parseDeepLink(intent)
        val initialTheme = WatchlistStore(this).loadThemeMode()
        setContent {
            OpenChartTheme(themeMode = initialTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    MainNavigation(
                        deepLink = pendingDeepLink,
                        onDeepLinkConsumed = { pendingDeepLink = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        AlertNotifier.parseDeepLink(intent)?.let { target ->
            pendingDeepLink = target
        }
    }

    /**
     * Requests the highest refresh rate (e.g. 90Hz/120Hz/144Hz) matching the display's native resolution
     * so OEM skins (Vivo, Xiaomi, OnePlus, etc.) don't cap OpenChart at 60Hz.
     */
    private fun enableHighRefreshRate() {
        runCatching {
            val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else @Suppress("DEPRECATION") windowManager.defaultDisplay
            val current = disp?.mode ?: return@runCatching
            val best = disp.supportedModes
                .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
                .maxByOrNull { it.refreshRate }
                ?: return@runCatching
            if (best.refreshRate > current.refreshRate || window.attributes.preferredDisplayModeId == 0) {
                val lp: WindowManager.LayoutParams = window.attributes
                lp.preferredDisplayModeId = best.modeId
                lp.preferredRefreshRate = best.refreshRate
                window.attributes = lp
            }
        }
    }
}
