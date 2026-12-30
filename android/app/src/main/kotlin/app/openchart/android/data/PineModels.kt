package app.openchart.android.data

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class BundledPineScript(
    val id: String,
    val name: String,
    val category: String,
    val overlay: Boolean,
    val summary: String,
    val aliases: List<String>,
    val source: String,
)

@Immutable
data class UserPineScript(
    val id: String,
    val name: String,
    val overlay: Boolean,
    val source: String,
    val updatedAtMs: Long,
)

@Immutable
data class ActivePineScript(
    val id: String,
    val name: String,
    val source: String,
    val isBundled: Boolean,
    val overlay: Boolean,
    val inputsJson: String = "{}",
)

@Immutable
data class PineDiagnostic(
    val severity: String,
    val code: String,
    val message: String,
    val line: Int,
    val column: Int,
)

@Immutable
data class PineInputSchema(
    val id: String,
    val title: String,
    val kind: String,
    val defaultValue: Any?,
    val min: Double?,
    val max: Double?,
    val step: Double?,
    val options: List<String>,
)

@Immutable
data class PineValidationResult(
    val valid: Boolean,
    val title: String,
    val shortTitle: String,
    val overlay: Boolean,
    val inputs: List<PineInputSchema>,
    val diagnostics: List<PineDiagnostic>,
)

@Immutable
data class PinePlot(
    val id: Int,
    val title: String,
    val colorArgb: Long,
    val lineWidth: Int,
    val style: String,
    val forceOverlay: Boolean,
    val values: List<Double?>,
    val colorsArgb: List<Long?>,
)

@Immutable
data class PineHline(
    val id: Int,
    val title: String,
    val value: Double,
    val colorArgb: Long,
    val width: Int,
    val dashed: Boolean,
)

@Immutable
data class PineMarker(
    val id: Int,
    val title: String,
    val text: String?,
    val location: String,
    val shape: String,
    val colorArgb: Long,
    val indices: List<Int>,
    val prices: List<Double?>,
)

@Immutable
data class PineLine(
    val x1: Int,
    val y1: Double,
    val x2: Int,
    val y2: Double,
    val colorArgb: Long,
    val width: Int,
    val dashed: Boolean,
)

@Immutable
data class PineBox(
    val left: Int,
    val right: Int,
    val top: Double,
    val bottom: Double,
    val bgArgb: Long,
    val borderArgb: Long,
)

@Immutable
data class PineLabel(
    val x: Int,
    val y: Double,
    val text: String,
    val bgArgb: Long,
    val textArgb: Long,
)

@Immutable
data class PineRunOutput(
    val scriptId: String,
    val ok: Boolean,
    val title: String,
    val shortTitle: String,
    val overlay: Boolean,
    val inputs: List<PineInputSchema>,
    val plots: List<PinePlot>,
    val hlines: List<PineHline>,
    val markers: List<PineMarker>,
    val lines: List<PineLine>,
    val boxes: List<PineBox>,
    val labels: List<PineLabel>,
    val diagnostics: List<PineDiagnostic>,
)

internal object PineParsers {
    fun parseBundledScripts(arr: JSONArray): List<BundledPineScript> = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val aliasArr = o.optJSONArray("aliases")
            val aliases = if (aliasArr != null) {
                buildList(aliasArr.length()) { for (j in 0 until aliasArr.length()) add(aliasArr.optString(j)) }
            } else emptyList()
            add(
                BundledPineScript(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    category = o.optString("category", "TREND"),
                    overlay = o.optBoolean("overlay", false),
                    summary = o.optString("summary", ""),
                    aliases = aliases,
                    source = o.getString("source"),
                ),
            )
        }
    }

    private fun parseDiagnostics(arr: JSONArray?): List<PineDiagnostic> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    PineDiagnostic(
                        severity = o.optString("severity", "error"),
                        code = o.optString("code", ""),
                        message = o.optString("message", ""),
                        line = o.optInt("line", 0),
                        column = o.optInt("column", 0),
                    ),
                )
            }
        }
    }

    private fun parseInputs(arr: JSONArray?): List<PineInputSchema> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val optsArr = o.optJSONArray("options")
                val opts = if (optsArr != null) {
                    buildList(optsArr.length()) { for (j in 0 until optsArr.length()) add(optsArr.optString(j)) }
                } else emptyList()
                add(
                    PineInputSchema(
                        id = o.getString("id"),
                        title = o.optString("title", o.getString("id")),
                        kind = o.optString("kind", "string"),
                        defaultValue = if (o.isNull("default_value")) null else o.opt("default_value"),
                        min = if (o.isNull("min")) null else o.optDouble("min").takeIf { it.isFinite() },
                        max = if (o.isNull("max")) null else o.optDouble("max").takeIf { it.isFinite() },
                        step = if (o.isNull("step")) null else o.optDouble("step").takeIf { it.isFinite() },
                        options = opts,
                    ),
                )
            }
        }
    }

    fun parseValidation(o: JSONObject): PineValidationResult = PineValidationResult(
        valid = o.optBoolean("valid", false),
        title = o.optString("title", "Untitled Script"),
        shortTitle = o.optString("short_title", o.optString("title", "Script")),
        overlay = o.optBoolean("overlay", false),
        inputs = parseInputs(o.optJSONArray("inputs")),
        diagnostics = parseDiagnostics(o.optJSONArray("diagnostics")),
    )

    fun parseRunOutput(scriptId: String, o: JSONObject): PineRunOutput {
        val plotsArr = o.optJSONArray("plots")
        val plots = if (plotsArr != null) {
            buildList(plotsArr.length()) {
                for (i in 0 until plotsArr.length()) {
                    val p = plotsArr.getJSONObject(i)
                    val vArr = p.optJSONArray("values") ?: JSONArray()
                    val vals = buildList(vArr.length()) {
                        for (j in 0 until vArr.length()) {
                            add(if (vArr.isNull(j)) null else vArr.optDouble(j).takeIf { it.isFinite() })
                        }
                    }
                    val cArr = p.optJSONArray("colors_argb") ?: JSONArray()
                    val cols = buildList(cArr.length()) {
                        for (j in 0 until cArr.length()) {
                            add(if (cArr.isNull(j)) null else cArr.optLong(j))
                        }
                    }
                    add(
                        PinePlot(
                            id = p.optInt("id", i),
                            title = p.optString("title", ""),
                            colorArgb = p.optLong("color_argb", 0xFFD4A373L),
                            lineWidth = p.optInt("line_width", 2).coerceIn(1, 5),
                            style = p.optString("style", "line"),
                            forceOverlay = p.optBoolean("force_overlay", false),
                            values = vals,
                            colorsArgb = cols,
                        ),
                    )
                }
            }
        } else emptyList()

        val hArr = o.optJSONArray("hlines")
        val hlines = if (hArr != null) {
            buildList(hArr.length()) {
                for (i in 0 until hArr.length()) {
                    val h = hArr.getJSONObject(i)
                    val v = h.optDouble("value", Double.NaN)
                    if (!v.isFinite()) continue
                    add(
                        PineHline(
                            id = h.optInt("id", i),
                            title = h.optString("title", ""),
                            value = v,
                            colorArgb = h.optLong("color_argb", 0xFF787B86L),
                            width = h.optInt("width", 1).coerceIn(1, 4),
                            dashed = h.optBoolean("dashed", true),
                        ),
                    )
                }
            }
        } else emptyList()

        val mArr = o.optJSONArray("markers")
        val markers = if (mArr != null) {
            buildList(mArr.length()) {
                for (i in 0 until mArr.length()) {
                    val m = mArr.getJSONObject(i)
                    val idxArr = m.optJSONArray("indices") ?: continue
                    val pArr = m.optJSONArray("prices") ?: JSONArray()
                    val indices = buildList(idxArr.length()) { for (j in 0 until idxArr.length()) add(idxArr.optInt(j)) }
                    val prices = buildList(pArr.length()) {
                        for (j in 0 until pArr.length()) add(if (pArr.isNull(j)) null else pArr.optDouble(j).takeIf { it.isFinite() })
                    }
                    add(
                        PineMarker(
                            id = m.optInt("id", i),
                            title = m.optString("title", ""),
                            text = if (m.isNull("text")) null else m.optString("text").takeIf { it.isNotEmpty() },
                            location = m.optString("location", "above"),
                            shape = m.optString("shape", "dot"),
                            colorArgb = m.optLong("color_argb", 0xFFD4A373L),
                            indices = indices,
                            prices = prices,
                        ),
                    )
                }
            }
        } else emptyList()

        val lArr = o.optJSONArray("lines")
        val lines = if (lArr != null) {
            buildList(lArr.length()) {
                for (i in 0 until lArr.length()) {
                    val l = lArr.getJSONObject(i)
                    add(
                        PineLine(
                            x1 = l.optInt("x1"),
                            y1 = l.optDouble("y1", 0.0),
                            x2 = l.optInt("x2"),
                            y2 = l.optDouble("y2", 0.0),
                            colorArgb = l.optLong("color_argb", 0xFFD4A373L),
                            width = l.optInt("width", 1).coerceIn(1, 5),
                            dashed = l.optBoolean("dashed", false),
                        ),
                    )
                }
            }
        } else emptyList()

        val bArr = o.optJSONArray("boxes")
        val boxes = if (bArr != null) {
            buildList(bArr.length()) {
                for (i in 0 until bArr.length()) {
                    val b = bArr.getJSONObject(i)
                    add(
                        PineBox(
                            left = b.optInt("left"),
                            right = b.optInt("right"),
                            top = b.optDouble("top", 0.0),
                            bottom = b.optDouble("bottom", 0.0),
                            bgArgb = b.optLong("bg_argb", 0L),
                            borderArgb = b.optLong("border_argb", 0L),
                        ),
                    )
                }
            }
        } else emptyList()

        val lbArr = o.optJSONArray("labels")
        val labels = if (lbArr != null) {
            buildList(lbArr.length()) {
                for (i in 0 until lbArr.length()) {
                    val lb = lbArr.getJSONObject(i)
                    add(
                        PineLabel(
                            x = lb.optInt("x"),
                            y = lb.optDouble("y", 0.0),
                            text = lb.optString("text", ""),
                            bgArgb = lb.optLong("bg_argb", 0xFF2B3240L),
                            textArgb = lb.optLong("text_argb", 0xFFFFFFFFL),
                        ),
                    )
                }
            }
        } else emptyList()

        return PineRunOutput(
            scriptId = scriptId,
            ok = o.optBoolean("ok", false),
            title = o.optString("title", "Script"),
            shortTitle = o.optString("short_title", o.optString("title", "Script")),
            overlay = o.optBoolean("overlay", false),
            inputs = parseInputs(o.optJSONArray("inputs")),
            plots = plots,
            hlines = hlines,
            markers = markers,
            lines = lines,
            boxes = boxes,
            labels = labels,
            diagnostics = parseDiagnostics(o.optJSONArray("diagnostics")),
        )
    }
}

