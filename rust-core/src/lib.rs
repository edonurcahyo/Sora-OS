pub mod app;
pub mod layout;
pub mod search;
pub mod settings;
pub mod utils;

use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;

use crate::app::{normalize_and_sort_apps, AppInfo};
use crate::layout::compute_home_layout;
use crate::search::search_apps;
use crate::settings::SoraSettings;

pub const CORE_VERSION: &str = "sora_core 0.1.0";

fn jstring_to_string(env: &mut JNIEnv, input: JString) -> String {
    env.get_string(&input)
        .map(|s| s.into())
        .unwrap_or_default()
}

fn string_to_jstring(env: &mut JNIEnv, value: &str) -> jstring {
    env.new_string(value)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

fn error_json(msg: &str) -> String {
    serde_json::json!({ "error": msg }).to_string()
}

#[no_mangle]
pub extern "system" fn Java_com_soraos_launcher_bridge_SoraBridge_getCoreVersion(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    string_to_jstring(&mut env, CORE_VERSION)
}

#[no_mangle]
pub extern "system" fn Java_com_soraos_launcher_bridge_SoraBridge_echoGreeting(
    mut env: JNIEnv,
    _class: JClass,
    name: JString,
) -> jstring {
    let name_str = jstring_to_string(&mut env, name);
    let clean = name_str.trim();
    let msg = if clean.is_empty() {
        format!("Sora OS Core ready ({CORE_VERSION})")
    } else {
        format!("Hello from Rust, {clean}! ({CORE_VERSION})")
    };
    string_to_jstring(&mut env, &msg)
}

#[no_mangle]
pub extern "system" fn Java_com_soraos_launcher_bridge_SoraBridge_syncAndSortApps(
    mut env: JNIEnv,
    _class: JClass,
    apps_json: JString,
) -> jstring {
    let raw = jstring_to_string(&mut env, apps_json);
    let result = match serde_json::from_str::<Vec<AppInfo>>(&raw) {
        Ok(apps) => {
            let sorted = normalize_and_sort_apps(apps);
            serde_json::to_string(&sorted).unwrap_or_else(|e| error_json(&e.to_string()))
        }
        Err(e) => error_json(&format!("syncAndSortApps: {e}")),
    };
    string_to_jstring(&mut env, &result)
}

#[no_mangle]
pub extern "system" fn Java_com_soraos_launcher_bridge_SoraBridge_searchApps(
    mut env: JNIEnv,
    _class: JClass,
    apps_json: JString,
    query: JString,
    category: JString,
) -> jstring {
    let raw = jstring_to_string(&mut env, apps_json);
    let q = jstring_to_string(&mut env, query);
    let cat = jstring_to_string(&mut env, category);
    let result = match serde_json::from_str::<Vec<AppInfo>>(&raw) {
        Ok(apps) => {
            let matches = search_apps(&apps, &q, &cat, false);
            serde_json::to_string(&matches).unwrap_or_else(|e| error_json(&e.to_string()))
        }
        Err(e) => error_json(&format!("searchApps: {e}")),
    };
    string_to_jstring(&mut env, &result)
}

#[no_mangle]
pub extern "system" fn Java_com_soraos_launcher_bridge_SoraBridge_validateSettings(
    mut env: JNIEnv,
    _class: JClass,
    settings_json: JString,
) -> jstring {
    let raw = jstring_to_string(&mut env, settings_json);
    let parsed: SoraSettings = serde_json::from_str(&raw).unwrap_or_default();
    let valid = parsed.validated();
    let out = serde_json::to_string(&valid).unwrap_or_else(|e| error_json(&e.to_string()));
    string_to_jstring(&mut env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_soraos_launcher_bridge_SoraBridge_computeHomeLayout(
    mut env: JNIEnv,
    _class: JClass,
    apps_json: JString,
    settings_json: JString,
) -> jstring {
    let raw_apps = jstring_to_string(&mut env, apps_json);
    let raw_settings = jstring_to_string(&mut env, settings_json);
    let settings: SoraSettings = serde_json::from_str(&raw_settings).unwrap_or_default();
    let result = match serde_json::from_str::<Vec<AppInfo>>(&raw_apps) {
        Ok(apps) => {
            let sorted = normalize_and_sort_apps(apps);
            let layout = compute_home_layout(&sorted, &settings);
            serde_json::to_string(&layout).unwrap_or_else(|e| error_json(&e.to_string()))
        }
        Err(e) => error_json(&format!("computeHomeLayout: {e}")),
    };
    string_to_jstring(&mut env, &result)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sample_apps() -> Vec<AppInfo> {
        vec![
            AppInfo {
                package_name: "com.whatsapp".into(),
                activity_name: ".Main".into(),
                label: "WhatsApp".into(),
                category: String::new(),
                is_system: false,
                is_favorite: true,
                is_hidden: false,
                install_time_ms: 0,
            },
            AppInfo {
                package_name: "com.android.chrome".into(),
                activity_name: ".Main".into(),
                label: "Chrome".into(),
                category: String::new(),
                is_system: true,
                is_favorite: false,
                is_hidden: false,
                install_time_ms: 0,
            },
            AppInfo {
                package_name: "com.secret.app".into(),
                activity_name: ".Main".into(),
                label: "Secret".into(),
                category: String::new(),
                is_system: false,
                is_favorite: false,
                is_hidden: true,
                install_time_ms: 0,
            },
            AppInfo {
                package_name: "com.google.android.dialer".into(),
                activity_name: ".Main".into(),
                label: "Phone".into(),
                category: String::new(),
                is_system: true,
                is_favorite: false,
                is_hidden: false,
                install_time_ms: 0,
            },
            AppInfo {
                package_name: "com.android.camera".into(),
                activity_name: ".Main".into(),
                label: "Camera".into(),
                category: String::new(),
                is_system: true,
                is_favorite: false,
                is_hidden: false,
                install_time_ms: 0,
            },
            AppInfo {
                package_name: "com.spotify.music".into(),
                activity_name: ".Main".into(),
                label: "Spotify".into(),
                category: String::new(),
                is_system: false,
                is_favorite: false,
                is_hidden: false,
                install_time_ms: 0,
            },
        ]
    }

    #[test]
    fn sorts_and_infers_categories() {
        let sorted = normalize_and_sort_apps(sample_apps());
        assert_eq!(sorted[0].label, "Camera");
        assert_eq!(sorted[0].category, "Media");
        let wa = sorted.iter().find(|a| a.package_name == "com.whatsapp").unwrap();
        assert_eq!(wa.category, "Social");
    }

    #[test]
    fn fuzzy_search_and_highlights() {
        let sorted = normalize_and_sort_apps(sample_apps());
        let res = search_apps(&sorted, "wa", "All", false);
        assert_eq!(res[0].label, "WhatsApp");
        assert!(!res[0].match_ranges.is_empty());
        assert!(res.iter().all(|r| r.label != "Secret"));
    }

    #[test]
    fn prefix_search_beats_fuzzy() {
        let sorted = normalize_and_sort_apps(sample_apps());
        let res = search_apps(&sorted, "sp", "All", false);
        assert_eq!(res[0].label, "Spotify");
        assert_eq!(res[0].match_ranges, vec![[0, 2]]);
    }

    #[test]
    fn validates_settings_bounds() {
        let invalid = SoraSettings {
            theme_mode: "rainbow".into(),
            icon_shape: "star".into(),
            icon_size_dp: 999,
            grid_columns: 1,
            grid_rows: 100,
            dock_size: 20,
            animation_scale: f32::NAN,
            ..Default::default()
        };
        let valid = invalid.validated();
        assert_eq!(valid.theme_mode, "dark");
        assert_eq!(valid.icon_shape, "squircle");
        assert_eq!(valid.icon_size_dp, 68);
        assert_eq!(valid.grid_columns, 3);
        assert_eq!(valid.grid_rows, 6);
        assert_eq!(valid.dock_size, 5);
        assert_eq!(valid.animation_scale, 1.0);
    }

    #[test]
    fn computes_layout_with_dock_and_hides_hidden_apps() {
        let sorted = normalize_and_sort_apps(sample_apps());
        let settings = SoraSettings::default();
        let layout = compute_home_layout(&sorted, &settings);
        assert_eq!(layout.dock.len(), 4);
        let all_packages: Vec<&str> = layout
            .dock
            .iter()
            .chain(layout.pages.iter().flatten())
            .map(|a| a.package_name.as_str())
            .collect();
        assert!(!all_packages.contains(&"com.secret.app"));
    }
}
