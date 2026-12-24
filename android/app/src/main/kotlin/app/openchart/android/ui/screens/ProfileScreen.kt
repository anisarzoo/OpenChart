package app.openchart.android.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.openchart.android.R
import app.openchart.android.data.AlertHistoryEntry
import app.openchart.android.data.AppThemeMode
import app.openchart.android.data.ChartOpenTarget
import app.openchart.android.data.NotificationPrefs
import app.openchart.android.data.PriceAlert
import app.openchart.android.data.SignalAlertType
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.ui.components.EyeToggleIcon
import app.openchart.android.ui.components.LockIcon
import app.openchart.android.ui.theme.DvColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    themeMode: AppThemeMode,
    alerts: List<PriceAlert>,
    alertHistory: List<AlertHistoryEntry>,
    notificationPrefs: NotificationPrefs,
    hasNotificationPermission: Boolean,
    backupStatus: String?,
    savedCmcKey: String,
    savedTiingoKey: String,
    savedAlpacaKeys: Pair<String, String>,
    savedOandaKeys: Pair<String, String>,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onNotificationPrefsChange: (NotificationPrefs) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRearmAlert: (String) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onClearAlertHistory: () -> Unit,
    onOpenChartTarget: (ChartOpenTarget) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onSaveApiKey: (provider: String, keyA: String, keyB: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showApiKeysSheet by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showAlertsSheet by remember { mutableStateOf(false) }

    val configuredCount = listOf(
        savedCmcKey.isNotBlank(),
        savedTiingoKey.isNotBlank(),
        savedAlpacaKeys.first.isNotBlank() && savedAlpacaKeys.second.isNotBlank(),
        savedOandaKeys.first.isNotBlank(),
    ).count { it }
    val activeAlertCount = alerts.count { !it.triggered }
    val notifSummary = when {
        !hasNotificationPermission && (notificationPrefs.anySignalEnabled || notificationPrefs.backgroundChecksEnabled || activeAlertCount > 0) ->
            "Permission needed"
        !notificationPrefs.anySignalEnabled && !notificationPrefs.backgroundChecksEnabled ->
            "Off · Opt-in signal & background checks"
        else -> buildString {
            val rules = notificationPrefs.enabledRuleCount
            append(if (rules > 0) "$rules rule(s)" else "Price only")
            if (notificationPrefs.flaggedOnly && rules > 0) append(" · Flagged")
            if (notificationPrefs.backgroundChecksEnabled) append(" · BG 15m")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DvColors.BgCanvas),
    ) {
        // Clean minimalist header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(DvColors.BgSurface)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Profile",
                color = DvColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "v1.0.0",
                color = DvColors.TextMuted,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
        HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Appearance segmented bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DvColors.BgSurface)
                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Text(
                    text = "Appearance",
                    color = DvColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BgElevated)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val sel = mode == themeMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (sel) DvColors.BgSurface else DvColors.BgElevated)
                                .border(
                                    if (sel) 1.dp else 0.dp,
                                    if (sel) DvColors.Hairline else DvColors.BgElevated,
                                    RoundedCornerShape(6.dp),
                                )
                                .clickable { onThemeModeChange(mode) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mode.label,
                                color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                                fontSize = 12.5.sp,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }

            // Grouped Settings Rows (clean hub — details open inside sheets!)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DvColors.BgSurface)
                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(10.dp)),
            ) {
                SettingsRow(
                    iconRes = R.drawable.ic_key,
                    title = "API Keys",
                    subtitle = if (configuredCount > 0) "$configuredCount provider(s) configured · Encrypted locally" else "Optional · Core markets work without keys",
                    onClick = { showApiKeysSheet = true },
                )
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(start = 48.dp))
                SettingsRow(
                    iconRes = R.drawable.ic_settings_gear,
                    title = "Notifications",
                    subtitle = notifSummary,
                    onClick = { showNotificationsSheet = true },
                )
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(start = 48.dp))
                SettingsRow(
                    iconRes = R.drawable.ic_bell,
                    title = "Price Alerts & History",
                    subtitle = when {
                        alerts.isEmpty() && alertHistory.isEmpty() -> "No alerts set"
                        activeAlertCount > 0 -> "$activeAlertCount watching · ${alertHistory.size} history"
                        else -> "${alerts.size} alerts · ${alertHistory.size} history"
                    },
                    onClick = { showAlertsSheet = true },
                )
            }

            // Backup & Restore compact card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DvColors.BgSurface)
                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_backup),
                        contentDescription = null,
                        tint = DvColors.TextSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text("Backup & Restore", color = DvColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        Text("Watchlists, drawings, settings & alerts (API keys excluded)", color = DvColors.TextSecondary, fontSize = 11.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(DvColors.BgElevated)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
                            .clickable(onClick = onExportBackup)
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Export JSON", color = DvColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(DvColors.BgElevated)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
                            .clickable(onClick = onImportBackup)
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Import JSON", color = DvColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                }
                if (!backupStatus.isNullOrBlank()) {
                    Text(backupStatus, color = DvColors.TextSecondary, fontSize = 11.sp)
                }
            }

            // Minimal About card with GPL-3.0 source repository link (gray underlined, never blue)
            val uriHandler = LocalUriHandler.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DvColors.BgSurface)
                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_info),
                        contentDescription = "About OpenChart",
                        tint = DvColors.TextMuted,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("OpenChart", color = DvColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Open-source charting engine · Rust + Jetpack Compose", color = DvColors.TextSecondary, fontSize = 11.sp)
                    }
                    Text(
                        text = "GPL-3.0",
                        color = DvColors.TextSecondary,
                        fontSize = 10.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(DvColors.BgElevated)
                            .border(1.dp, DvColors.Hairline, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = "Source code: github.com/anisarzoo/OpenChart",
                    color = DvColors.TextSecondary,
                    fontSize = 11.sp,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier
                        .padding(start = 28.dp)
                        .clickable { uriHandler.openUri("https://github.com/anisarzoo/OpenChart") },
                )
            }
        }
    }

    if (showApiKeysSheet) {
        ApiKeysSheet(
            savedCmcKey = savedCmcKey,
            savedTiingoKey = savedTiingoKey,
            savedAlpacaKeys = savedAlpacaKeys,
            savedOandaKeys = savedOandaKeys,
            onSaveApiKey = onSaveApiKey,
            onDismiss = { showApiKeysSheet = false },
        )
    }

    if (showNotificationsSheet) {
        NotificationsSheet(
            prefs = notificationPrefs,
            hasPermission = hasNotificationPermission,
            onPrefsChange = onNotificationPrefsChange,
            onRequestPermission = onRequestNotificationPermission,
            onDismiss = { showNotificationsSheet = false },
        )
    }

    if (showAlertsSheet) {
        PriceAlertsManagerSheet(
            alerts = alerts,
            history = alertHistory,
            onRearmAlert = onRearmAlert,
            onDeleteAlert = onDeleteAlert,
            onClearHistory = onClearAlertHistory,
            onOpenTarget = { target ->
                showAlertsSheet = false
                onOpenChartTarget(target)
            },
            onDismiss = { showAlertsSheet = false },
        )
    }
}

@Composable
private fun SettingsRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = DvColors.TextSecondary,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, color = DvColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = DvColors.TextSecondary, fontSize = 11.5.sp)
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = DvColors.TextMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ApiKeysSheet(
    savedCmcKey: String,
    savedTiingoKey: String,
    savedAlpacaKeys: Pair<String, String>,
    savedOandaKeys: Pair<String, String>,
    onSaveApiKey: (provider: String, keyA: String, keyB: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var cmc by remember(savedCmcKey) { mutableStateOf(savedCmcKey) }
    var tiingo by remember(savedTiingoKey) { mutableStateOf(savedTiingoKey) }
    var alpacaId by remember(savedAlpacaKeys) { mutableStateOf(savedAlpacaKeys.first) }
    var alpacaSecret by remember(savedAlpacaKeys) { mutableStateOf(savedAlpacaKeys.second) }
    var oandaToken by remember(savedOandaKeys) { mutableStateOf(savedOandaKeys.first) }
    var oandaAccountId by remember(savedOandaKeys) { mutableStateOf(savedOandaKeys.second) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DvColors.BgSurface,
        contentColor = DvColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = DvColors.TextMuted.copy(alpha = 0.45f),
                width = 36.dp,
                height = 4.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 650.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    LockIcon(locked = true, color = DvColors.TextSecondary, size = 15.dp)
                    Text("API Keys", color = DvColors.TextPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = "Done",
                    color = DvColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Binance, Bybit, OKX, Hyperliquid, Yahoo Finance & Polymarket work without keys. Keys saved below are encrypted via Android Keystore and excluded from cloud backups.",
                    color = DvColors.TextSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                )

                SecretKeyInput("CoinMarketCap API Key", cmc, "Paste CMC key...") {
                    cmc = it; onSaveApiKey("cmc", it, "")
                }
                SecretKeyInput("Tiingo API Token", tiingo, "Paste Tiingo token...") {
                    tiingo = it; onSaveApiKey("tiingo", it, "")
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                SecretKeyInput("Alpaca API Key ID", alpacaId, "Paste Alpaca key ID...") {
                    alpacaId = it; onSaveApiKey("alpaca", alpacaId, alpacaSecret)
                }
                SecretKeyInput("Alpaca Secret Key", alpacaSecret, "Paste Alpaca secret...") {
                    alpacaSecret = it; onSaveApiKey("alpaca", alpacaId, alpacaSecret)
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                SecretKeyInput("OANDA API Token", oandaToken, "Paste OANDA forex token...") {
                    oandaToken = it; onSaveApiKey("oanda", oandaToken, oandaAccountId)
                }
                SecretKeyInput("OANDA Account ID", oandaAccountId, "Optional account ID...", maskByDefault = false) {
                    oandaAccountId = it; onSaveApiKey("oanda", oandaToken, oandaAccountId)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotificationsSheet(
    prefs: NotificationPrefs,
    hasPermission: Boolean,
    onPrefsChange: (NotificationPrefs) -> Unit,
    onRequestPermission: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cooldownOptions = listOf(0 to "0m", 15 to "15m", 60 to "1h", 240 to "4h", 1440 to "24h")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DvColors.BgSurface,
        contentColor = DvColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = DvColors.TextMuted.copy(alpha = 0.45f),
                width = 36.dp,
                height = 4.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 660.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Notifications", color = DvColors.TextPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "Done",
                    color = DvColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!hasPermission) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .border(1.dp, DvColors.OrangeFast.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("System notifications blocked", color = DvColors.OrangeFast, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("Allow permission to receive price & signal alerts.", color = DvColors.TextSecondary, fontSize = 11.sp)
                        }
                        Text(
                            text = "Allow",
                            color = DvColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(DvColors.BgSurface)
                                .border(1.dp, DvColors.Hairline, RoundedCornerShape(6.dp))
                                .clickable(onClick = onRequestPermission)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }

                Text(
                    text = "Signal alerts are strictly opt-in and trigger only on confirmed bar closes to avoid mid-candle spam.",
                    color = DvColors.TextSecondary,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DvColors.BgElevated)
                        .border(1.dp, DvColors.Hairline, RoundedCornerShape(10.dp)),
                ) {
                    NotifToggleRow(
                        title = "Buy Consensus Signals",
                        subtitle = "Closed-bar bullish multi-indicator signal",
                        checked = prefs.enableBuySignals,
                        onCheckedChange = { onPrefsChange(prefs.copy(enableBuySignals = it)) },
                    )
                    HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(horizontal = 12.dp))
                    NotifToggleRow(
                        title = "Sell Consensus Signals",
                        subtitle = "Closed-bar bearish multi-indicator signal",
                        checked = prefs.enableSellSignals,
                        onCheckedChange = { onPrefsChange(prefs.copy(enableSellSignals = it)) },
                    )
                    HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(horizontal = 12.dp))
                    NotifToggleRow(
                        title = "RSI Overbought / Oversold",
                        subtitle = "Closed-bar crossing above OB or below OS",
                        checked = prefs.enableRsiExtreme,
                        onCheckedChange = { onPrefsChange(prefs.copy(enableRsiExtreme = it)) },
                    )
                    HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(horizontal = 12.dp))
                    NotifToggleRow(
                        title = "Order Block Tap",
                        subtitle = "Closed bar touches an unmitigated OB zone",
                        checked = prefs.enableOrderBlockTap,
                        onCheckedChange = { onPrefsChange(prefs.copy(enableOrderBlockTap = it)) },
                    )
                    HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(horizontal = 12.dp))
                    NotifToggleRow(
                        title = "Pattern Breakout",
                        subtitle = "Major chart pattern breakout confirmed",
                        checked = prefs.enablePatternBreakout,
                        onCheckedChange = { onPrefsChange(prefs.copy(enablePatternBreakout = it)) },
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DvColors.BgElevated)
                        .border(1.dp, DvColors.Hairline, RoundedCornerShape(10.dp)),
                ) {
                    NotifToggleRow(
                        title = "Flagged Symbols Only",
                        subtitle = "Check signals only on bookmarked/flagged tickers",
                        checked = prefs.flaggedOnly,
                        onCheckedChange = { onPrefsChange(prefs.copy(flaggedOnly = it)) },
                    )
                    HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(horizontal = 12.dp))
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Cooldown per rule", color = DvColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(
                                text = cooldownOptions.firstOrNull { it.first == prefs.cooldownMinutes }?.second ?: "${prefs.cooldownMinutes}m",
                                color = DvColors.TextSecondary,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            cooldownOptions.forEach { (mins, label) ->
                                val sel = prefs.cooldownMinutes == mins
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (sel) DvColors.BgSurface else DvColors.BgCanvas)
                                        .border(1.dp, if (sel) DvColors.TextSecondary else DvColors.Hairline, RoundedCornerShape(6.dp))
                                        .clickable { onPrefsChange(prefs.copy(cooldownMinutes = mins)) }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                                        fontSize = 11.5.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(DvColors.BgElevated)
                        .border(1.dp, DvColors.Hairline, RoundedCornerShape(10.dp)),
                ) {
                    NotifToggleRow(
                        title = "Background Checks (15 min)",
                        subtitle = "Periodic WorkManager scan while app is closed",
                        checked = prefs.backgroundChecksEnabled,
                        onCheckedChange = { onPrefsChange(prefs.copy(backgroundChecksEnabled = it)) },
                    )
                    Text(
                        text = "Android may delay background checks during Doze or battery saver mode. Scans price alerts plus up to 6 watchlist symbols per pass.",
                        color = DvColors.TextMuted,
                        fontSize = 10.5.sp,
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun NotifToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(text = title, color = DvColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = DvColors.TextSecondary, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DvColors.BgCanvas,
                checkedTrackColor = DvColors.Bull,
                uncheckedThumbColor = DvColors.TextSecondary,
                uncheckedTrackColor = DvColors.BgCanvas,
                uncheckedBorderColor = DvColors.Hairline,
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PriceAlertsManagerSheet(
    alerts: List<PriceAlert>,
    history: List<AlertHistoryEntry>,
    onRearmAlert: (String) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onClearHistory: () -> Unit,
    onOpenTarget: (ChartOpenTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val dateFmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.US) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = DvColors.BgSurface,
        contentColor = DvColors.TextPrimary,
        dragHandle = {
            BottomSheetDefaults.DragHandle(
                color = DvColors.TextMuted.copy(alpha = 0.45f),
                width = 36.dp,
                height = 4.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Alerts & History", color = DvColors.TextPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (selectedTab == 1 && history.isNotEmpty()) {
                        Text(
                            text = "Clear",
                            color = DvColors.Bear,
                            fontSize = 12.5.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onClearHistory)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = "Done",
                        color = DvColors.TextSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(DvColors.BgElevated)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                listOf("Active (${alerts.size})", "History (${history.size})").forEachIndexed { idx, label ->
                    val sel = selectedTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (sel) DvColors.BgSurface else DvColors.BgElevated)
                            .border(
                                if (sel) 1.dp else 0.dp,
                                if (sel) DvColors.Hairline else DvColors.BgElevated,
                                RoundedCornerShape(6.dp),
                            )
                            .clickable { selectedTab = idx }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                            fontSize = 12.5.sp,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                }
            }

            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            if (selectedTab == 0) {
                if (alerts.isEmpty()) {
                    Text(
                        text = "No alerts yet. Add one from the Chart crosshair (+) button, Chart Settings (···), or any Watchlist row menu. Drag orange alert lines on the chart to adjust.",
                        color = DvColors.TextSecondary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        alerts.forEach { alert ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(DvColors.BgElevated)
                                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
                                    .clickable {
                                        onOpenTarget(ChartOpenTarget(alert.sourceSlug, alert.symbol, null))
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${alert.symbol} ${if (alert.above) "≥" else "≤"} ${Formatters.formatPrice(alert.targetPrice)}",
                                        color = if (alert.triggered) DvColors.OrangeFast else DvColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = "${alert.sourceSlug} · ${if (alert.triggered) "Triggered" else "Watching"}",
                                        color = DvColors.TextSecondary,
                                        fontSize = 11.sp,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (alert.triggered) {
                                        Text(
                                            text = "Re-arm",
                                            color = DvColors.Bull,
                                            fontSize = 12.sp,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .clickable { onRearmAlert(alert.id) }
                                                .padding(horizontal = 6.dp, vertical = 3.dp),
                                        )
                                    }
                                    Text(
                                        text = "Delete",
                                        color = DvColors.Bear,
                                        fontSize = 12.sp,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .clickable { onDeleteAlert(alert.id) }
                                            .padding(horizontal = 6.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (history.isEmpty()) {
                    Text(
                        text = "Triggered price alerts and opt-in signal events appear here. Tap any entry to jump straight to its chart.",
                        color = DvColors.TextSecondary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        history.forEach { entry ->
                            val dotColor = when (entry.type) {
                                SignalAlertType.PRICE -> DvColors.OrangeFast
                                SignalAlertType.CONSENSUS_BUY, SignalAlertType.RSI_OVERSOLD -> DvColors.Bull
                                SignalAlertType.CONSENSUS_SELL, SignalAlertType.RSI_OVERBOUGHT -> DvColors.Bear
                                SignalAlertType.ORDER_BLOCK_TAP -> DvColors.TextSecondary
                                SignalAlertType.PATTERN_BREAKOUT -> DvColors.GoldPattern
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(DvColors.BgElevated)
                                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(8.dp))
                                    .clickable {
                                        onOpenTarget(
                                            ChartOpenTarget(
                                                sourceSlug = entry.sourceSlug,
                                                symbol = entry.symbol,
                                                timeframe = entry.timeframe.takeIf { it.isNotBlank() },
                                            ),
                                        )
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = entry.title,
                                            color = DvColors.TextPrimary,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                                        )
                                        Text(
                                            text = dateFmt.format(Date(entry.timestampMs)),
                                            color = DvColors.TextMuted,
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Monospace,
                                        )
                                    }
                                    Text(
                                        text = entry.message,
                                        color = DvColors.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SecretKeyInput(
    label: String,
    value: String,
    placeholder: String,
    maskByDefault: Boolean = true,
    onValueChange: (String) -> Unit,
) {
    var revealed by remember { mutableStateOf(!maskByDefault) }
    val configured = value.isNotBlank()

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, color = DvColors.TextSecondary, fontSize = 11.5.sp)
            Text(
                text = if (configured) "Saved" else "Not set",
                color = if (configured) DvColors.Bull else DvColors.TextMuted,
                fontSize = 10.5.sp,
                fontWeight = if (configured) FontWeight.Medium else FontWeight.Normal,
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(7.dp))
                .background(DvColors.BgElevated)
                .border(1.dp, DvColors.Hairline, RoundedCornerShape(7.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(text = placeholder, color = DvColors.TextMuted, fontSize = 12.sp)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    visualTransformation = if (revealed) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Password,
                    ),
                    cursorBrush = SolidColor(DvColors.TextPrimary),
                    textStyle = TextStyle(
                        color = DvColors.TextPrimary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (maskByDefault) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .clickable { revealed = !revealed }
                        .padding(3.dp),
                ) {
                    EyeToggleIcon(
                        hidden = !revealed,
                        color = if (revealed) DvColors.TextPrimary else DvColors.TextSecondary,
                        size = 16.dp,
                    )
                }
            }
            if (configured) {
                Text(
                    text = "Clear",
                    color = DvColors.TextSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { onValueChange("") }
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                )
            }
        }
    }
}
