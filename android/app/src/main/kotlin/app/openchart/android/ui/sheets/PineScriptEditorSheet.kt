package app.openchart.android.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.openchart.android.data.ActivePineScript
import app.openchart.android.data.PineInputSchema
import app.openchart.android.data.PineValidationResult
import app.openchart.android.data.UserPineScript
import app.openchart.android.ui.components.CompactToggle
import app.openchart.android.ui.components.FlatPillTap
import app.openchart.android.ui.components.FlatSheet
import app.openchart.android.ui.components.SheetHeader
import app.openchart.android.ui.components.SheetSectionLabel
import app.openchart.android.ui.components.flatClickable
import app.openchart.android.ui.theme.DvColors
import app.openchart.android.ui.theme.OpenChartMono
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

private val PineEditorMono = TextStyle(
    fontFamily = OpenChartMono,
    fontFeatureSettings = "tnum",
)

private val PINE_INPUT_COLORS = listOf(
    0xFFD4A373L,
    0xFFF59E0BL,
    0xFFA78BFAL,
    0xFF089981L,
    0xFFF23645L,
    0xFFA0A8B4L,
    0xFFE8ECF2L,
)

private val STARTER_TEMPLATES = listOf(
    "EMA Cross" to """//@version=6
indicator("EMA Cross", overlay=true)
fast = input.int(9, "Fast EMA", minval=2)
slow = input.int(21, "Slow EMA", minval=2)
f = ta.ema(close, fast)
s = ta.ema(close, slow)
plot(f, "Fast", color=#F59E0B, linewidth=2)
plot(s, "Slow", color=#A0A8B4, linewidth=2)
plotshape(ta.crossover(f, s), "Buy", shape.triangleup, location.belowbar, #089981, text="BUY")
plotshape(ta.crossunder(f, s), "Sell", shape.triangledown, location.abovebar, #F23645, text="SELL")
""",
    "Hull MA" to """//@version=6
indicator("Hull MA", overlay=true)
len = input.int(20, "Length", minval=2)
h = ta.hma(close, len)
plot(h, "HMA", color=h >= h[1] ? #089981 : #F23645, linewidth=2)
""",
    "Z-Score" to """//@version=6
indicator("Price Z-Score", overlay=false)
len = input.int(20, "Length", minval=5)
basis = ta.sma(close, len)
dev = ta.stdev(close, len)
z = dev > 0 ? (close - basis) / dev : 0
plot(z, "Z", color=#D4A373, linewidth=2)
hline(2.0, "High", color=#F23645)
hline(0.0, "Mid", color=#787B86)
hline(-2.0, "Low", color=#089981)
""",
)

@Composable
fun PineScriptEditorSheet(
    existing: UserPineScript?,
    onValidate: suspend (String) -> Result<PineValidationResult>,
    onSave: (existingId: String?, name: String, source: String, overlay: Boolean) -> Unit,
    onDelete: ((String) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var code by remember(existing?.id) {
        mutableStateOf(existing?.source ?: STARTER_TEMPLATES.first().second)
    }
    var validation by remember { mutableStateOf<PineValidationResult?>(null) }
    var checking by remember { mutableStateOf(false) }

    fun runCheck(saveIfValid: Boolean) {
        if (checking) return
        checking = true
        scope.launch {
            val res = onValidate(code)
            checking = false
            res.onSuccess { v ->
                validation = v
                if (name.isBlank() && v.title.isNotBlank()) name = v.title
                if (saveIfValid && v.valid) {
                    val resolvedName = name.ifBlank { v.title.ifBlank { "Untitled Script" } }
                    onSave(existing?.id, resolvedName, code, v.overlay)
                    onDismiss()
                }
            }.onFailure { err ->
                validation = PineValidationResult(
                    valid = false,
                    title = name.ifBlank { "Script" },
                    shortTitle = "Script",
                    overlay = false,
                    inputs = emptyList(),
                    diagnostics = listOf(
                        app.openchart.android.data.PineDiagnostic(
                            severity = "error",
                            code = "ERR",
                            message = err.message ?: "Compile check failed",
                            line = 0,
                            column = 0,
                        ),
                    ),
                )
            }
        }
    }

    FlatSheet(onDismiss = onDismiss, maxHeightFraction = 0.94f) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetHeader(
                title = if (existing != null) "Edit Script" else "New Pine Script",
                actionLabel = "Close",
                onAction = onDismiss,
            )

            // Script name
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 42.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(DvColors.BgElevated)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (name.isEmpty()) {
                        Text("Script name (auto-filled from indicator())", color = DvColors.TextMuted, fontSize = 12.5.sp)
                    }
                    BasicTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        cursorBrush = SolidColor(DvColors.TextPrimary),
                        textStyle = TextStyle(color = DvColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (existing == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    STARTER_TEMPLATES.forEach { (label, src) ->
                        FlatPillTap(
                            onClick = {
                                code = src
                                validation = null
                                name = label
                            },
                            minHeight = 36.dp,
                            backgroundColor = DvColors.BgElevated,
                            pressedBackgroundColor = DvColors.BgHover,
                            pillPaddingHorizontal = 10.dp,
                            pillPaddingVertical = 5.dp,
                        ) {
                            Text(label, color = DvColors.TextSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            // Code editor area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(min = 180.dp, max = 360.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DvColors.BgCanvas)
                    .border(1.dp, DvColors.Hairline, RoundedCornerShape(10.dp))
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState())
                    .padding(12.dp),
            ) {
                BasicTextField(
                    value = code,
                    onValueChange = {
                        code = it
                        validation = null
                    },
                    cursorBrush = SolidColor(DvColors.TextPrimary),
                    textStyle = PineEditorMono.copy(
                        color = DvColors.TextPrimary,
                        fontSize = 11.5.sp,
                        lineHeight = 16.5.sp,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            validation?.let { v ->
                if (v.valid) {
                    Text(
                        text = "✓ Valid · ${if (v.overlay) "Overlay" else "Sub-pane"} · ${v.inputs.size} input(s)",
                        color = DvColors.Bull,
                        style = PineEditorMono.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                    )
                } else {
                    val errText = v.diagnostics.firstOrNull { it.severity == "error" } ?: v.diagnostics.firstOrNull()
                    if (errText != null) {
                        val loc = if (errText.line > 0) "L${errText.line}: " else ""
                        Text(
                            text = "✗ $loc${errText.message}",
                            color = DvColors.Bear,
                            style = PineEditorMono.copy(fontSize = 11.sp),
                            maxLines = 3,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (existing != null && onDelete != null) {
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .flatClickable {
                                onDelete(existing.id)
                                onDismiss()
                            }
                            .clip(RoundedCornerShape(8.dp))
                            .background(DvColors.BearSoft)
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Delete", color = DvColors.Bear, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .flatClickable(enabled = !checking) { runCheck(saveIfValid = false) }
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BgElevated)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (checking) "..." else "Check", color = DvColors.TextPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .flatClickable(enabled = !checking) { runCheck(saveIfValid = true) }
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.TextPrimary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Save & Add", color = DvColors.BgCanvas, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun PineScriptInputsSheet(
    script: ActivePineScript,
    inputs: List<PineInputSchema>,
    onApply: (inputsJson: String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val initialObj = remember(script.inputsJson) {
        runCatching { JSONObject(script.inputsJson) }.getOrDefault(JSONObject())
    }
    var draft by remember(script.id, script.inputsJson) {
        mutableStateOf(
            buildMap<String, Any?> {
                inputs.forEach { inp ->
                    if (initialObj.has(inp.id)) {
                        put(inp.id, initialObj.opt(inp.id))
                    } else {
                        put(inp.id, inp.defaultValue)
                    }
                }
            },
        )
    }

    FlatSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetHeader(title = script.name, onAction = onDismiss)
            HorizontalDivider(color = DvColors.Hairline, thickness = 1.dp)

            if (inputs.isEmpty()) {
                Text(
                    text = "This script has no configurable inputs.",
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SheetSectionLabel("INPUTS")
                    inputs.forEach { inp ->
                        val cur = draft[inp.id]
                        when (inp.kind) {
                            "bool" -> {
                                val b = cur as? Boolean ?: false
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .flatClickable { draft = draft + (inp.id to !b) },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(inp.title, color = DvColors.TextPrimary, fontSize = 13.sp)
                                    CompactToggle(checked = b) { draft = draft + (inp.id to it) }
                                }
                            }
                            "int" -> {
                                val iVal = (cur as? Number)?.toInt() ?: (inp.defaultValue as? Number)?.toInt() ?: 10
                                val minV = inp.min?.toInt() ?: 1
                                val maxV = inp.max?.toInt() ?: 500
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(inp.title, color = DvColors.TextSecondary, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minWidth = 42.dp, minHeight = 38.dp)
                                                .flatClickable(enabled = iVal > minV) { draft = draft + (inp.id to (iVal - 1)) }
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(DvColors.BgElevated),
                                            contentAlignment = Alignment.Center,
                                        ) { Text("−", color = DvColors.TextPrimary, fontSize = 16.sp) }
                                        Text(
                                            iVal.toString(),
                                            color = DvColors.TextPrimary,
                                            style = PineEditorMono.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                            modifier = Modifier.sizeIn(minWidth = 36.dp),
                                            textAlign = TextAlign.Center,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minWidth = 42.dp, minHeight = 38.dp)
                                                .flatClickable(enabled = iVal < maxV) { draft = draft + (inp.id to (iVal + 1)) }
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(DvColors.BgElevated),
                                            contentAlignment = Alignment.Center,
                                        ) { Text("+", color = DvColors.TextPrimary, fontSize = 16.sp) }
                                    }
                                }
                            }
                            "float" -> {
                                val fVal = (cur as? Number)?.toDouble() ?: (inp.defaultValue as? Number)?.toDouble() ?: 1.0
                                val step = inp.step ?: 0.5
                                val minV = inp.min ?: -1000.0
                                val maxV = inp.max ?: 1000.0
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(inp.title, color = DvColors.TextSecondary, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minWidth = 42.dp, minHeight = 38.dp)
                                                .flatClickable {
                                                    val next = ((fVal - step) * 100.0).roundToInt() / 100.0
                                                    if (next >= minV) draft = draft + (inp.id to next)
                                                }
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(DvColors.BgElevated),
                                            contentAlignment = Alignment.Center,
                                        ) { Text("−", color = DvColors.TextPrimary, fontSize = 16.sp) }
                                        Text(
                                            String.format(Locale.US, "%.2f", fVal).trimEnd('0').trimEnd('.'),
                                            color = DvColors.TextPrimary,
                                            style = PineEditorMono.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                            modifier = Modifier.sizeIn(minWidth = 42.dp),
                                            textAlign = TextAlign.Center,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .sizeIn(minWidth = 42.dp, minHeight = 38.dp)
                                                .flatClickable {
                                                    val next = ((fVal + step) * 100.0).roundToInt() / 100.0
                                                    if (next <= maxV) draft = draft + (inp.id to next)
                                                }
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(DvColors.BgElevated),
                                            contentAlignment = Alignment.Center,
                                        ) { Text("+", color = DvColors.TextPrimary, fontSize = 16.sp) }
                                    }
                                }
                            }
                            "color" -> {
                                val cVal = (cur as? Number)?.toLong() ?: 0xFFD4A373L
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(inp.title, color = DvColors.TextSecondary, fontSize = 12.5.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        PINE_INPUT_COLORS.forEach { argb ->
                                            val sel = cVal == argb
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .flatClickable { draft = draft + (inp.id to argb) }
                                                    .clip(CircleShape)
                                                    .background(Color(argb))
                                                    .then(if (sel) Modifier.border(2.dp, DvColors.TextPrimary, CircleShape) else Modifier),
                                            )
                                        }
                                    }
                                }
                            }
                            else -> {
                                val sVal = cur?.toString().orEmpty()
                                if (inp.options.isNotEmpty()) {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(inp.title, color = DvColors.TextSecondary, fontSize = 12.sp)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            inp.options.forEach { opt ->
                                                val sel = sVal == opt
                                                FlatPillTap(
                                                    onClick = { draft = draft + (inp.id to opt) },
                                                    minHeight = 36.dp,
                                                    backgroundColor = if (sel) DvColors.BgHover else DvColors.BgElevated,
                                                ) {
                                                    Text(opt, color = if (sel) DvColors.TextPrimary else DvColors.TextSecondary, fontSize = 11.5.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .flatClickable {
                            onRemove()
                            onDismiss()
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.BearSoft)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Remove", color = DvColors.Bear, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .flatClickable {
                            val obj = JSONObject()
                            draft.forEach { (k, v) -> if (v != null) obj.put(k, v) }
                            onApply(obj.toString())
                            onDismiss()
                        }
                        .clip(RoundedCornerShape(8.dp))
                        .background(DvColors.TextPrimary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Apply", color = DvColors.BgCanvas, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

