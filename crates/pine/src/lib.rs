//! Pure-Rust Pine Script v6 compiler, runtime, and Android/JSON bridge for OpenChart.
//! Engine sources ported from upstream open-source DegenView (`GPL-3.0-only`).

pub mod bundled;
pub mod clock;
pub mod model;
pub mod pine;

use std::collections::HashMap;

use degenview_market_core::Kline;
use pine::compiler::program::{InputDefinition, InputValue, SymbolInfo};
use pine::compiler::{self, NoLibraries};
use pine::outputs::{MarkerLocation, MarkerShape, PlotStyle};
use pine::runtime::session::{RunError, Session};
use pine::syntax::token::{Diagnostic, DiagnosticSeverity, Limits};
use serde::{Deserialize, Serialize};

fn rgba_to_argb(rgba: u32) -> i64 {
    let a = (rgba & 0xFF) as u32;
    let rgb = rgba >> 8;
    ((a << 24) | rgb) as i64
}

fn argb_to_rgba(argb: i64) -> u32 {
    let v = argb as u32;
    let a = (v >> 24) & 0xFF;
    let rgb = v & 0x00FF_FFFF;
    (rgb << 8) | a
}

#[derive(Clone, Debug, Serialize)]
pub struct ScriptDiagnostic {
    pub severity: &'static str,
    pub code: String,
    pub message: String,
    pub line: usize,
    pub column: usize,
}

impl From<&Diagnostic> for ScriptDiagnostic {
    fn from(d: &Diagnostic) -> Self {
        Self {
            severity: match d.severity {
                DiagnosticSeverity::Error => "error",
                DiagnosticSeverity::Warning => "warning",
            },
            code: d.code.clone(),
            message: d.message.clone(),
            line: d.range.start.line,
            column: d.range.start.column,
        }
    }
}

#[derive(Clone, Debug, Serialize)]
pub struct ScriptInputSchema {
    pub id: String,
    pub title: String,
    pub kind: &'static str,
    pub default_value: serde_json::Value,
    pub min: Option<f64>,
    pub max: Option<f64>,
    pub step: Option<f64>,
    pub options: Vec<String>,
}

fn input_value_to_string(v: &InputValue) -> String {
    match v {
        InputValue::Bool(b) => b.to_string(),
        InputValue::Int(i) => i.to_string(),
        InputValue::Float(f) => format!("{f}"),
        InputValue::String(s) | InputValue::Source(s) => s.clone(),
        InputValue::Color(c) => format!("#{:08X}", c),
    }
}

fn input_value_to_json(v: &InputValue) -> serde_json::Value {
    match v {
        InputValue::Bool(b) => serde_json::Value::Bool(*b),
        InputValue::Int(i) => serde_json::Value::Number((*i).into()),
        InputValue::Float(f) => serde_json::Number::from_f64(*f)
            .map(serde_json::Value::Number)
            .unwrap_or(serde_json::Value::Null),
        InputValue::String(s) | InputValue::Source(s) => serde_json::Value::String(s.clone()),
        InputValue::Color(c) => serde_json::Value::Number(rgba_to_argb(*c).into()),
    }
}

fn def_to_schema(def: &InputDefinition) -> ScriptInputSchema {
    let kind = match def.default_value {
        InputValue::Bool(_) => "bool",
        InputValue::Int(_) => "int",
        InputValue::Float(_) => "float",
        InputValue::String(_) => "string",
        InputValue::Source(_) => "source",
        InputValue::Color(_) => "color",
    };
    let options = def
        .options
        .as_ref()
        .map(|list| list.iter().map(input_value_to_string).collect())
        .unwrap_or_default();
    ScriptInputSchema {
        id: def.id.clone(),
        title: def.label().to_owned(),
        kind,
        default_value: input_value_to_json(&def.default_value),
        min: def.min_value,
        max: def.max_value,
        step: def.step,
        options,
    }
}

#[derive(Clone, Debug, Default, Deserialize)]
pub struct ScriptInputOverrides(pub HashMap<String, serde_json::Value>);

fn build_input_map(
    defs: &[InputDefinition],
    overrides: &HashMap<String, serde_json::Value>,
) -> HashMap<String, InputValue> {
    let mut out = HashMap::new();
    for def in defs {
        let Some(raw) = overrides.get(&def.id) else {
            continue;
        };
        let parsed = match def.default_value {
            InputValue::Bool(_) => raw.as_bool().map(InputValue::Bool),
            InputValue::Int(_) => raw
                .as_i64()
                .or_else(|| raw.as_f64().map(|f| f.round() as i64))
                .map(InputValue::Int),
            InputValue::Float(_) => raw.as_f64().map(InputValue::Float),
            InputValue::String(_) => raw.as_str().map(|s| InputValue::String(s.to_owned())),
            InputValue::Source(_) => raw.as_str().map(|s| InputValue::Source(s.to_owned())),
            InputValue::Color(_) => raw.as_i64().map(|argb| InputValue::Color(argb_to_rgba(argb))),
        };
        if let Some(val) = parsed {
            out.insert(def.id.clone(), val);
        }
    }
    out
}

#[derive(Clone, Debug, Serialize)]
pub struct ScriptValidationResult {
    pub valid: bool,
    pub title: String,
    pub short_title: String,
    pub overlay: bool,
    pub inputs: Vec<ScriptInputSchema>,
    pub diagnostics: Vec<ScriptDiagnostic>,
}

#[derive(Clone, Debug, Serialize)]
pub struct PinePlotJson {
    pub id: usize,
    pub title: String,
    pub color_argb: i64,
    pub line_width: usize,
    pub style: &'static str,
    pub force_overlay: bool,
    pub values: Vec<Option<f64>>,
    pub colors_argb: Vec<Option<i64>>,
}

#[derive(Clone, Debug, Serialize)]
pub struct PineHlineJson {
    pub id: usize,
    pub title: String,
    pub value: f64,
    pub color_argb: i64,
    pub width: usize,
    pub dashed: bool,
}

#[derive(Clone, Debug, Serialize)]
pub struct PineMarkerJson {
    pub id: usize,
    pub title: String,
    pub text: Option<String>,
    pub location: &'static str,
    pub shape: &'static str,
    pub color_argb: i64,
    pub indices: Vec<usize>,
    pub prices: Vec<Option<f64>>,
}

#[derive(Clone, Debug, Serialize)]
pub struct PineLineJson {
    pub x1: i64,
    pub y1: f64,
    pub x2: i64,
    pub y2: f64,
    pub color_argb: i64,
    pub width: usize,
    pub dashed: bool,
}

#[derive(Clone, Debug, Serialize)]
pub struct PineBoxJson {
    pub left: i64,
    pub right: i64,
    pub top: f64,
    pub bottom: f64,
    pub bg_argb: i64,
    pub border_argb: i64,
}

#[derive(Clone, Debug, Serialize)]
pub struct PineLabelJson {
    pub x: i64,
    pub y: f64,
    pub text: String,
    pub bg_argb: i64,
    pub text_argb: i64,
}

#[derive(Clone, Debug, Serialize)]
pub struct ScriptRunResult {
    pub ok: bool,
    pub title: String,
    pub short_title: String,
    pub overlay: bool,
    pub inputs: Vec<ScriptInputSchema>,
    pub plots: Vec<PinePlotJson>,
    pub hlines: Vec<PineHlineJson>,
    pub markers: Vec<PineMarkerJson>,
    pub lines: Vec<PineLineJson>,
    pub boxes: Vec<PineBoxJson>,
    pub labels: Vec<PineLabelJson>,
    pub diagnostics: Vec<ScriptDiagnostic>,
}

pub fn validate_script(source: &str) -> ScriptValidationResult {
    let program = compiler::compile(source, Limits::default(), &NoLibraries);
    let valid = program.is_valid() && !program.statements.is_empty();
    let title = program.declaration.title.clone();
    let short_title = program
        .declaration
        .short_title
        .clone()
        .unwrap_or_else(|| title.clone());
    let inputs = program.input_schema.inputs.iter().map(def_to_schema).collect();
    let diagnostics = program.diagnostics.iter().map(ScriptDiagnostic::from).collect();
    ScriptValidationResult {
        valid,
        title,
        short_title,
        overlay: program.declaration.overlay,
        inputs,
        diagnostics,
    }
}

pub fn run_script(
    source: &str,
    candles: &[Kline],
    ticker: &str,
    ticker_id: &str,
    currency: &str,
    overrides: &HashMap<String, serde_json::Value>,
) -> ScriptRunResult {
    let program = compiler::compile(source, Limits::default(), &NoLibraries);
    let title = program.declaration.title.clone();
    let short_title = program
        .declaration
        .short_title
        .clone()
        .unwrap_or_else(|| title.clone());
    let overlay = program.declaration.overlay;
    let inputs_schema: Vec<ScriptInputSchema> =
        program.input_schema.inputs.iter().map(def_to_schema).collect();
    let mut diagnostics: Vec<ScriptDiagnostic> =
        program.diagnostics.iter().map(ScriptDiagnostic::from).collect();

    if !program.is_valid() || program.statements.is_empty() {
        return ScriptRunResult {
            ok: false,
            title,
            short_title,
            overlay,
            inputs: inputs_schema,
            plots: Vec::new(),
            hlines: Vec::new(),
            markers: Vec::new(),
            lines: Vec::new(),
            boxes: Vec::new(),
            labels: Vec::new(),
            diagnostics,
        };
    }

    let input_map = build_input_map(&program.input_schema.inputs, overrides);
    let symbol = SymbolInfo {
        ticker: ticker.to_owned(),
        ticker_id: ticker_id.to_owned(),
        currency: currency.to_owned(),
        kind: "crypto".to_owned(),
        base_currency: None,
        ..SymbolInfo::default()
    };

    let mut session = Session::new(
        program,
        input_map,
        Limits::default(),
        None,
        symbol,
        None,
        None,
    );
    let mut ok = true;
    if let Err(err) = session.load_history(candles, None, None) {
        if let RunError::Script(diag) = err {
            diagnostics.push(ScriptDiagnostic::from(&diag));
        }
        ok = false;
    }

    let output = session.output();
    let plots = output
        .plots
        .into_iter()
        .map(|p| PinePlotJson {
            id: p.id,
            title: p.title.unwrap_or_default(),
            color_argb: rgba_to_argb(p.color),
            line_width: p.line_width.max(1),
            style: match p.style {
                PlotStyle::Line => "line",
                PlotStyle::Stepline | PlotStyle::SteplineDiamond => "stepline",
                PlotStyle::Histogram => "histogram",
                PlotStyle::Columns => "columns",
                PlotStyle::Area => "area",
                PlotStyle::Circles => "circles",
                PlotStyle::Cross => "cross",
            },
            force_overlay: p.force_overlay,
            values: p.values,
            colors_argb: p.colors.into_iter().map(|c| c.map(rgba_to_argb)).collect(),
        })
        .collect();

    let hlines = output
        .hlines
        .into_iter()
        .map(|h| PineHlineJson {
            id: h.id,
            title: h.title.unwrap_or_default(),
            value: h.value,
            color_argb: rgba_to_argb(h.color),
            width: h.width.max(1),
            dashed: !matches!(h.style, pine::outputs::LineStyle::Solid),
        })
        .collect();

    let markers = output
        .markers
        .into_iter()
        .filter_map(|m| {
            let mut indices = Vec::new();
            let mut prices = Vec::new();
            for (i, &on) in m.values.iter().enumerate() {
                if on {
                    indices.push(i);
                    prices.push(m.prices.get(i).copied().flatten());
                }
            }
            if indices.is_empty() {
                return None;
            }
            Some(PineMarkerJson {
                id: m.id,
                title: m.title.unwrap_or_default(),
                text: m
                    .character
                    .or_else(|| m.texts.iter().rev().flatten().next().cloned()),
                location: match m.location {
                    MarkerLocation::AboveBar | MarkerLocation::Top => "above",
                    MarkerLocation::BelowBar | MarkerLocation::Bottom => "below",
                    MarkerLocation::Absolute => "absolute",
                },
                shape: match m.style {
                    MarkerShape::TriangleUp | MarkerShape::ArrowUp | MarkerShape::LabelUp => "up",
                    MarkerShape::TriangleDown | MarkerShape::ArrowDown | MarkerShape::LabelDown => "down",
                    _ => "dot",
                },
                color_argb: rgba_to_argb(m.color),
                indices,
                prices,
            })
        })
        .collect();

    let lines = output
        .lines
        .into_iter()
        .filter(|l| {
            l.x1 != pine::outputs::MISSING_INDEX
                && l.x2 != pine::outputs::MISSING_INDEX
                && l.y1.is_finite()
                && l.y2.is_finite()
        })
        .take(200)
        .map(|l| PineLineJson {
            x1: l.x1,
            y1: l.y1,
            x2: l.x2,
            y2: l.y2,
            color_argb: rgba_to_argb(l.color),
            width: l.width.max(1),
            dashed: !matches!(l.style, pine::outputs::LineStyle::Solid),
        })
        .collect();

    let boxes = output
        .boxes
        .into_iter()
        .filter(|b| {
            b.left != pine::outputs::MISSING_INDEX
                && b.right != pine::outputs::MISSING_INDEX
                && b.top.is_finite()
                && b.bottom.is_finite()
        })
        .take(120)
        .map(|b| PineBoxJson {
            left: b.left,
            right: b.right,
            top: b.top,
            bottom: b.bottom,
            bg_argb: rgba_to_argb(b.background_color.unwrap_or(0)),
            border_argb: rgba_to_argb(b.border_color.unwrap_or(0)),
        })
        .collect();

    let labels = output
        .labels
        .into_iter()
        .filter(|lb| {
            lb.x != pine::outputs::MISSING_INDEX && lb.y.is_finite() && !lb.text.is_empty()
        })
        .take(120)
        .map(|lb| PineLabelJson {
            x: lb.x,
            y: lb.y,
            text: lb.text,
            bg_argb: rgba_to_argb(lb.color.unwrap_or(0x2B3240FF)),
            text_argb: rgba_to_argb(lb.text_color),
        })
        .collect();

    ScriptRunResult {
        ok,
        title,
        short_title,
        overlay: output.overlay,
        inputs: inputs_schema,
        plots,
        hlines,
        markers,
        lines,
        boxes,
        labels,
        diagnostics,
    }
}
