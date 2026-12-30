# Webee

A lightweight (~8.3 MB R8-shrunk) Android `WebView` browser (`com.webee.browser`) built with Kotlin, **KernelSU v3.3.2 Miuix (`0.9.5-rc06`)**, **Kyant0 `AndroidLiquidGlass`**, and **Brave's open-source `adblock-rust` engine**.

## Features

### Interface & Liquid Glass UI
- **Floating 3-piece navigation bar** — Morphing left button (**Search** on Start Page, **Back** chevron on websites, **`+` / Delete** pill on Tabs), center **`Home | Tabs`** pill with split-tint lens refraction, and **Menu** circle anchored above the gesture pill.
- **3-stage scroll collapse** (default) — Scrolling down smoothly collapses **Back → Home | Tabs → Menu** (`64 dp → 48 dp`) while gliding the address pill beside it.
- **Optional Tiny search bar** — Toggle under **Customization → Navigation** for a Safari-style compact centered domain pill on scroll while fading Menu away.
- **Optional Auto-hide bars** — Hide floating bars completely while reading long pages.
- **iOS Safari-style progressive status bar blur** — Fixed `4 dp` live Miuix `progressiveTextureBlur` over scrolling content with a solid black bar at the top of pages, automatic CSS/fixed-header top offset (e.g., YouTube's mobile header), and a **Status bar blur** toggle under **Customization → Interface** to fall back to a solid bar.
- **Frosted glass dialogs & popups** — Slide-up/slide-down `StriderGlassDialog` with live Miuix `textureBlur`, minimal KernelSU 3.3.2-style top-lit `0.75 dp` hairline border, and reliable back-gesture dismissal. Categorized overflow menu with dividers and inset rounded pill row highlights.
- **Theme customization** — `Follow system` / `Light` / `Dark`, Material You / Monet dynamic color with key color presets, Pure Black OLED mode, default `7 dp` blur intensity slider (`2–20 dp`), Liquid Glass toggle, top/bottom address bar placement, and Homepage search bar toggle.

### Navigation, Gestures & Tabs
- **Predictive back gestures** — Interactive card-swipe back transition with `LastWave-Native` easing, parallax previous-page snapshots (index-keyed to prevent stale/blank frames), and a toggle to switch between predictive drag and classic slide animation.
- **Safari-style tab switcher** — Pure-GPU flying thumbnail zoom animation (`480 ms` minimize / `300 ms` maximize) with warm underlying WebView, compact always-centered `Tabs (N)` header, animated selection ring, **New tab** / **Private tab** buttons, **Close all tabs?** confirmation dialog, and a 4-second **Closed tab · Undo** pill.
- **Search in Tabs** — Top-right Search icon opens an auto-focused filter bar with keyboard for searching open tabs by title, URL, or host.

### Start Page & Library
- **Shields hero card** — Displays live blocked count, toggles Shields on/off, and includes an inline **Search engine** dropdown (`GlassDropdownPopup`) directly inside the card.
- **Quick-access cards** — Optional search bar trigger, side-by-side **Bookmarks** and **History** cards with counts, and customizable speed-dial shortcuts (long-press to remove, lifted dialogs above the nav bar).
- **Library** — Filterable bookmarks and browsing history.

### Ad & Tracker Blocking
- **Brave `adblock-rust` (`0.1.3`)** — 11 bundled/updatable Brave, AdGuard, EasyList, and uBlock filter lists with network request blocking, cosmetic CSS hiding, scriptlet injection, and document-start JS shields (`fetch`/`XHR`/`beacon`).
- **Per-site controls** — One-tap Shields allowlist toggle, live blocked badge count, and custom blocked domain rules.

### Built-in Downloader
- **Scoped Storage & SAF** — Saves to the system **`Downloads`** folder by default (`MediaStore.Downloads`, zero storage permissions), with a **Download location** card in the Downloads tab to pick any custom folder (and reset to Downloads) via Android's Storage Access Framework.
- **Accurate filenames** — RFC 6266 `filename*=UTF-8''...` and full URL path parser so dotted release archives (e.g. `.zip`) keep their true extensions instead of becoming `.bin`.
- **Rich progress & notifications** — Pre-download confirmation dialog, bottom morphing progress popup collapsing into a circular progress ring on the address bar Download icon, completion popup with green tick, pause/resume (`HTTP Range`), retry, share, open, delete, **auto-focus Search** icon in the top bar, and Android system notifications (silent live progress + tap-to-open completion + failure).

### Power-user Tools
- **Scripts & CSS** — Per-host or global (`*`) custom JavaScript and CSS injection.
- **Site controls** — Desktop site toggle, custom User-Agent presets, Force dark web CSS, Find in page, JavaScript/image/cookie/DNT/popup toggles, file uploads, fullscreen HTML5 video, and SSL certificate warnings.
- **Backup & Restore** — Export and import settings, bookmarks, shortcuts, and scripts as JSON (`webee-backup.json`) via Storage Access Framework.

## Requirements

- Android 10+ (`minSdk 29`), `targetSdk 35`, `compileSdk 37.2`
- JDK 17+ (local builds also work on JDK 25)
- Android System WebView

## Building

### Locally

```bash
./gradlew :app:assembleRelease
```

The R8-minified, resource-shrunk release APK (`arm64-v8a` + `armeabi-v7a`) is output to `app/build/outputs/apk/release/app-release.apk`.

To sign local release builds with your own keystore, set:

```text
KEYSTORE_PATH
KEYSTORE_PASSWORD
KEY_ALIAS
KEY_PASSWORD
```

### GitHub Actions

Every push to `main` (or manual dispatch) runs [`.github/workflows/build.yml`](.github/workflows/build.yml), reports the APK size in the job summary, and uploads `Webee-release-apk` under **Actions → Artifacts**. Pushing a `v*` tag also attaches `Webee-release.apk` to a GitHub Release.

Configure these repository secrets for signed release builds:

| Secret | Description |
|---|---|
| `KEYSTORE_BASE64` | Base64-encoded `.jks` / `.p12` release keystore |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Signing key alias |
| `KEY_PASSWORD` | Signing key password |

Without those secrets, the workflow automatically falls back to debug signing.

## Credits

- Theme and glass design adapted from [`thedeadunknown/TrueColorOS`](https://github.com/thedeadunknown/TrueColorOS)
- UI kit: [`Miuix`](https://github.com/compose-miuix-ui/miuix) (`0.9.5-rc06`)
- Liquid glass effects: [`AndroidLiquidGlass`](https://github.com/Kyant0/AndroidLiquidGlass) (`backdrop:2.0.2`, `shapes:1.2.1`)
- Ad blocker engine: [`adblock-rust`](https://github.com/brave/adblock-rust) (`io.github.mlm-games:adblock:0.1.3`)
- Predictive back transition reference: [`LastWave-Native`](https://github.com/Clash-Projects/LastWave-Native/commit/9f7a493ad1c2fd7448aa3f8031aee686488fee1f)
