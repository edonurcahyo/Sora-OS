use serde::{Deserialize, Serialize};
use std::collections::{HashMap, HashSet};

use crate::app::AppInfo;
use crate::settings::SoraSettings;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct HomeLayout {
    pub dock: Vec<AppInfo>,
    pub pages: Vec<Vec<AppInfo>>,
    pub columns: i32,
    pub rows: i32,
    pub dock_size: i32,
}

const DEFAULT_DOCK_HINTS: &[&str] = &[
    "dialer",
    "phone",
    "telecom",
    "messaging",
    "mms",
    "messages",
    "whatsapp",
    "chrome",
    "browser",
    "camera",
];

/// Compute a clean multi-page Home Screen layout:
/// - Places user-pinned dock apps (or smart defaults: Phone, Messages, Browser, Camera) in the dock.
/// - Distributes remaining visible apps across pages honoring grid_columns * grid_rows.
/// - Reserves top 1 row on page 0 visually for the Sora clock/date header, so page 0 fits
///   `columns * (rows - 1)` items (at least `columns * 2`).
pub fn compute_home_layout(apps: &[AppInfo], settings: &SoraSettings) -> HomeLayout {
    let s = settings.clone().validated();
    let hidden: HashSet<&str> = s.hidden_packages.iter().map(|x| x.as_str()).collect();
    let favs: HashSet<&str> = s.favorite_packages.iter().map(|x| x.as_str()).collect();

    let visible: Vec<AppInfo> = apps
        .iter()
        .filter(|a| !a.is_hidden && !hidden.contains(a.package_name.as_str()))
        .cloned()
        .map(|mut a| {
            if favs.contains(a.package_name.as_str()) {
                a.is_favorite = true;
            }
            a
        })
        .collect();

    let by_pkg: HashMap<&str, &AppInfo> = visible
        .iter()
        .map(|a| (a.package_name.as_str(), a))
        .collect();

    let mut used_pkgs: HashSet<String> = HashSet::new();
    let mut dock: Vec<AppInfo> = Vec::with_capacity(s.dock_size as usize);

    // 1. Pinned dock packages first
    for pkg in &s.dock_packages {
        if dock.len() >= s.dock_size as usize {
            break;
        }
        if let Some(app) = by_pkg.get(pkg.as_str()) {
            if used_pkgs.insert(app.package_name.clone()) {
                dock.push((*app).clone());
            }
        }
    }

    // 2. Smart fill dock if empty or short
    if dock.is_empty() {
        for hint in DEFAULT_DOCK_HINTS {
            if dock.len() >= s.dock_size as usize {
                break;
            }
            if let Some(app) = visible.iter().find(|a| {
                !used_pkgs.contains(&a.package_name)
                    && (a.package_name.to_lowercase().contains(hint)
                        || a.label.to_lowercase().contains(hint))
            }) {
                used_pkgs.insert(app.package_name.clone());
                dock.push(app.clone());
            }
        }
        // Final fallback: first visible apps
        for app in &visible {
            if dock.len() >= s.dock_size as usize {
                break;
            }
            if used_pkgs.insert(app.package_name.clone()) {
                dock.push(app.clone());
            }
        }
    }

    // 3. Remaining apps distributed into pages (favorites first on page 0)
    let mut remaining: Vec<AppInfo> = visible
        .into_iter()
        .filter(|a| !used_pkgs.contains(&a.package_name))
        .collect();

    remaining.sort_by(|a, b| {
        b.is_favorite
            .cmp(&a.is_favorite)
            .then_with(|| a.label.to_lowercase().cmp(&b.label.to_lowercase()))
    });

    let page0_cap = ((s.grid_columns * (s.grid_rows - 1).max(2)) as usize).max(4);
    let page_n_cap = (s.grid_columns * s.grid_rows) as usize;

    let mut pages: Vec<Vec<AppInfo>> = Vec::new();

    if remaining.is_empty() {
        pages.push(Vec::new());
    } else {
        let take0 = page0_cap.min(remaining.len());
        pages.push(remaining[..take0].to_vec());
        let mut idx = take0;

        while idx < remaining.len() {
            let end = (idx + page_n_cap).min(remaining.len());
            pages.push(remaining[idx..end].to_vec());
            idx = end;
        }
    }

    HomeLayout {
        dock,
        pages,
        columns: s.grid_columns,
        rows: s.grid_rows,
        dock_size: s.dock_size,
    }
}
