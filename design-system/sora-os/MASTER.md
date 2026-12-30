# Sora OS — Design System (`MASTER.md`)

> **Visual Identity:** *Sora Clear Glass* (*Sora* = langit / sky)  
> **Platform:** Native Android Views (API 26–35 · target device: Realme C25s / Android 13 / `arm64-v8a`)  
> **Synthesized via:** `ui-ux-pro-max` (*Minimalism & Swiss Style* · *Glassmorphism* · *Dark Mode OLED* · *Sky Indigo Calm* · *Mobile UX & Safe Area*)

Gunakan dokumen ini sebagai *source of truth* tunggal untuk warna, tipografi, spacing, radius, blur, motion, aksesibilitas, dan komponen UI Sora OS.

---

## 1. Prinsip Desain Inti

1. **Clear & Functional First:** Estetika iOS-inspired namun orisinal — bersih, fokus pada ikon & konten, tanpa ornamen berlebihan atau aset milik Apple.
2. **Bounded Frosted Glass:** Kaca buram hanya dipakai di permukaan fokus (dock, search pill, header drawer, modal sheet), **bukan** per item list agar 60 fps terjaga di Helio G85.
3. **Theme Parity:** Light, Dark, dan OLED Pure Dark memakai semantic token yang sama — kontras teks normal wajib **≥ 4.5:1** di semua mode.
4. **Native Tactile Motion:** Animasi singkat, responsif, tanpa menggeser batas layout (*no layout shift*), serta otomatis disederhanakan saat *reduced motion* aktif.
5. **Accessible by Default:** Touch target ≥ `48dp × 48dp`, safe areas selalu dihormati, tidak ada fitur inti yang terkunci hanya di balik gesture tersembunyi.

---

## 2. Semantic Color Tokens

Mapping langsung ke `android/app/src/main/res/values/colors.xml` (Light) dan `values-night/colors.xml` (Dark).

| Token Resource Name | Dark (Sora Night — Default) | OLED Mode | Light (Sora Sky) | Penggunaan |
|---|---|---|---|---|
| `sora_primary` | `#6366F1` | `#818CF8` | `#0284C7` | Aksen aktif, indikator halaman, highlight search |
| `sora_on_primary` | `#FFFFFF` | `#0F172A` | `#FFFFFF` | Teks/ikon di atas warna primary |
| `sora_accent` | `#7C3AED` | `#A78BFA` | `#4338CA` | Edit mode badge, CTA settings |
| `sora_bg_surface` | `#0F172A` | `#000000` | `#F0F9FF` | Latar Settings, App Drawer fallback |
| `sora_bg_card` | `#192134` | `#121212` | `#FFFFFF` | Kartu settings, modal, widget picker |
| `sora_glass_dock` | `#850F172A` *(~52%)* | `#8C000000` *(~55%)* | `#9EFFFFFF` *(~62%)* | Permukaan bottom dock & search pill |
| `sora_glass_border` | `#29FFFFFF` *(~16%)* | `#24FFFFFF` *(~14%)* | `#1A0F172A` *(~10%)* | Garis hairline `1dp` di sekeliling glass |
| `sora_scrim_drawer` | `#B8020617` *(~72%)* | `#D9000000` *(~85%)* | `#D6F0F9FF` *(~84%)* | Backdrop overlay App Drawer & Search |
| `sora_divider` | `#1FFFFFFF` *(~12%)* | `#1FFFFFFF` *(~12%)* | `#1A0F172A` *(~10%)* | Separator list & pengaturan |
| `sora_text_primary` | `#F8FAFC` *(≥12:1)* | `#FFFFFF` *(21:1)* | `#0F172A` *(≥14:1)* | Jam, nama aplikasi, heading |
| `sora_text_secondary` | `#CBD5E1` *(≥7:1)* | `#A3A3A3` *(≥7:1)* | `#475569` *(≥6:1)* | Tanggal, sublabel, placeholder search |
| `sora_text_muted` | `#94A3B8` *(≥4.6:1)* | `#737373` *(4.5:1)* | `#64748B` *(≥4.6:1)* | Label tersier, section header |
| `sora_destructive` | `#EF4444` | `#F87171` | `#DC2626` | Uninstall, hapus widget, reset |
| `sora_on_destructive` | `#FFFFFF` | `#0F172A` | `#FFFFFF` | Teks/ikon aksi destruktif |

> **Wallpaper Readability Rule:** Di atas wallpaper kustom Home Screen, label aplikasi wajib diberi shadow halus terkalibrasi (mis. `shadowRadius=6f`, `shadowDy=1.5f`, warna `#99000000` pada teks putih) atau tint adaptif berdasarkan luminansi wallpaper agar kontras efektif tetap terjaga.

---

## 3. Blur & Fallback Strategy

| Android API / Kondisi | Strategi Rendering Glass |
|---|---|
| **API 31+ (Android 12/13, Realme C25s)** | `RenderEffect.createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)` **hanya** pada container dock, search pill, dan header drawer. Hindari blur real-time per cell `RecyclerView`. |
| **API 26–30 (Android 8–11)** | Fallback permukaan translucent (`sora_glass_dock` / `sora_scrim_drawer`) + hairline border `1dp` (`sora_glass_border`). |
| **Low-RAM / Battery Saver / Reduced Motion** | Nonaktifkan blur dinamis secara otomatis → gunakan surface solid/translucent ringan. |

Radius blur standar: `18dp` untuk scrim App Drawer, `14dp` untuk Dock & Search Pill.

---

## 4. Tipografi

- **Primary Font Family:** `Inter` (bundled static/variable subset TTF ringan di `res/font/`), fallback sistem Android `Roboto`.
- **Tabular Numerals:** Widget jam wajib menggunakan `fontFeatureSettings = "tnum"` agar angka tidak bergeser saat menit berubah.

| Token | Ukuran | Weight | Line Height | Tracking | Penggunaan |
|---|---|---|---|---|---|
| `sora_type_clock` | `56sp` | Light (300) | `62sp` | `-0.03em` | Jam utama Home Screen |
| `sora_type_date` | `14sp` | Medium (500) | `20sp` | `0.01em` | Tanggal & hari di bawah jam |
| `sora_type_headline` | `20sp` | SemiBold (600) | `26sp` | `-0.01em` | Header Drawer / Settings |
| `sora_type_body` | `15sp` | Regular (400) | `22sp` | `0em` | Deskripsi setting, empty state |
| `sora_type_label` | `12sp` | Medium (500) | `16sp` | `0.01em` | Label aplikasi grid & drawer |
| `sora_type_caption` | `11sp` | Regular (400) | `14sp` | `0.02em` | Badge, metadata, section header |

Mendukung *Dynamic Font Scaling* sistem: gunakan `sp` (bukan `dp`) untuk semua teks, batasi `maxLines = 1` + `ellipsize = END` untuk label grid ikon agar tidak merusak ritme baris.

---

## 5. Spacing, Grid & Radii (`4dp / 8dp` Rhythm)

| Kategori | Token | Nilai |
|---|---|---|
| Micro / Tight / Base | `space_1` / `space_2` / `space_3` | `4dp` / `8dp` / `12dp` |
| Standard / Section / Spacious | `space_4` / `space_6` / `space_8` | `16dp` / `24dp` / `32dp` |
| Horizontal Screen Gutter | `gutter_phone` / `gutter_tablet` | `16dp` / `32dp` |
| Home Grid Default | Columns × Rows | `4 × 5` (kustomisasi `3–6` × `4–7`) |
| Dock Default | Max Icons / Height / Bottom Margin | `4` (opsi `5`) / `76dp` / `12dp` di atas gesture inset |
| Icon Size Default | Home / Dock | `56dp` (rentang kustomisasi `44–68dp`) |
| Icon Mask Shape | Default / Alternatif | **Squircle** (`~24%` corner radius) / Circular (`50%`) |
| Corner Radius — Dock | `radius_dock` | `28dp` |
| Corner Radius — Card / Modal | `radius_card` | `20dp` |
| Corner Radius — Sheet (top) | `radius_sheet` | `28dp` |
| Corner Radius — Search Pill | `radius_pill` | `999dp` |
| Border Stroke | `glass_border_width` | `1dp` |
| Minimum Touch Target | `min_touch_target` | **`48dp × 48dp`** (jarak antar target ≥ `8dp`) |

---

## 6. Motion & Micro-Interaction Tokens

Seluruh animasi wajib mengecek `Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f` (mode *Remove animations*). Jika `0f`, render state akhir secara instan tanpa transisi dekoratif.

| Interaksi | Durasi | Interpolator | Catatan |
|---|---|---|---|
| Tap feedback (icon/dock) | `90ms` down / `140ms` up | `DecelerateInterpolator` | `scaleX/Y` ke `0.94f` + alpha `0.9f` (tanpa mengubah layout bounds) |
| App Drawer / Search Open | `220ms` | `PathInterpolator(0.2f, 0f, 0f, 1f)` | Translate Y + alpha fade terukur |
| App Drawer / Search Close | `160ms` | `AccelerateInterpolator(1.5f)` | Exit lebih cepat daripada enter |
| Page Snap (Home Screen) | `240ms` | Spring-like / `DecelerateInterpolator(1.8f)` | Mengikuti velocity fling |
| Edit Mode Enter | `180ms` | `OvershootInterpolator(1.1f)` | Scale subtle + tampil badge hapus/aksi |
| Continuous Loop | **Hindari** | — | Hanya untuk indikator loading aktif |

---

## 7. Ikonografi, Gesture & Checklist Pra-Rilis UI

- **Vector Only:** Gunakan Android Vector Drawable (`res/drawable/`) dengan stroke konsisten `2dp` rounded caps. **Dilarang memakai emoji** sebagai ikon navigasi, search, settings, atau tombol sistem.
- **No Gesture-Only Traps:** Sediakan *search pill* yang dapat ditekan atau indikator halaman yang dapat disentuh selain gesture swipe up/down.
- **System Navigation Safety:** Gunakan `WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()` dan jangan mengintersep area tepi kiri/kanan agar *Android 13 back gesture* tetap bekerja.
- **Empty & Error States:** Pencarian tanpa hasil menampilkan ikon vektor lembut + teks *"No apps match '<query>'"* + tombol `Clear search` (`≥ 48dp`).
- **Accessibility Checklist:**
  - [ ] Semua kontrol ikon punya `contentDescription` jelas.
  - [ ] Kontras teks normal ≥ `4.5:1` di Light, Dark, dan OLED mode.
  - [ ] Seluruh target sentuh ≥ `48dp × 48dp` dengan celah ≥ `8dp`.
  - [ ] Tidak ada konten tertutup notch/status bar/gesture bar.
  - [ ] Mode *Remove animations* diuji dan berfungsi bersih.
  - [ ] Font scaling sistem besar tidak menyebabkan overlap teks.
