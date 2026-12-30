use serde::{Deserialize, Serialize};
use std::cmp::Ordering;
use std::collections::HashSet;

use crate::utils::normalize_text;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct AppInfo {
    pub package_name: String,
    pub activity_name: String,
    pub label: String,
    #[serde(default)]
    pub category: String,
    #[serde(default)]
    pub is_system: bool,
    #[serde(default)]
    pub is_favorite: bool,
    #[serde(default)]
    pub is_hidden: bool,
    #[serde(default)]
    pub install_time_ms: i64,
}

impl AppInfo {
    pub fn unique_key(&self) -> String {
        format!("{}/{}", self.package_name, self.activity_name)
    }
}

/// Infer a clean display category when Android doesn't report one.
pub fn infer_category(app: &AppInfo) -> String {
    let provided = app.category.trim();
    if !provided.is_empty() && provided != "Other" {
        return provided.to_string();
    }

    let pkg = app.package_name.to_lowercase();
    let lbl = app.label.to_lowercase();

    let matches_any = |needles: &[&str]| {
        needles
            .iter()
            .any(|n| pkg.contains(n) || lbl.contains(n))
    };

    if matches_any(&[
        "whatsapp", "telegram", "instagram", "facebook", "twitter", "x.com",
        "tiktok", "snapchat", "discord", "threads", "messenger", "line",
        "signal", "linkedin", "reddit", "pinterest",
    ]) {
        "Social".to_string()
    } else if matches_any(&[
        "youtube", "spotify", "netflix", "music", "video", "gallery", "photo",
        "camera", "twitch", "soundcloud", "vlc", "mxtech", "plex", "disney",
    ]) {
        "Media".to_string()
    } else if matches_any(&[
        "game", "pubg", "genshin", "mobilelegends", "roblox", "minecraft",
        "freefire", "codm", "chess", "supercell", "unity",
    ]) {
        "Games".to_string()
    } else if matches_any(&[
        "chrome", "firefox", "brave", "opera", "edge", "browser", "gmail",
        "mail", "docs", "sheet", "drive", "notion", "obsidian", "calendar",
        "notes", "keep", "slack", "zoom", "meet", "office", "word", "excel",
    ]) {
        "Productivity".to_string()
    } else if matches_any(&[
        "settings", "calculator", "clock", "alarm", "files", "manager",
        "compass", "recorder", "flashlight", "weather", "maps", "translate",
        "terminal", "termux", "code", "wallet", "bank", "dana", "gopay", "ovo",
    ]) {
        "Tools".to_string()
    } else if app.is_system {
        "System".to_string()
    } else {
        "Other".to_string()
    }
}

/// Deduplicate, enrich categories, and sort applications alphabetically (case-insensitive).
pub fn normalize_and_sort_apps(mut apps: Vec<AppInfo>) -> Vec<AppInfo> {
    let mut seen = HashSet::with_capacity(apps.len());
    apps.retain(|a| {
        if a.package_name.trim().is_empty() || a.label.trim().is_empty() {
            return false;
        }
        seen.insert(a.unique_key())
    });

    for app in &mut apps {
        app.label = app.label.trim().to_string();
        app.category = infer_category(app);
    }

    apps.sort_by(|a, b| {
        let na = normalize_text(&a.label);
        let nb = normalize_text(&b.label);
        match na.cmp(&nb) {
            Ordering::Equal => a.package_name.cmp(&b.package_name),
            ord => ord,
        }
    });

    apps
}
