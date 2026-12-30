use serde::{Deserialize, Serialize};
use serde_json::Value;

use crate::settings::{FolderDef, SoraSettings};
use crate::utils::SoraError;

/// Parses a Comet OS backup JSON (`{ "comet_backup": 1, "prefs": { ... } }`)
/// into a validated `SoraSettings` configuration.
pub fn parse_comet_backup(raw_json: &str) -> Result<SoraSettings, SoraError> {
    let root: Value = serde_json::from_str(raw_json)?;
    let prefs = root
        .get("prefs")
        .and_then(|v| v.as_object())
        .ok_or_else(|| SoraError::InvalidInput("Missing 'prefs' object in Comet OS backup".into()))?;

    let get_int = |key: &str| -> Option<i32> {
        prefs.get(key)
            .and_then(|e| e.get("v"))
            .and_then(|v| v.as_i64().or_else(|| v.as_f64().map(|f| f as i64)))
            .map(|n| n as i32)
    };
    let get_float = |key: &str| -> Option<f32> {
        prefs.get(key)
            .and_then(|e| e.get("v"))
            .and_then(|v| v.as_f64())
            .map(|n| n as f32)
    };
    let get_bool = |key: &str| -> Option<bool> {
        prefs.get(key)
            .and_then(|e| e.get("v"))
            .and_then(|v| v.as_bool())
    };
    let get_str = |key: &str| -> Option<String> {
        prefs.get(key)
            .and_then(|e| e.get("v"))
            .and_then(|v| v.as_str())
            .map(|s| s.to_string())
    };

    let mut s = SoraSettings::default();

    if let Some(cols) = get_int("columns") {
        s.grid_columns = cols;
    }
    if let Some(rows) = get_int("grid_rows_v5").or_else(|| get_int("home_rows")) {
        s.grid_rows = rows;
    }
    if let Some(icon_sz) = get_int("icon_size_v5") {
        s.icon_size_dp = icon_sz;
    }
    if let Some(vsp) = get_int("v_spacing_v5") {
        s.vertical_spacing_dp = vsp;
    }
    if let Some(show_lbl) = get_bool("show_labels") {
        s.show_labels = show_lbl;
    }
    if let Some(clk_sz) = get_int("clock_size_v4") {
        s.clock_size_sp = clk_sz;
    }
    if let Some(dock_corner) = get_int("dock_corner_v41") {
        s.dock_corner_dp = dock_corner;
    }
    if let Some(glass_op) = get_float("glass_opacity_v4") {
        // Comet opacity is very sheer (0.12); boost slightly for crisp Android readability
        s.dock_glass_opacity_pct = ((glass_op * 100.0).round() as i32).clamp(12, 85);
    }
    if let Some(accent) = get_str("accent_color") {
        if accent.starts_with('#') && (accent.len() == 7 || accent.len() == 9) {
            s.accent_color = accent;
        }
    }
    if let Some(shape) = get_str("icon_shape") {
        if let Some(rest) = shape.strip_prefix("r:") {
            if let Ok(pct) = rest.trim().parse::<i32>() {
                s.icon_corner_pct = pct;
                s.icon_shape = if pct >= 48 {
                    "circle".to_string()
                } else {
                    "squircle".to_string()
                };
            }
        } else if shape.eq_ignore_ascii_case("circle") {
            s.icon_shape = "circle".to_string();
            s.icon_corner_pct = 50;
        }
    }
    if let Some(dock_style) = get_str("dock_style") {
        if dock_style.eq_ignore_ascii_case("light") {
            s.theme_mode = "light".to_string();
        } else if get_bool("settings_dark").unwrap_or(true) {
            s.theme_mode = "dark".to_string();
        }
    }
    if let Some(search_bar) = get_str("search_bar") {
        s.show_search_pill = !search_bar.eq_ignore_ascii_case("hidden");
    }
    if let Some(dock_pkgs) = get_str("dock_packages") {
        let parsed: Vec<String> = dock_pkgs
            .split(',')
            .map(|p| p.trim().to_string())
            .filter(|p| !p.is_empty())
            .collect();
        if !parsed.is_empty() {
            s.dock_size = (parsed.len() as i32).clamp(4, 5);
            s.dock_packages = parsed;
        }
    }
    if let Some(hidden_pkgs) = get_str("hidden_packages") {
        s.hidden_packages = hidden_pkgs
            .split(',')
            .map(|p| p.trim().to_string())
            .filter(|p| !p.is_empty())
            .collect();
    }
    if let Some(folders_raw) = get_str("home_folders") {
        s.home_folders = parse_comet_folders(&folders_raw);
    }
    if let Some(order_raw) = get_str("home_order") {
        s.home_order = order_raw
            .split(',')
            .map(|p| p.trim().to_string())
            .filter(|p| !p.is_empty() && p != "~")
            .collect();
    }

    Ok(s.validated())
}

/// Parses Comet OS folder string:
/// `folder_1=Games|pkg1,pkg2;folder_2=Music|pkg3,pkg4`
pub fn parse_comet_folders(raw: &str) -> Vec<FolderDef> {
    raw.split(';')
        .filter_map(|entry| {
            let trimmed = entry.trim();
            if trimmed.is_empty() {
                return None;
            }
            let (id, rest) = trimmed.split_once('=')?;
            let (name, pkgs_str) = rest.split_once('|')?;
            let packages: Vec<String> = pkgs_str
                .split(',')
                .map(|p| p.trim().to_string())
                .filter(|p| !p.is_empty())
                .collect();
            if name.trim().is_empty() || packages.is_empty() {
                return None;
            }
            Some(FolderDef {
                id: id.trim().to_string(),
                name: name.trim().to_string(),
                packages,
            })
        })
        .collect()
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct CometImportSummary {
    pub settings: SoraSettings,
    pub folders_imported: usize,
    pub dock_imported: usize,
    pub hidden_imported: usize,
}
