use degenview_market_core::Kline;
use degenview_pine::{bundled, run_script, validate_script};
use std::collections::HashMap;

fn sample_bars(n: usize) -> Vec<Kline> {
    (0..n)
        .map(|i| {
            let t = i as f64;
            let base = 100.0 + (t * 0.2).sin() * 8.0 + t * 0.1;
            Kline {
                open_time: 1_700_000_000_000 + i as i64 * 3_600_000,
                close_time: 1_700_000_000_000 + (i as i64 + 1) * 3_600_000 - 1,
                open: base - 0.5,
                high: base + 1.5,
                low: base - 1.5,
                close: base + 0.5,
                volume: 1000.0 + t * 5.0,
            }
        })
        .collect()
}

#[test]
fn all_21_bundled_pine_scripts_compile_and_execute() {
    let bars = sample_bars(120);
    assert_eq!(bundled::ALL.len(), 21);
    for s in bundled::ALL {
        let v = validate_script(s.source);
        assert!(v.valid, "validation failed for {}: {:?}", s.id, v.diagnostics);
        let res = run_script(s.source, &bars, "BTCUSDT", "BINANCE:BTCUSDT", "USDT", &HashMap::new());
        assert!(res.ok, "runtime failed for {}: {:?}", s.id, res.diagnostics);
        assert!(
            !res.plots.is_empty() || !res.markers.is_empty(),
            "bundled script {} emitted no visual output",
            s.id
        );
    }
}

#[test]
fn custom_pine_script_runs_with_input_override() {
    let bars = sample_bars(80);
    let src = r#"//@version=6
indicator("Custom SMA", overlay=true)
len = input.int(10, "Length", minval=2, maxval=200)
plot(ta.sma(close, len), "My SMA", color=color.orange, linewidth=2)
"#;
    let mut ov = HashMap::new();
    ov.insert("len".to_owned(), serde_json::json!(20));
    let res = run_script(src, &bars, "ETHUSDT", "BINANCE:ETHUSDT", "USDT", &ov);
    assert!(res.ok, "diagnostics: {:?}", res.diagnostics);
    assert!(res.overlay);
    assert_eq!(res.plots.len(), 1);
    assert_eq!(res.plots[0].values.len(), 80);
    assert!(res.plots[0].values[18].is_none());
    assert!(res.plots[0].values[19].is_some());
}

