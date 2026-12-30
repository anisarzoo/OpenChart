package app.openchart.android.ui.screens

import android.content.ClipData
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import app.openchart.android.data.CrashLogger
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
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
import app.openchart.android.ui.components.CompactToggle
import app.openchart.android.ui.components.EyeToggleIcon
import app.openchart.android.ui.components.FlatSheet
import app.openchart.android.ui.components.LockIcon
import app.openchart.android.ui.components.SheetHeader
import app.openchart.android.ui.components.SheetSectionLabel
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ProfileTabularMono = TextStyle(
    fontFamily = OpenChartMono,
    fontFeatureSettings = "tnum",
)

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
    var showDiagnosticsSheet by remember { mutableStateOf(false) }
    var showPrivacyLicensesSheet by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val appVersion = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "1.1.0" }
    }
    var lastCrashLog by remember(showDiagnosticsSheet) { mutableStateOf(CrashLogger.readLastCrash(context)) }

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
            "Off"
        else -> buildString {
            val rules = notificationPrefs.enabledRuleCount
            append(if (rules > 0) "$rules active" else "Price only")
            if (notificationPrefs.flaggedOnly && rules > 0) append(" · Flagged")
            if (notificationPrefs.backgroundChecksEnabled) append(" · 15m checks")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DvColors.BgCanvas),
    ) {
        // Clean flat header matching Watchlist & Explore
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
                text = appVersion,
                color = DvColors.TextMuted,
                style = ProfileTabularMono.copy(fontSize = 12.sp),
            )
        }
        HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
        ) {
            // Appearance section (borderless full-bleed surface)
            SectionHeader("APPEARANCE")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgSurface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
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
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (sel) DvColors.BgSurface else Color.Transparent)
                                .clickable { onThemeModeChange(mode) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = mode.label,
                                color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

            // Main settings list (flat TradingView-style rows, no outer card borders)
            SectionHeader("SETTINGS")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgSurface),
            ) {
                SettingsRow(
                    iconRes = R.drawable.ic_key,
                    title = "API Keys",
                    subtitle = if (configuredCount > 0) "Encrypted via Android Keystore" else "Not required for core markets",
                    badgeText = if (configuredCount > 0) "$configuredCount set" else null,
                    badgeColor = DvColors.Bull,
                    badgeBg = DvColors.BullSoft,
                    onClick = { showApiKeysSheet = true },
                )
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(start = 52.dp))
                SettingsRow(
                    iconRes = R.drawable.ic_settings_gear,
                    title = "Notifications",
                    subtitle = notifSummary,
                    badgeText = if (!hasNotificationPermission && (notificationPrefs.anySignalEnabled || notificationPrefs.backgroundChecksEnabled || activeAlertCount > 0)) "Allow" else null,
                    badgeColor = DvColors.OrangeFast,
                    badgeBg = DvColors.OrangeFast.copy(alpha = 0.14f),
                    onClick = { showNotificationsSheet = true },
                )
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(start = 52.dp))
                SettingsRow(
                    iconRes = R.drawable.ic_bell,
                    title = "Alerts & History",
                    subtitle = when {
                        alerts.isEmpty() && alertHistory.isEmpty() -> "No alerts"
                        activeAlertCount > 0 -> "$activeAlertCount active · ${alertHistory.size} history"
                        else -> "${alerts.size} alerts · ${alertHistory.size} history"
                    },
                    badgeText = if (activeAlertCount > 0) "$activeAlertCount" else null,
                    badgeColor = DvColors.TextPrimary,
                    badgeBg = DvColors.BgElevated,
                    onClick = { showAlertsSheet = true },
                )
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(start = 52.dp))
                SettingsRow(
                    iconRes = R.drawable.ic_info,
                    title = "Diagnostics",
                    subtitle = if (lastCrashLog != null) "Last crash log available" else "No crashes recorded",
                    badgeText = if (lastCrashLog != null) "Log" else null,
                    badgeColor = DvColors.Bear,
                    badgeBg = DvColors.BearSoft,
                    onClick = { showDiagnosticsSheet = true },
                )
            }
            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

            // Backup section
            SectionHeader("DATA")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgSurface)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_backup),
                        contentDescription = null,
                        tint = DvColors.TextSecondary,
                        modifier = Modifier.size(19.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("Backup & Restore", color = DvColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("Watchlists, drawings, settings and alerts", color = DvColors.TextSecondary, fontSize = 11.5.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable(onClick = onExportBackup),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Export", color = DvColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable(onClick = onImportBackup),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Import", color = DvColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (!backupStatus.isNullOrBlank()) {
                    Text(backupStatus, color = DvColors.TextSecondary, fontSize = 11.5.sp)
                }
            }
            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)

            // About section
            SectionHeader("ABOUT")
            val uriHandler = LocalUriHandler.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DvColors.BgSurface),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_info),
                            contentDescription = "About OpenChart",
                            tint = DvColors.TextMuted,
                            modifier = Modifier.size(19.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text("OpenChart", color = DvColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Open-source charting", color = DvColors.TextSecondary, fontSize = 11.5.sp)
                        }
                        Text(
                            text = "GPL-3.0",
                            color = DvColors.TextSecondary,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(DvColors.BgElevated)
                                .padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                    Text(
                        text = "github.com/anisarzoo/OpenChart",
                        color = DvColors.TextSecondary,
                        fontSize = 11.5.sp,
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier
                            .padding(start = 31.dp)
                            .clickable { uriHandler.openUri("https://github.com/anisarzoo/OpenChart") },
                    )
                }
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp, modifier = Modifier.padding(start = 52.dp))
                SettingsRow(
                    iconRes = R.drawable.ic_info,
                    title = "Privacy & Licenses",
                    subtitle = "Local-only data · Zero tracking · Open-source notices",
                    onClick = { showPrivacyLicensesSheet = true },
                )
            }
            HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
            Spacer(modifier = Modifier.height(20.dp))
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

    if (showDiagnosticsSheet) {
        DiagnosticsSheet(
            crashLog = lastCrashLog,
            onClear = {
                CrashLogger.clearLastCrash(context)
                lastCrashLog = null
            },
            onDismiss = { showDiagnosticsSheet = false },
        )
    }

    if (showPrivacyLicensesSheet) {
        PrivacyLicensesSheet(
            versionName = appVersion,
            onDismiss = { showPrivacyLicensesSheet = false },
        )
    }
}

@Composable
private fun PrivacyLicensesSheet(
    versionName: String,
    onDismiss: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetHeader(title = "Privacy & Licenses", onAction = onDismiss)
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LicenseSection(
                    heading = "PRIVACY",
                    body = "OpenChart has no account system, analytics SDKs, advertising, or crash-upload servers. Watchlists, drawings, alerts, custom intervals, and diagnostics stay strictly on this device. Optional API keys are encrypted with Android Keystore and excluded from backups and exports.",
                )
                LicenseSection(
                    heading = "NETWORK REQUESTS",
                    body = "Market data is fetched directly from public endpoints (Binance, Bybit, OKX, Hyperliquid, Yahoo Finance, and Polymarket) and only from user-configured providers when you add a key (CoinMarketCap, Tiingo, Alpaca, OANDA).",
                )
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                LicenseSection(
                    heading = "OPEN-SOURCE LICENSE · v$versionName",
                    body = "Licensed under GNU General Public License v3.0 (GPL-3.0-only). Core charting and market adapters build on upstream open-source DegenView.",
                )
                Text(
                    text = "Source: github.com/anisarzoo/OpenChart",
                    color = DvColors.TextSecondary,
                    fontSize = 12.sp,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable {
                        uriHandler.openUri("https://github.com/anisarzoo/OpenChart")
                    },
                )
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                LicenseSection(
                    heading = "THIRD-PARTY NOTICES",
                    body = "• Inter & JetBrains Mono — SIL Open Font License 1.1\n" +
                        "• AndroidX, Jetpack Compose, Glance & WorkManager — Apache License 2.0\n" +
                        "• Rust crates (ureq, rustls, tungstenite, serde, serde_json, chrono) — MIT / Apache-2.0",
                )
            }
        }
    }
}

@Composable
private fun LicenseSection(heading: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = heading,
            color = DvColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
        )
        Text(
            text = body,
            color = DvColors.TextSecondary,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
        )
    }
}

@Composable
private fun DiagnosticsSheet(
    crashLog: String?,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(2000L)
            copied = false
        }
    }

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SheetHeader(title = "Diagnostics", onAction = onDismiss)
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)
            if (crashLog.isNullOrBlank()) {
                Text(
                    text = "No crashes recorded on this device. Logs stay local and are never uploaded.",
                    color = DvColors.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable {
                                scope.launch {
                                    clipboard.setClipEntry(
                                        ClipEntry(ClipData.newPlainText("OpenChart Crash Log", crashLog)),
                                    )
                                    copied = true
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (copied) "Copied" else "Copy Log",
                            color = if (copied) DvColors.Bull else DvColors.TextPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .clickable(onClick = onClear),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Clear", color = DvColors.Bear, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BgElevated)
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(
                        text = crashLog,
                        color = DvColors.TextSecondary,
                        style = ProfileTabularMono.copy(fontSize = 10.5.sp, lineHeight = 15.sp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        color = DvColors.TextMuted,
        fontSize = 10.5.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 16.dp, top = 18.dp, bottom = 7.dp),
    )
}

@Composable
private fun SettingsRow(
    @DrawableRes iconRes: Int,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    badgeColor: Color = DvColors.TextSecondary,
    badgeBg: Color = DvColors.BgElevated,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = DvColors.TextSecondary,
            modifier = Modifier.size(19.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, color = DvColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                color = DvColors.TextSecondary,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (badgeText != null) {
            Text(
                text = badgeText,
                color = badgeColor,
                style = ProfileTabularMono.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(badgeBg)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = DvColors.TextMuted,
            modifier = Modifier.size(17.dp),
        )
    }
}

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

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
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
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Done",
                        color = DvColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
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

@Composable
private fun NotificationsSheet(
    prefs: NotificationPrefs,
    hasPermission: Boolean,
    onPrefsChange: (NotificationPrefs) -> Unit,
    onRequestPermission: () -> Unit,
    onDismiss: () -> Unit,
) {
    val cooldownOptions = listOf(0 to "0m", 15 to "15m", 60 to "1h", 240 to "4h", 1440 to "24h")

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Notifications", color = DvColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Done",
                        color = DvColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (!hasPermission) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.OrangeFast.copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Notifications are off", color = DvColors.OrangeFast, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("Allow permission to receive alerts.", color = DvColors.TextSecondary, fontSize = 11.sp)
                        }
                        Box(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(DvColors.BgElevated)
                                .clickable(onClick = onRequestPermission)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Allow",
                                color = DvColors.TextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                SheetSectionLabel("SIGNALS · CANDLE CLOSE ONLY")
                NotifToggleRow(
                    title = "Buy signals",
                    subtitle = "Bullish multi-indicator close",
                    checked = prefs.enableBuySignals,
                    onCheckedChange = { onPrefsChange(prefs.copy(enableBuySignals = it)) },
                )
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                NotifToggleRow(
                    title = "Sell signals",
                    subtitle = "Bearish multi-indicator close",
                    checked = prefs.enableSellSignals,
                    onCheckedChange = { onPrefsChange(prefs.copy(enableSellSignals = it)) },
                )
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                NotifToggleRow(
                    title = "RSI extremes",
                    subtitle = "Crossing above overbought or below oversold",
                    checked = prefs.enableRsiExtreme,
                    onCheckedChange = { onPrefsChange(prefs.copy(enableRsiExtreme = it)) },
                )
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                NotifToggleRow(
                    title = "Order block tap",
                    subtitle = "Price touches an active zone",
                    checked = prefs.enableOrderBlockTap,
                    onCheckedChange = { onPrefsChange(prefs.copy(enableOrderBlockTap = it)) },
                )
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                NotifToggleRow(
                    title = "Pattern breakout",
                    subtitle = "Confirmed chart pattern break",
                    checked = prefs.enablePatternBreakout,
                    onCheckedChange = { onPrefsChange(prefs.copy(enablePatternBreakout = it)) },
                )

                SheetSectionLabel("FILTERS")
                NotifToggleRow(
                    title = "Flagged symbols only",
                    subtitle = "Ignore unflagged watchlist tickers",
                    checked = prefs.flaggedOnly,
                    onCheckedChange = { onPrefsChange(prefs.copy(flaggedOnly = it)) },
                )
                HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                Column(
                    modifier = Modifier.padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Cooldown", color = DvColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                        Text(
                            text = cooldownOptions.firstOrNull { it.first == prefs.cooldownMinutes }?.second ?: "${prefs.cooldownMinutes}m",
                            color = DvColors.TextSecondary,
                            style = ProfileTabularMono.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BgElevated)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        cooldownOptions.forEach { (mins, label) ->
                            val sel = prefs.cooldownMinutes == mins
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sel) DvColors.BgSurface else Color.Transparent)
                                    .clickable { onPrefsChange(prefs.copy(cooldownMinutes = mins)) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                                    style = ProfileTabularMono.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                )
                            }
                        }
                    }
                }

                SheetSectionLabel("BACKGROUND")
                NotifToggleRow(
                    title = "Check in background",
                    subtitle = "Checks roughly every 15 min when closed",
                    checked = prefs.backgroundChecksEnabled,
                    onCheckedChange = { onPrefsChange(prefs.copy(backgroundChecksEnabled = it)) },
                )
                Text(
                    text = "Battery saving may delay checks. Scans price alerts plus up to 6 symbols per pass.",
                    color = DvColors.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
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
            .padding(vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, color = DvColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Text(text = subtitle, color = DvColors.TextSecondary, fontSize = 11.sp)
        }
        CompactToggle(checked = checked, onCheckedChange = onCheckedChange)
    }
}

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

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Alerts & History", color = DvColors.TextPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (selectedTab == 1 && history.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 44.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onClearHistory)
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Clear",
                                color = DvColors.Bear,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Done",
                            color = DvColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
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
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (sel) DvColors.BgSurface else Color.Transparent)
                            .clickable { selectedTab = idx },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary,
                            style = ProfileTabularMono.copy(
                                fontSize = 12.5.sp,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            ),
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
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        alerts.forEachIndexed { idx, alert ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onOpenTarget(ChartOpenTarget(alert.sourceSlug, alert.symbol, null))
                                    }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (alert.triggered) DvColors.OrangeFast else DvColors.Bull),
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "${alert.symbol} ${if (alert.above) "≥" else "≤"} ${Formatters.formatPrice(alert.targetPrice)}",
                                            color = if (alert.triggered) DvColors.OrangeFast else DvColors.TextPrimary,
                                            style = ProfileTabularMono.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${alert.sourceSlug} · ${if (alert.triggered) "Triggered" else "Watching"}",
                                            color = DvColors.TextSecondary,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(0.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (alert.triggered) {
                                        Box(
                                            modifier = Modifier
                                                .heightIn(min = 44.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { onRearmAlert(alert.id) }
                                                .padding(horizontal = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "Re-arm",
                                                color = DvColors.Bull,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 44.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onDeleteAlert(alert.id) }
                                            .padding(horizontal = 8.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "Delete",
                                            color = DvColors.Bear,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                            }
                            if (idx < alerts.lastIndex) HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
                        }
                    }
                }
            } else {
                if (history.isEmpty()) {
                    Text(
                        text = "Triggered alerts appear here. Tap any row to open its chart.",
                        color = DvColors.TextSecondary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        history.forEachIndexed { idx, entry ->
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
                                    .clickable {
                                        onOpenTarget(
                                            ChartOpenTarget(
                                                sourceSlug = entry.sourceSlug,
                                                symbol = entry.symbol,
                                                timeframe = entry.timeframe.takeIf { it.isNotBlank() },
                                            ),
                                        )
                                    }
                                    .padding(vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(11.dp),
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
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                                        )
                                        Text(
                                            text = dateFmt.format(Date(entry.timestampMs)),
                                            color = DvColors.TextMuted,
                                            style = ProfileTabularMono.copy(fontSize = 10.sp),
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
                            if (idx < history.lastIndex) HorizontalDivider(color = DvColors.GridLine, thickness = 1.dp)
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
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(DvColors.BgElevated)
                .padding(start = 11.dp, end = if (maskByDefault || configured) 2.dp else 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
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
                    textStyle = ProfileTabularMono.copy(
                        color = DvColors.TextPrimary,
                        fontSize = 12.sp,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (maskByDefault) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { revealed = !revealed },
                    contentAlignment = Alignment.Center,
                ) {
                    EyeToggleIcon(
                        hidden = !revealed,
                        color = if (revealed) DvColors.TextPrimary else DvColors.TextSecondary,
                        size = 16.dp,
                    )
                }
            }
            if (configured) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onValueChange("") }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Clear",
                        color = DvColors.TextSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}
