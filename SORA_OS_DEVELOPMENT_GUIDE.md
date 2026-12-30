# Sora OS — Development Guide & Master Blueprint

> **Sora OS** — Rust-powered native Android launcher · Sky-Glass minimalism · iOS-inspired · Native Android integration  
> Editor: **Visual Studio Code ONLY** (Android Studio tidak diperlukan) · Target: **Android API 26+** · Device uji utama: **Realme C25s (Android 13, `arm64-v8a`)**

Dokumen ini adalah hasil konversi menyeluruh dari blueprint awal *EdoLauncher* menjadi **Sora OS**, dilengkapi hasil audit environment Windows lokal dan referensi token desain dari [`design-system/sora-os/MASTER.md`](design-system/sora-os/MASTER.md).

---

## 1. Keputusan Teknologi & Identitas Project

| Bagian | Keputusan |
|---|---|
| Brand / Display Name | **Sora OS** |
| Android Package / App ID | `com.soraos.launcher` |
| Main Core Language | **Rust** (`sora_core`, `cdylib` → `libsora_core.so`) |
| Android Integration | **Kotlin** |
| UI Framework | **Native Android Views** (`Custom View`, `Canvas`, `RecyclerView`, `FrameLayout`, `ConstraintLayout`, `ValueAnimator`, `ObjectAnimator`) |
| Rust ↔ Kotlin Bridge | **JNI** (batch data exchange, minimal overhead) |
| Build System | **Cargo (`cargo-ndk`) + Gradle Kotlin DSL (`gradlew.bat`)** |
| SDK Targets | `minSdk = 26`, `compileSdk = 35`, `targetSdk = 35` |
| Priority ABI | `arm64-v8a` (Realme C25s, Android 13) |
| IDE | **VS Code ONLY** + PowerShell integrated terminal |
| Architecture | Modular (`rust-core/` · `bridge/` · `system/` · `ui/` · `theme/`) |
| Design System | *Sora Clear Glass* — lihat `design-system/sora-os/MASTER.md` |

---

## 2. Catatan Khusus Environment Windows Anda

Hasil audit awal mesin pengembangan:
- **OS & RAM:** Windows 10 Pro (22H2) x64, Intel i5-7200U, **8 GB RAM** → konfigurasikan `gradle.properties` hemat memori (`org.gradle.jvmargs=-Xmx1536m -XX:MaxMetaspaceSize=512m`).
- **Storage:** Drive `C:` **~90% penuh (~24.5 GB free)**, sedangkan `D:` (~141 GB free) dan `E:` (~204 GB free). **Sangat direkomendasikan** menempatkan `RUSTUP_HOME`, `CARGO_HOME`, dan `GRADLE_USER_HOME` di **`D:\Dev\...`** (atau `E:\Dev\...`).
- **Spasi pada path folder:** Workspace berada di `c:\xampp\htdocs\Sora OS`. Selalu bungkus path dengan tanda kutip `"..."` di semua perintah PowerShell/skrip. Jika NDK/CMake mengalami kendala spasi di kemudian hari, gunakan directory junction tanpa spasi (mis. `New-Item -ItemType Junction -Path D:\Dev\SoraOS -Target "c:\xampp\htdocs\Sora OS"`).
- **Sudah terpasang:** Java 17 & 21 (`C:\Program Files\Java\`), Git, VS Code, Python 3.14, Node, Android SDK (`platforms`: 29/32/33/34/35; `build-tools`: 29.0.3–36.1.0; `platform-tools`).
- **Perlu dilengkapi di Phase 1:** `rustup`/`rustc`/`cargo`, `cargo-ndk`, target Android Rust (`aarch64-linux-android`, `armv7-linux-androideabi`, `x86_64-linux-android`), `cmdline-tools` (`sdkmanager`), **Android NDK**, `JAVA_HOME` (JDK 17), `ANDROID_HOME`, `ANDROID_NDK_HOME`, merapikan duplikasi `adb`, serta ekstensi VS Code `rust-lang.rust-analyzer`.

Jalankan pemeriksaan kapan saja dengan:
```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\check-env.ps1
```

---

## 3. Master Prompt — Salin Seluruh Isi

```text
PROJECT MASTER PROMPT — SORA OS
Act as a Senior Rust Developer, Android Native Developer, and Software Architect.
I want to build a fully functional Android launcher named Sora OS.

1. Project Overview
Sora OS is a custom Android launcher inspired by the visual design of iOS, Comet OS, and Void Launcher, with its own original "Sora Clear Glass" visual identity.
The goal is to create a modern, lightweight, elegant, customizable, and smooth Android launcher.
This must be a REAL Android launcher application, not a web application, mockup, or static UI prototype.
The application must be installable as an APK and selectable as the default Android Home application.

2. Development Environment
Operating System: Windows 10/11.
Main IDE: Visual Studio Code ONLY.
Android Studio must NOT be required as a development IDE.
Rust toolchain: stable (Cargo + cargo-ndk).
Android SDK Command-line Tools, Platform Tools, Build Tools, Android NDK.
Java JDK 17 (compatible with Gradle & AGP).
Gradle Wrapper (gradlew.bat).
Kotlin for Android system integration.
All coding, project management, compilation, debugging, and testing instructions must be compatible with VS Code and PowerShell.
Note: Always quote paths because the workspace folder name ("Sora OS") contains a space. Respect tight RAM (8 GB) and limited C: drive space (prefer D:\Dev\ for RUSTUP_HOME, CARGO_HOME, and GRADLE_USER_HOME).

3. Technology Stack
Rust Core (sora_core -> libsora_core.so):
- Rust stable, Cargo, cdylib.
- jni crate for communication with Kotlin.
- cargo-ndk for Android native compilation.
- serde and serde_json for batch serialization.
- thiserror for structured error handling.

Android Integration:
- Kotlin, Android SDK, Native Android Views, AndroidManifest.xml.
- PackageManager, Intent API, WallpaperManager, AppWidgetHost, Activity/BroadcastReceiver APIs.

UI:
- Native Android UI components only: Custom View, Canvas, RecyclerView, FrameLayout, ConstraintLayout, ValueAnimator, ObjectAnimator, native touch and gesture handling.
- Do NOT use React Native, Flutter, WebView, or Jetpack Compose for the initial implementation.
- Follow design-system/sora-os/MASTER.md for all color tokens, typography, spacing, radii, blur fallback, motion, touch targets (>= 48dp), safe areas, and accessibility rules.

4. Architecture
Use a modular architecture with clear separation:
- Rust Core: business logic, app data model, sorting, fuzzy search & highlight ranges, settings schema & validation, layout state.
- Android Bridge: JNI communication (SoraBridge.kt <-> lib.rs).
- Android System Layer: app discovery, icon LRU caching, app launching, wallpaper, package broadcast receiver, widgets.
- UI Layer: home screen, frosted dock, app drawer, search, widgets, edit mode, settings.
- Settings Layer: persistent storage & live apply without launcher restart.
Avoid unnecessary JNI calls; use efficient batch data exchange.

5. Main Features
- Home Screen: Sora Clear Glass design, customizable icon grid, frosted bottom dock, clock & date (tabular numerals), custom wallpaper, multiple pages, smooth horizontal transitions.
- Application Management: discover launchable apps, icons & labels, launch via Intent, hide/show, alphabetical sort, handle install/remove/update events.
- App Drawer: all launchable apps, instant fuzzy search with match highlighting, alphabetical sorting, fast smooth scrolling, optional categories, helpful empty state.
- Gesture System: swipe up (App Drawer), swipe down (Search), horizontal swipe (pages), long-press icon (edit mode), long-press empty area (customization), tap (launch). Avoid conflicts with Android 13 edge back gesture, and provide non-gesture visible affordances.
- Customization: icon packs, icon size, grid rows/columns, dock apps, label visibility, Light/Dark/OLED themes, animation duration & reduced motion support, gesture actions.
- Widgets: clock/date component + native Android AppWidgetHost support.
- Performance: fast app discovery, lazy icon loading & LRU cache, bounded RenderEffect blur (API 31+) with translucent fallback (API 26-30), no unnecessary background services.

6. Android Compatibility & Identifiers
- Package name / Application ID: com.soraos.launcher
- Rust crate / library: sora_core (libsora_core.so)
- JNI prefix: Java_com_soraos_launcher_...
- Min SDK: 26 · Compile/Target SDK: 35
- Primary test device: Realme C25s, Android 13, arm64-v8a
- Handle Android 11+ package visibility (<queries>) and edge-to-edge WindowInsetsCompat.
- Selectable as default Home application through standard Android launcher mechanism.

7. Project Structure
Sora OS/
├── SORA_OS_DEVELOPMENT_GUIDE.md
├── design-system/sora-os/MASTER.md
├── README.md
├── android/
│   ├── app/src/main/
│   │   ├── java/com/soraos/launcher/
│   │   │   ├── MainActivity.kt
│   │   │   ├── bridge/
│   │   │   ├── system/
│   │   │   ├── ui/
│   │   │   └── theme/
│   │   ├── jniLibs/arm64-v8a/
│   │   ├── res/
│   │   └── AndroidManifest.xml
│   ├── gradle/
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   ├── gradle.properties
│   └── gradlew.bat
├── rust-core/
│   ├── src/
│   │   ├── lib.rs
│   │   ├── app/
│   │   ├── search/
│   │   ├── settings/
│   │   ├── layout/
│   │   └── utils/
│   └── Cargo.toml
├── scripts/
└── docs/

8. Coding Standards & Workflow
- Write clean, maintainable, production-oriented code.
- Never provide pseudocode when executable code is requested.
- Never leave TODO placeholders in features claimed to be implemented.
- Never fabricate build or test results.
- Verify compilation after every meaningful stage before proceeding.
- Develop incrementally, one phase at a time.
- Do not copy Apple proprietary assets or trademarks.
- Never promise privileged OS toggles (Wi-Fi/Bluetooth/Quick Settings) unavailable to normal launchers.
```

---

## 4. Prompt Pengembangan Per Tahap (Phase 1–10)

### Phase 1 — Development Environment Setup
```text
PHASE 1 — DEVELOPMENT ENVIRONMENT SETUP (SORA OS)
Prepare my Windows development environment for Sora OS using VS Code exclusively.
Tasks:
1. Run scripts/check-env.ps1 to inspect actual paths (do not assume paths).
2. Install missing dependencies without Android Studio:
   - Rust stable via rustup (prefer D:\Dev\rustup and D:\Dev\cargo due to low C: disk space)
   - cargo-ndk
   - Rust targets: aarch64-linux-android, armv7-linux-androideabi, x86_64-linux-android
   - Android SDK cmdline-tools and Android NDK
3. Configure JAVA_HOME (JDK 17), ANDROID_HOME, ANDROID_NDK_HOME, and resolve duplicate adb in PATH.
4. Recommend/install VS Code extension: rust-lang.rust-analyzer.
5. Connect Realme C25s via USB debugging and verify adb devices.
6. Verify Rust compilation capability for aarch64-linux-android.
Do not proceed to Phase 2 until environment checks pass.
```

### Phase 2 — Project Initialization
```text
PHASE 2 — PROJECT INITIALIZATION (SORA OS)
Create the initial Sora OS monorepo:
- Android project with Gradle Kotlin DSL + gradlew.bat (no Android Studio).
- Rust library crate `sora_core` (cdylib) under rust-core/.
- Package name & applicationId: com.soraos.launcher
- minSdk = 26, compileSdk = 35, targetSdk = 35, ABI focus arm64-v8a.
- gradle.properties tuned for 8 GB RAM (-Xmx1536m).
- HOME + DEFAULT intent-filter in AndroidManifest.xml.
- README.md with PowerShell setup & build instructions.
Do not add advanced launcher features yet. Verify gradlew.bat assembleDebug succeeds.
```

### Phase 3 — Rust and Kotlin JNI Integration
```text
PHASE 3 — RUST AND KOTLIN INTEGRATION (SORA OS)
Implement JNI bridge between sora_core (libsora_core.so) and Kotlin (SoraBridge.kt):
- Configure Rust as cdylib with JNI exports prefixed Java_com_soraos_launcher_.
- Load libsora_core.so safely in Kotlin.
- Implement a Rust function returning a String and a function accepting a String.
- Safe error handling (thiserror -> structured result/exception mapping).
- Create scripts/build-rust.ps1 using cargo-ndk to build arm64-v8a and copy .so to android/app/src/main/jniLibs/arm64-v8a/.
- Display a message generated by Rust in MainActivity.
- Verify APK build and ADB installation on Realme C25s.
```

### Phase 4 — Android Application Discovery
```text
PHASE 4 — ANDROID APPLICATION DISCOVERY (SORA OS)
Implement installed app discovery for Sora OS:
- Kotlin: PackageManager query + Android 11+ <queries> in Manifest, icons with lazy loading & LRU cache, Intent launch with error handling, BroadcastReceiver for package added/removed/changed.
- Rust (sora_core::app & sora_core::search): AppInfo model, alphabetical sorting, search indexing, batch JSON exchange via JNI (sync_apps).
- Verify discovered apps list and launch real apps on Realme C25s.
```

### Phase 5 — Sora OS Home Screen UI
```text
PHASE 5 — SORA OS HOME SCREEN
Build the Sora OS Home Screen following design-system/sora-os/MASTER.md:
- Native Android Views & custom View/Canvas (no Compose/WebView/Flutter/RN).
- Clock & date (tabular numerals), customizable icon grid (squircle default), frosted bottom dock (RenderEffect API 31+ with translucent fallback API 26-30), custom wallpaper, multi-page horizontal swipe, Light/Dark/OLED tokens, WindowInsetsCompat safe areas.
- Optimize for Realme C25s (Android 13, Helio G85, limited RAM).
- Verify Sora OS can be set as Default Home launcher.
```

### Phase 6 — App Drawer and Search
```text
PHASE 6 — APP DRAWER AND SEARCH (SORA OS)
Implement the Sora OS App Drawer:
- Swipe-up gesture + visible search pill affordance (no gesture-only trap).
- Optimized RecyclerView, alphabetical sorting, fast scroller, optional categories.
- Instant fuzzy search powered by Rust Core with match-range highlighting.
- Friendly empty state with clear-query action.
- Preserve search state appropriately and minimize unnecessary UI refreshes.
```

### Phase 7 — Gesture and Animation System
```text
PHASE 7 — GESTURE AND ANIMATION SYSTEM (SORA OS)
Implement native touch gestures & motion tokens from design-system/sora-os/MASTER.md:
- Swipe up: App Drawer.
- Swipe down: Search.
- Swipe left/right: Home pages (do not conflict with Android 13 edge back gesture).
- Long-press icon: Edit mode.
- Long-press empty space: Customization sheet.
- Tap icon: Launch app (90ms subtle press feedback without shifting layout bounds).
- Respect OS reduced motion (ANIMATOR_DURATION_SCALE == 0f).
- Handle touch cancellation cleanly and test every gesture on Realme C25s.
```

### Phase 8 — Customization System
```text
PHASE 8 — CUSTOMIZATION SYSTEM (SORA OS)
Implement Sora OS customization:
- Wallpaper picker, icon size, icon shape (squircle/circular), grid rows & columns, dock apps, label toggle, Light/Dark/OLED themes, animation duration, gesture actions, third-party icon pack support, reset-to-default.
- Rust Core: settings schema, defaults & validation.
- Kotlin: persistent storage & live UI updates without restarting launcher.
```

### Phase 9 — Widgets and Advanced Features
```text
PHASE 9 — WIDGETS AND ADVANCED FEATURES (SORA OS)
Extend Sora OS with native Android widgets & extras:
- Android AppWidgetHost (add, configure, resize, remove, persist placement).
- Customizable clock & date widget.
- App hiding, favorites, edit mode polish, backup/restore JSON settings.
- Verify compatibility on Android 13 without privileged API assumptions.
```

### Phase 10 — Performance, Testing, and Final Release
```text
PHASE 10 — PERFORMANCE, TESTING AND RELEASE (SORA OS)
Prepare Sora OS for daily use:
- Profile RAM/CPU on Realme C25s, optimize Rust data structures, batch JNI calls, LRU icon cache, zero leaks, process recreation & reboot recovery.
- Verify API 26+, arm64-v8a, gesture nav & 3-button nav, different screen densities, Light/Dark contrast >= 4.5:1, touch targets >= 48dp.
- Configure release signing, build assembleRelease APK, verify installation, and publish release notes & final report.
```

---

## 5. Prompt Konsistensi Antar-Sesi

```text
Continue working on the existing Sora OS project.
Before making changes:
1. Inspect the existing project structure.
2. Read README.md, SORA_OS_DEVELOPMENT_GUIDE.md, design-system/sora-os/MASTER.md, and relevant source files.
3. Identify the last completed development phase.
4. Check existing Rust (sora_core) and Kotlin (com.soraos.launcher) implementations and JNI signatures.
5. Check current build status.

Important rules:
- Do not recreate the project from scratch.
- Do not overwrite working implementations unnecessarily.
- Maintain compatibility between Rust JNI exports and Kotlin declarations.
- Maintain the existing architecture, Sora Clear Glass design tokens, and coding conventions.
- Do not introduce unnecessary dependencies.
- Do not implement future phases unless requested.
- Always quote paths containing "Sora OS" in PowerShell commands.
- Build and verify after every significant modification.

At the end, summarize:
- Files created / modified
- Features implemented
- Build and test results
- Remaining issues
- Recommended next step
```
