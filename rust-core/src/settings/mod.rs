use serde::{Deserialize, Serialize};
use std::collections::BTreeSet;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
#[serde(rename_all = "camelCase")]
pub struct FolderDef {
    pub id: String,
    pub name: String,
    pub packages: Vec<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
#[serde(rename_all = "camelCase", default)]
pub struct SoraSettings {
    /// "dark" | "light" | "oled" | "system"
    pub theme_mode: String,
    /// "squircle" | "circle"
    pub icon_shape: String,
    /// 16..=50 (% of half-size/width; Comet r:26 = 26)
    pub icon_corner_pct: i32,
    /// 44..=68 dp
    pub icon_size_dp: i32,
    /// 3..=6
    pub grid_columns: i32,
    /// 4..=6
    pub grid_rows: i32,
    /// 6..=28 dp
    pub vertical_spacing_dp: i32,
    /// 4..=5
    pub dock_size: i32,
    /// 16..=46 dp
    pub dock_corner_dp: i32,
    /// 10..=85 % opacity
    pub dock_glass_opacity_pct: i32,
    /// 40..=84 sp
    pub clock_size_sp: i32,
    /// Hex color e.g. "#0A84FF"
    pub accent_color: String,
    pub show_labels: bool,
    pub show_search_pill: bool,
    pub blur_enabled: bool,
    /// 0.0..=2.0 (0 = instant / reduced motion)
    pub animation_scale: f32,
    /// "search" | "notifications"
    pub swipe_down_action: String,
    pub icon_pack_package: String,
    pub dock_packages: Vec<String>,
    pub favorite_packages: Vec<String>,
    pub hidden_packages: Vec<String>,
    pub home_folders: Vec<FolderDef>,
    pub home_order: Vec<String>,
}

impl Default for SoraSettings {
    fn default() -> Self {
        Self {
            theme_mode: "dark".to_string(),
            icon_shape: "squircle".to_string(),
            icon_corner_pct: 26,
            icon_size_dp: 60,
            grid_columns: 4,
            grid_rows: 5,
            vertical_spacing_dp: 18,
            dock_size: 4,
            dock_corner_dp: 42,
            dock_glass_opacity_pct: 22,
            clock_size_sp: 68,
            accent_color: "#0A84FF".to_string(),
            show_labels: false,
            show_search_pill: false,
            blur_enabled: true,
            animation_scale: 1.0,
            swipe_down_action: "search".to_string(),
            icon_pack_package: String::new(),
            dock_packages: Vec::new(),
            favorite_packages: Vec::new(),
            hidden_packages: Vec::new(),
            home_folders: Vec::new(),
            home_order: Vec::new(),
        }
    }
}

fn dedup_vec(items: Vec<String>) -> Vec<String> {
    let mut seen = BTreeSet::new();
    items
        .into_iter()
        .map(|s| s.trim().to_string())
        .filter(|s| !s.is_empty() && seen.insert(s.clone()))
        .collect()
}

impl SoraSettings {
    /// Clamp and normalize untrusted JSON settings into valid safe bounds.
    pub fn validated(mut self) -> Self {
        self.theme_mode = match self.theme_mode.to_lowercase().as_str() {
            "light" | "dark" | "oled" | "system" => self.theme_mode.to_lowercase(),
            _ => "dark".to_string(),
        };
        self.icon_shape = match self.icon_shape.to_lowercase().as_str() {
            "circle" | "squircle" => self.icon_shape.to_lowercase(),
            _ => "squircle".to_string(),
        };
        self.swipe_down_action = match self.swipe_down_action.to_lowercase().as_str() {
            "search" | "notifications" => self.swipe_down_action.to_lowercase(),
            _ => "search".to_string(),
        };
        self.icon_corner_pct = self.icon_corner_pct.clamp(16, 50);
        self.icon_size_dp = self.icon_size_dp.clamp(44, 68);
        self.grid_columns = self.grid_columns.clamp(3, 6);
        self.grid_rows = self.grid_rows.clamp(4, 6);
        self.vertical_spacing_dp = self.vertical_spacing_dp.clamp(6, 28);
        self.dock_size = self.dock_size.clamp(4, 5);
        self.dock_corner_dp = self.dock_corner_dp.clamp(16, 46);
        self.dock_glass_opacity_pct = self.dock_glass_opacity_pct.clamp(10, 85);
        self.clock_size_sp = self.clock_size_sp.clamp(40, 84);
        if !self.accent_color.starts_with('#')
            || (self.accent_color.len() != 7 && self.accent_color.len() != 9)
        {
            self.accent_color = "#0A84FF".to_string();
        }
        self.animation_scale = if self.animation_scale.is_finite() {
            self.animation_scale.clamp(0.0, 2.0)
        } else {
            1.0
        };
        self.icon_pack_package = self.icon_pack_package.trim().to_string();
        self.dock_packages = dedup_vec(self.dock_packages);
        self.dock_packages.truncate(self.dock_size as usize);
        self.favorite_packages = dedup_vec(self.favorite_packages);
        self.hidden_packages = dedup_vec(self.hidden_packages);
        self.home_folders = self
            .home_folders
            .into_iter()
            .filter_map(|mut f| {
                f.name = f.name.trim().to_string();
                f.packages = dedup_vec(f.packages);
                if f.name.is_empty() || f.packages.is_empty() {
                    None
                } else {
                    Some(f)
                }
            })
            .collect();
        self.home_order = dedup_vec(self.home_order);
        self
    }
}
