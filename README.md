# Sora OS

> **Rust-powered native Android launcher** · *Sora Clear Glass* design system · **VS Code ONLY**

- **Package / App ID:** `com.soraos.launcher`
- **Rust Core:** `sora_core` (`libsora_core.so`, `arm64-v8a`)
- **UI:** Native Android Views (no Compose, WebView, Flutter, or React Native)
- **Compatibility:** Android API 26+ (tested on Realme C25s, Android 13 / API 33)

## Documentation
- Blueprint & Phase 1–10 Guide: [`SORA_OS_DEVELOPMENT_GUIDE.md`](SORA_OS_DEVELOPMENT_GUIDE.md)
- Design System Tokens: [`design-system/sora-os/MASTER.md`](design-system/sora-os/MASTER.md)

## Quick Build Commands (PowerShell)

```powershell
# 1. Validate local environment
powershell -ExecutionPolicy Bypass -File ".\scripts\check-env.ps1"

# 2. Run Rust core unit tests
Push-Location ".\rust-core"; cargo test; Pop-Location

# 3. Build Rust ARM64 shared library (libsora_core.so)
powershell -ExecutionPolicy Bypass -File ".\scripts\build-rust.ps1"

# 4. Build APK, install, and launch on connected device
powershell -ExecutionPolicy Bypass -File ".\scripts\build-install.ps1"
```

## Features Included
- **Rust Core (`sora_core`)**: App sorting, category inference, fuzzy search with UTF-16 match highlights, settings schema & validation, multi-page Home layout computation.
- **Sora Clear Glass Home Screen**: Live wallpaper backdrop, tabular-numeral Clock & Date, multi-page swipeable grid, frosted bottom dock, visible Search Pill affordance, animated pill page indicator.
- **App Drawer & Search**: Category chips, instant Rust-powered fuzzy search with highlighted match spans, A–Z fast scrubber rail, helpful empty state.
- **Gestures & Motion**: Swipe up (App Drawer), swipe down (Search / Notification Shade), Android 13 edge back-gesture safe guard, tactile `90ms` icon press feedback, OS reduced-motion respect.
- **Customization Settings**: Dark Glass / OLED Pure / Light Sky / System themes, Squircle/Circular icons, icon size slider, grid rows & columns, dock size, labels toggle, blur toggle, animation speed, third-party icon pack support, hidden apps manager, clipboard JSON backup/restore, reset defaults.
- **Native Widgets**: `AppWidgetHost` page to add, resize, remove, and persist real Android app widgets.
