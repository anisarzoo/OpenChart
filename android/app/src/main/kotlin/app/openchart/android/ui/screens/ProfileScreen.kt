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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.openchart.android.R
import app.openchart.android.data.AppThemeMode
import app.openchart.android.data.PriceAlert
import app.openchart.android.ui.chart.Formatters
import app.openchart.android.ui.components.EyeToggleIcon
import app.openchart.android.ui.components.LockIcon
import app.openchart.android.ui.theme.DvColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    themeMode: AppThemeMode,
    alerts: List<PriceAlert>,
    backupStatus: String?,
    savedCmcKey: String,
    savedTiingoKey: String,
    savedAlpacaKeys: Pair<String, String>,
    savedOandaKeys: Pair<String, String>,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onRearmAlert: (String) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onSaveApiKey: (provider: String, keyA: String, keyB: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showApiKeysSheet by remember { mutableStateOf(false) }
    var showAlertsSheet by remember { mutableStateOf(false) }

    val configuredCount = listOf(
        savedCmcKey.isNotBlank(),
        savedTiingoKey.isNotBlank(),
        savedAlpacaKeys.first.isNotBlank() && savedAlpacaKeys.second.isNotBlank(),
        savedOandaKeys.first.isNotBlank(),
    ).count { it }
    val activeAlertCount = alerts.count { !it.triggered }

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
                    iconRes = R.drawable.ic_bell,
                    title = "Price Alerts",
                    subtitle = when {
                        alerts.isEmpty() -> "No alerts set"
                        activeAlertCount > 0 -> "$activeAlertCount watching · ${alerts.size} total"
                        else -> "${alerts.size} triggered"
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

    if (showAlertsSheet) {
        PriceAlertsManagerSheet(
            alerts = alerts,
            onRearmAlert = onRearmAlert,
            onDeleteAlert = onDeleteAlert,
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
private fun PriceAlertsManagerSheet(
    alerts: List<PriceAlert>,
    onRearmAlert: (String) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onDismiss: () -> Unit,
) {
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
                .heightIn(max = 520.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Price Alerts (${alerts.size})", color = DvColors.TextPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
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

            if (alerts.isEmpty()) {
                Text(
                    text = "No alerts yet. Add one from the Chart crosshair (+) button, Chart Settings (···), or any Watchlist row menu.",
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
