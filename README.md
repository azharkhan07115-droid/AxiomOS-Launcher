# AxiomOS Launcher

An original, ultra-clean **iOS 27 LiquidGlass-inspired Home Launcher** built for **Android 12–17 (API 31–37)** using **Kotlin + Jetpack Compose + GPU AGSL Shaders + a memory-safe native Rust Core** (zero C++).

## Highlights

- **iOS 27 LiquidGlass Optical Engine (`LiquidGlass27.kt`)**
  - Tuned to modern Liquid Glass defaults (`frost = 6`, `refraction = 0.7`, `depth = 30`), with a crisp **darkened inner/outer perimeter edge** and **vertical top-down specular highlight**.
  - Single-pass **AGSL `RuntimeShader`** on Android 13–17 (API 33–37) executing directly on the GPU via Skia/Vulkan with zero JNI overhead.
  - Automatic **`RenderEffect.createBlurEffect()`** fallback on Android 12/12L (API 31–32).
  - System-wide continuous **Intensity slider** (`Clear` → `Default` → `Tinted`), independent **Reduce Transparency**, **Increase Contrast**, **Battery Auto-Frost**, and **iOS 26 Gloss Compare** toggle.
- **Full iOS 27 *Device* Settings Hub (`SettingsScreen.kt`)**
  - Tapping **Settings** opens a real **Device Settings** interface—not just launcher tweaks—covering **Wi-Fi, Bluetooth, Mobile Network, Hotspot, Notifications, Sounds & Haptics, Focus/DND, About This Device (real RAM/storage/Android version/API/security patch/display Hz/battery temp), Display & Brightness, Battery, Storage, Accessibility, Privacy & Security, Apps & Default Home**, plus the **AxiomOS Liquid Glass** customizer.
- **Default 3D Animated Anime Twilight Wallpaper (`res/raw/axiom_anime_3d.gif`)**
  - Original looping anime twilight shrine & alpine lake GIF with shooting star comet, drifting cherry blossom petals, golden firefly motes, shimmering water reflections, and live throttled **`Sensor.TYPE_ROTATION_VECTOR` 3D depth parallax**.
  - Switch anytime to a **custom GIF/WebP/Photo** or your **Android System Wallpaper**.
- **Symmetrical 4-Column Control Center & Live Notification Center**
  - Zero orphan tiles: `2×2` Connectivity pod, `2×2` Now Playing card (`MediaSessionManager`), Orientation/Cast, Focus pill, vertical draggable **Brightness** & **Volume** sliders, and **4×2 = 8** symmetrical toggles (real torch via `CameraManager`, timer, calculator, camera, dark mode, battery saver, cast, hotspot).
  - Live grouped notifications via `NotificationListenerService`, compact **Dynamic Island** with swirling **Siri AI-style Orb**, and bottom **Live Activity** media capsule.
- **Spotlight Search & Auto-Categorized App Library**
  - Native **Rust core (`rust/axiom_core`)** delivers instant fuzzy app ranking, safe offline math evaluation (`24 * 16 = 384`), WCAG relative luminance/tint math, Android 17 `6 * W * H` widget memory budget sizing, and CRC32-integrity-checked preset backup compression.
  - All native `.so` libraries (`arm64-v8a`, `armeabi-v7a`, `x86_64`) are verified **16 KB ELF page-aligned (`0x4000`)**.
- **Top-Edge Gesture Layout**
  - Default **iOS 27** (`Top-Left`: Notification Center, `Top-Center`: Search & AI, `Top-Right`: Control Center) with a **Classic** toggle inside Settings.

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| UI & OS Integration | Kotlin 2.2.21, Jetpack Compose BOM `2025.12.01`, Material 3 |
| Glass Shaders | AGSL `RuntimeShader` (API 33–37), `RenderEffect` (API 31–32) |
| Native Core | Rust (`rust/axiom_core`) via JNI (`jni 0.21`), **16 KB aligned**, 0 C++ |
| Wallpaper | `ImageDecoder` + `AnimatedImageDrawable` + Gyro 3D parallax |
| Persistence & Weather | DataStore Preferences + free Open-Meteo HTTPS API |
| CI/CD | GitHub Actions (`.github/workflows/android-ci.yml`) |

## Build Locally

```bash
# 1. Test & cross-compile Rust core (requires Android NDK 28.2+ & Android Rust targets)
cargo test --manifest-path rust/axiom_core/Cargo.toml
bash tools/build_rust.sh

# 2. Run unit tests & build Debug APK
./gradlew testDebugUnitTest assembleDebug
```

## Download APK from GitHub Actions

Open the **Actions** tab → select the latest **AxiomOS Launcher CI** run → download **`AxiomOS-Launcher-debug-apk`**.
