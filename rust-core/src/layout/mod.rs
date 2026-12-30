use serde::{Deserialize, Serialize};
use std::collections::{HashMap, HashSet};

use crate::app::AppInfo;
use crate::settings::SoraSettings;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct HomeFolder {
    pub id: String,
    pub name: String,
    pub apps: Vec<AppInfo>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(tag = "kind", rename_all = "camelCase")]
pub enum HomeEntry {
    App { app: AppInfo },
    Folder { folder: HomeFolder },
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct HomeLayout {
    pub dock: Vec<AppInfo>,
    pub pages: Vec<Vec<HomeEntry>>,
    pub columns: i32,
    pub rows: i32,
    pub dock_size: i32,
}

const DEFAULT_DOCK_HINTS: &[&str] = &[
    "whatsapp",
    "instagram",
    "twitter",
    "musically",
    "dialer",
    "phone",
    "messaging",
    "chrome",
    "camera",
];

/// Compute a clean multi-page Home Screen layout:
/// - Places pinned dock apps (or smart defaults) in the frosted dock.
/// - Groups apps belonging to `home_folders` into frosted 2x2 Folder tiles at the front of Page 0.
/// - Orders remaining apps by `home_order` (Comet backup order), then favorites, then alphabetical.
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

    // 1. Pinned dock packages first (respecting user order!)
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

    // 2. Smart fill dock if empty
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
        for app in &visible {
            if dock.len() >= s.dock_size as usize {
                break;
            }
            if used_pkgs.insert(app.package_name.clone()) {
                dock.push(app.clone());
            }
        }
    }

    // 3. Build Home Screen Folders first (from Comet OS backup / customization)
    let mut entries: Vec<HomeEntry> = Vec::new();
    for fdef in &s.home_folders {
        let mut f_apps: Vec<AppInfo> = Vec::new();
        for pkg in &fdef.packages {
            if let Some(app) = by_pkg.get(pkg.as_str()) {
                if !used_pkgs.contains(&app.package_name) {
                    used_pkgs.insert(app.package_name.clone());
                    f_apps.push((*app).clone());
                }
            }
        }
        if !f_apps.is_empty() {
            entries.push(HomeEntry::Folder {
                folder: HomeFolder {
                    id: fdef.id.clone(),
                    name: fdef.name.clone(),
                    apps: f_apps,
                },
            });
        }
    }

    // 4. Remaining apps ordered by home_order -> favorites -> alphabetical
    let order_map: HashMap<&str, usize> = s
        .home_order
        .iter()
        .enumerate()
        .map(|(idx, p)| (p.as_str(), idx))
        .collect();

    let mut remaining: Vec<AppInfo> = visible
        .into_iter()
        .filter(|a| !used_pkgs.contains(&a.package_name))
        .collect();

    remaining.sort_by(|a, b| {
        let oa = order_map.get(a.package_name.as_str()).copied().unwrap_or(usize::MAX);
        let ob = order_map.get(b.package_name.as_str()).copied().unwrap_or(usize::MAX);
        oa.cmp(&ob)
            .then_with(|| b.is_favorite.cmp(&a.is_favorite))
            .then_with(|| a.label.to_lowercase().cmp(&b.label.to_lowercase()))
    });

    for app in remaining {
        entries.push(HomeEntry::App { app });
    }

    let page0_cap = ((s.grid_columns * (s.grid_rows - 1).max(3)) as usize).max(4);
    let page_n_cap = (s.grid_columns * s.grid_rows) as usize;

    let mut pages: Vec<Vec<HomeEntry>> = Vec::new();
    if entries.is_empty() {
        pages.push(Vec::new());
    } else {
        let take0 = page0_cap.min(entries.len());
        pages.push(entries[..take0].to_vec());
        let mut idx = take0;
        while idx < entries.len() {
            let end = (idx + page_n_cap).min(entries.len());
            pages.push(entries[idx..end].to_vec());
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
