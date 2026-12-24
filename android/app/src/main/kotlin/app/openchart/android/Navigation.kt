package app.openchart.android

import androidx.compose.runtime.Composable
import app.openchart.android.data.ChartOpenTarget
import app.openchart.android.ui.main.MainScreen

@Composable
fun MainNavigation(
    deepLink: ChartOpenTarget? = null,
    onDeepLinkConsumed: () -> Unit = {},
) {
    MainScreen(
        deepLink = deepLink,
        onDeepLinkConsumed = onDeepLinkConsumed,
    )
}
