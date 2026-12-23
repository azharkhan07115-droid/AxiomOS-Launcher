# AxiomOS Launcher v2.0

An original, daily-driver **iOS 27 LiquidGlass-inspired Home Launcher** built for **Android 12–17 (API 31–37)** using **Kotlin + Jetpack Compose + GPU AGSL Shaders + a memory-safe native Rust Core** (zero C++).

## What's New in v2.0 (Real Daily-Driver + 4 GB RAM Overhaul)

- **Real Paginated Home Screen (`HorizontalPager`)**
  - **Today View (Page 0):** Weather, live RAM/Battery/Storage health card, real Android **`AppWidgetHost`** widgets, and `+ Add Android Widget`.
  - **Main Home (Page 1):** Live ticking clock (`ACTION_TIME_TICK`), weather, compact media capsule, dismissible one-tap **Set AxiomOS as Default Home** banner, and customizable `4×2` / `5×2` app grid.
  - **All Installed Apps (Pages 2..N):** Full `4×5` / `5×5` pages showing **every** installed app (zero 20-app cap), auto-synced via `ACTION_PACKAGE_ADDED`/`REMOVED`/`CHANGED`.
  - **App Library (Last Page):** Native scrollable categorized library with search shortcut — zero gesture fighting.
- **Persistent Folders, Move/Reorder & Editable Dock**
  - Long-press any app to **Move Left/Right**, **Move to Next/Prev Page**, **Pin to Dock / Move to Home**, **Create Folder**, **Add to Folder**, **Hide**, **App Info**, or **Uninstall**.
  - Expanded frosted glass Folder modal with inline title editing, remove-from-folder, and **Ungroup**.
- **One-Tap Default Home Launcher Setup**
  - Uses Android's official **`RoleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)`** dialog (with `ACTION_HOME_SETTINGS` fallback) via banner on Home and inside Settings.
- **Zero Fake Status Bar**
  - Uses Android's real transparent status bar by default (optional custom status bar toggle inside Settings → Liquid Glass).
- **4 GB RAM Performance Pipeline (14.6× Smaller APK: 4.5 MB!)**
  - **Auto Lite-Glass mode** detected when `totalMem <= 4.5 GiB` or `ActivityManager.isLowRamDevice` (user-overridable anytime).
  - **22 KB crisp static WebP anime twilight wallpaper** by default (`720×1560`), with an optional compact **882 KB animated GIF mode** that pauses automatically on `ON_PAUSE`/`ON_STOP`.
  - **Pre-blurred 1/8-res backdrop crossfade** (`~90×195` px computed once on `Dispatchers.IO`) — **zero per-frame full-screen `RenderEffect` blur pass**.
  - Zero per-tile `Modifier.shadow`, single clean glass border, byte-capped 7 MB icon `LruCache`, and paused idle `SiriOrb27`/wave animations.
  - **4.5 MB R8-shrunk, resource-shrunk, sideloadable Release APK** (down from 66 MB debug APK).
- **Full iOS 27 *Device* Settings Hub (`SettingsScreen.kt`)**
  - Live search filtering, Wi-Fi, Bluetooth, Mobile Network, Hotspot, Notifications, Sounds & Haptics, Focus/DND, About This Device (live RAM/storage/API/Hz/battery temp), Display & Wallpaper, Battery, Storage, Accessibility, Privacy, Default Home, Grid Columns (`4`/`5`), Restore Hidden Apps, Reset Home Layout, and Rust CRC32 preset backup copy.

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| UI & Navigation | Kotlin 2.2.21, Jetpack Compose BOM `2025.12.01`, `HorizontalPager`, Material 3 |
| Glass Engine | AGSL `RuntimeShader` (API 33–37) + Pre-blurred 1/8-res backdrop crossfade |
| Native Core | Rust (`rust/axiom_core`) via JNI (`jni 0.21`), **16 KB aligned**, 0 C++ |
| Wallpaper | 22 KB Static WebP default + optional 882 KB looping GIF + gyro parallax |
| Persistence & Widgets | DataStore (`AxiomPreferences`, `AxiomLayoutStore`), `AppWidgetHost` |
| Weather & Alerts | Free Open-Meteo HTTPS API + `NotificationListenerService` + `MediaSessionManager` |
| CI/CD | GitHub Actions (`.github/workflows/android-ci.yml`) |

## Build Locally

```bash
# 1. Test & cross-compile Rust core (requires Android NDK 28.2+ & Android Rust targets)
cargo test --manifest-path rust/axiom_core/Cargo.toml
bash tools/build_rust.sh

# 2. Run unit tests, Android Lint & build R8-shrunk Release APK (~4.5 MB)
./gradlew testDebugUnitTest lintDebug assembleRelease
```

## Download APK from GitHub Actions

Open the **Actions** tab → select the latest **AxiomOS Launcher CI** run → download **`AxiomOS-Launcher-v2-release-apk`** (~4.5 MB, directly installable on Android 12–17).

## Verification Notes

- Verified locally & in CI: Rust unit tests (`cargo test`), JVM unit tests (`AxiomCoreTest`, `AxiomLayoutTest`), Android Lint (`lintDebug`), 16 KB ELF page-size alignment check (`0x4000`), and R8 Release APK build (`4.5 MB`).
- Hardware note: no Android emulator / KVM is available in the cloud build VM, so real-device touch/FPS testing should be confirmed on your Android phone (especially 4 GB RAM devices).
