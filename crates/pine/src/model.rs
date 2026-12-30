//! Minimal pure-Rust shims for the small subset of `degenview::model` types referenced by `pine`.

use serde::{Deserialize, Serialize};

/// The chart kind Pine reports through `chart.is_*`.
#[derive(Clone, Copy, Debug, Default, Deserialize, Eq, Hash, PartialEq, Serialize)]
#[serde(rename_all = "snake_case")]
pub enum ChartKind {
    #[default]
    Standard,
    HeikinAshi,
    Renko,
    Kagi,
    LineBreak,
    PointAndFigure,
    Range,
}

impl ChartKind {
    pub const fn is_standard(self) -> bool {
        matches!(self, Self::Standard)
    }

    pub const fn is_price_based(self) -> bool {
        !matches!(self, Self::Standard | Self::HeikinAshi)
    }
}

pub mod chart {
    pub mod kind {
        #[derive(Clone, Copy, Debug, Default, PartialEq)]
        pub enum SizeMethod {
            #[default]
            Traditional,
            Atr,
            Percent,
        }

        #[derive(Clone, Copy, Debug, Default, PartialEq)]
        pub enum ConstructionSource {
            #[default]
            Close,
            HighLow,
        }

        #[derive(Clone, Copy, Debug, PartialEq)]
        pub struct SizeRule {
            pub method: SizeMethod,
            pub amount: f64,
            pub atr_length: u32,
            pub percent: f64,
        }

        impl Default for SizeRule {
            fn default() -> Self {
                Self {
                    method: SizeMethod::Traditional,
                    amount: 1.0,
                    atr_length: 14,
                    percent: 1.0,
                }
            }
        }

        impl SizeRule {
            pub fn sanitized(mut self) -> Self {
                if !self.amount.is_finite() || self.amount <= 0.0 {
                    self.amount = 1.0;
                }
                if self.atr_length == 0 {
                    self.atr_length = 14;
                }
                if !self.percent.is_finite() || self.percent <= 0.0 {
                    self.percent = 1.0;
                }
                self
            }
        }
    }

    pub mod session_choice {
        use degenview_market_core::market::session::SessionMode;

        pub fn id(session: SessionMode) -> &'static str {
            match session {
                SessionMode::Regular => "regular",
                SessionMode::Extended => "extended",
                SessionMode::Hours24 => "24h",
                SessionMode::Hours23 => "23h",
            }
        }

        fn suffix(session: SessionMode) -> &'static str {
            match session {
                SessionMode::Regular => "",
                SessionMode::Extended => "@extended",
                SessionMode::Hours24 => "@24h",
                SessionMode::Hours23 => "@23h",
            }
        }

        pub fn split(ticker: &str) -> (&str, SessionMode) {
            [
                SessionMode::Extended,
                SessionMode::Hours24,
                SessionMode::Hours23,
            ]
            .into_iter()
            .find_map(|session| Some((ticker.strip_suffix(suffix(session))?, session)))
            .unwrap_or((ticker, SessionMode::Regular))
        }

        pub fn encode(ticker: &str, session: SessionMode) -> String {
            format!("{}{}", split(ticker).0, suffix(session))
        }
    }

    pub mod synthetic {
        pub const UNCONFIRMED_CLOSE_TIME: i64 = i64::MAX / 4;

        pub mod ticker {
            use super::super::kind::{ConstructionSource, SizeMethod, SizeRule};

            #[derive(Clone, Debug, PartialEq)]
            pub enum TickerModifier {
                HeikinAshi,
                Renko {
                    size: SizeRule,
                    wicks: bool,
                    source: ConstructionSource,
                },
                Kagi {
                    size: SizeRule,
                },
                LineBreak {
                    lines: u8,
                },
                PointFigure {
                    size: SizeRule,
                    reversal: u8,
                    source: ConstructionSource,
                },
            }

            const SEPARATOR: char = '@';

            fn method_token(rule: &SizeRule) -> String {
                match rule.method {
                    SizeMethod::Traditional => format!("traditional,{}", rule.amount),
                    SizeMethod::Atr => format!("atr,{}", rule.atr_length),
                    SizeMethod::Percent => format!("percent,{}", rule.percent),
                }
            }

            fn source_token(source: ConstructionSource) -> &'static str {
                match source {
                    ConstructionSource::Close => "close",
                    ConstructionSource::HighLow => "hl",
                }
            }

            pub fn encode(symbol: &str, modifier: &TickerModifier) -> String {
                let base = split(symbol).0;
                let body = match modifier {
                    TickerModifier::HeikinAshi => "heikinashi".to_owned(),
                    TickerModifier::Renko {
                        size,
                        wicks,
                        source,
                    } => format!(
                        "renko({},{},{})",
                        method_token(size),
                        wicks,
                        source_token(*source)
                    ),
                    TickerModifier::Kagi { size } => format!("kagi({})", method_token(size)),
                    TickerModifier::LineBreak { lines } => format!("linebreak({lines})"),
                    TickerModifier::PointFigure {
                        size,
                        reversal,
                        source,
                    } => format!(
                        "pointfigure({},{},{})",
                        method_token(size),
                        reversal,
                        source_token(*source)
                    ),
                };
                format!("{base}{SEPARATOR}{body}")
            }

            pub fn split(ticker: &str) -> (&str, Option<TickerModifier>) {
                match ticker.rsplit_once(SEPARATOR) {
                    Some((base, body)) => match parse(body) {
                        Some(modifier) => (base, Some(modifier)),
                        None => (ticker, None),
                    },
                    None => (ticker, None),
                }
            }

            fn parse_rule(parts: &mut std::str::Split<'_, char>) -> Option<SizeRule> {
                let method = parts.next()?;
                let value = parts.next()?;
                let mut rule = SizeRule::default();
                match method {
                    "traditional" => {
                        rule.method = SizeMethod::Traditional;
                        rule.amount = value.parse().ok()?;
                    }
                    "atr" => {
                        rule.method = SizeMethod::Atr;
                        rule.atr_length = value.parse().ok()?;
                    }
                    "percent" => {
                        rule.method = SizeMethod::Percent;
                        rule.percent = value.parse().ok()?;
                    }
                    _ => return None,
                }
                Some(rule.sanitized())
            }

            fn parse_source(token: &str) -> Option<ConstructionSource> {
                match token {
                    "close" => Some(ConstructionSource::Close),
                    "hl" => Some(ConstructionSource::HighLow),
                    _ => None,
                }
            }

            fn parse(body: &str) -> Option<TickerModifier> {
                if body == "heikinashi" {
                    return Some(TickerModifier::HeikinAshi);
                }
                let (name, rest) = body.split_once('(')?;
                let inner = rest.strip_suffix(')')?;
                let mut parts = inner.split(',');
                let modifier = match name {
                    "renko" => {
                        let size = parse_rule(&mut parts)?;
                        let wicks = parts.next()?.parse().ok()?;
                        let source = parse_source(parts.next()?)?;
                        TickerModifier::Renko {
                            size,
                            wicks,
                            source,
                        }
                    }
                    "kagi" => TickerModifier::Kagi {
                        size: parse_rule(&mut parts)?,
                    },
                    "linebreak" => TickerModifier::LineBreak {
                        lines: parts.next()?.parse::<u8>().ok()?.clamp(1, 20),
                    },
                    "pointfigure" => {
                        let size = parse_rule(&mut parts)?;
                        let reversal = parts.next()?.parse::<u8>().ok()?.clamp(1, 20);
                        let source = parse_source(parts.next()?)?;
                        TickerModifier::PointFigure {
                            size,
                            reversal,
                            source,
                        }
                    }
                    _ => return None,
                };
                parts.next().is_none().then_some(modifier)
            }

            pub fn size_rule(style: &str, param: f64) -> Option<SizeRule> {
                if !param.is_finite() || param <= 0.0 {
                    return None;
                }
                let rule = SizeRule::default();
                let rule = match style.to_ascii_lowercase().as_str() {
                    "traditional" => SizeRule {
                        method: SizeMethod::Traditional,
                        amount: param,
                        ..rule
                    },
                    "atr" => SizeRule {
                        method: SizeMethod::Atr,
                        atr_length: param.round().max(1.0) as u32,
                        ..rule
                    },
                    "percentageltp" => SizeRule {
                        method: SizeMethod::Percent,
                        percent: param,
                        ..rule
                    },
                    _ => return None,
                };
                Some(rule.sanitized())
            }
        }
    }
}

pub mod alert {
    pub mod message {
        use degenview_market_core::calendar::civil_from_days;

        #[derive(Clone, Debug, Default, PartialEq)]
        pub struct AlertMessageContext {
            pub ticker: Option<String>,
            pub exchange: Option<String>,
            pub interval: Option<String>,
            pub open: Option<f64>,
            pub high: Option<f64>,
            pub low: Option<f64>,
            pub close: Option<f64>,
            pub volume: Option<f64>,
            pub time_ms: Option<i64>,
            pub now_ms: i64,
        }

        pub fn render(template: &str, context: &AlertMessageContext) -> String {
            let mut output = String::with_capacity(template.len());
            let mut rest = template;
            while let Some(start) = rest.find("{{") {
                output.push_str(&rest[..start]);
                let after = &rest[start + 2..];
                if let Some(end) = after.find("}}")
                    && let Some(val) = lookup(&after[..end], context)
                {
                    output.push_str(&val);
                    rest = &after[end + 2..];
                    continue;
                }
                output.push('{');
                rest = &rest[start + 1..];
            }
            output.push_str(rest);
            output
        }

        fn lookup(name: &str, ctx: &AlertMessageContext) -> Option<String> {
            match name {
                "ticker" => ctx.ticker.clone(),
                "exchange" => ctx.exchange.clone(),
                "interval" => ctx.interval.clone(),
                "open" => ctx.open.map(number),
                "high" => ctx.high.map(number),
                "low" => ctx.low.map(number),
                "close" => ctx.close.map(number),
                "volume" => ctx.volume.map(number),
                "time" => ctx.time_ms.map(timestamp),
                "timenow" => Some(timestamp(ctx.now_ms)),
                _ => None,
            }
        }

        fn number(v: f64) -> String {
            if !v.is_finite() {
                return String::new();
            }
            let shortest = format!("{v}");
            let frac = shortest.split_once('.').map_or(0, |(_, f)| f.len());
            let mut text = if frac <= 12 { shortest } else { format!("{v:.12}") };
            if text.contains('.') {
                text = text.trim_end_matches('0').trim_end_matches('.').to_owned();
            }
            if text == "-0" { "0".to_owned() } else { text }
        }

        fn timestamp(epoch_ms: i64) -> String {
            let seconds = epoch_ms.div_euclid(1_000);
            let (year, month, day) = civil_from_days(seconds.div_euclid(86_400));
            let rest = seconds.rem_euclid(86_400);
            format!(
                "{year:04}-{month:02}-{day:02}T{:02}:{:02}:{:02}Z",
                rest / 3_600,
                rest % 3_600 / 60,
                rest % 60
            )
        }
    }
}

pub mod forecast {
    pub mod volume_profile {
        pub fn point_of_control_and_value_area(
            totals: &[f64],
            middles: &[f64],
            range_middle: f64,
            fraction: f64,
        ) -> (usize, (usize, usize)) {
            let count = totals.len();
            let total: f64 = totals.iter().sum();
            let poc = (0..count)
                .max_by(|a, b| {
                    totals[*a]
                        .total_cmp(&totals[*b])
                        .then_with(|| {
                            (middles[*b] - range_middle)
                                .abs()
                                .total_cmp(&(middles[*a] - range_middle).abs())
                        })
                        .then_with(|| b.cmp(a))
                })
                .unwrap_or(0);
            let target = total * fraction.clamp(0.0, 1.0);
            let (mut bottom, mut top) = (poc, poc);
            let mut held = totals[poc];
            while held < target && (bottom > 0 || top + 1 < count) {
                let above: f64 = (top + 1..count.min(top + 3)).map(|i| totals[i]).sum();
                let below: f64 = (bottom.saturating_sub(2)..bottom).map(|i| totals[i]).sum();
                let has_above = top + 1 < count;
                let has_below = bottom > 0;
                if has_above && (!has_below || above >= below) {
                    let added = count.min(top + 3) - (top + 1);
                    held += above;
                    top += added;
                } else {
                    let added = bottom - bottom.saturating_sub(2);
                    held += below;
                    bottom -= added;
                }
            }
            (poc, (bottom, top))
        }
    }
}

