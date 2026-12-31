# Webee

A fast, lightweight Android browser (`com.webee.browser`) with a clean glass UI, Brave's ad-blocking engine, and a built-in downloader.

## Features

- **Modern UI** — Clean, customizable interface with Light/Dark/System themes, Material You dynamic colors, OLED pure black mode, blur controls, and Liquid Glass bottom navigation.
- **Powerful Ad Blocker** — Built on Brave's open-source `adblock-rust` engine with 11 updatable filter lists (Brave, AdGuard, EasyList, uBlock), cosmetic filtering, scriptlets, per-site toggles, and custom blocked domains.
- **Built-in Downloader** — Pause/resume downloads, choose a custom save folder (defaults to `Downloads`), accurate filenames & extensions, live progress notifications, and searchable download history.
- **Tabs & Private Browsing** — Smooth tab switcher with live previews, searchable open tabs, Incognito tabs, undo closed tab, and optional tab restore on restart.
- **Start Page & Library** — Quick access to Bookmarks, History, customizable shortcuts, and inline search engine switching.
- **Gestures & Reading Controls** — Predictive back gestures (with toggle), Tiny search bar or auto-hide bars on scroll, optional status bar blur, and Find in page.
- **Power-user Tools** — Custom JavaScript & CSS injection (per-site or global), Desktop site mode, custom User-Agent presets, Force dark mode for websites, and cookie/JS/image/DNT/popup controls.
- **Backup & Restore** — Export and import settings, bookmarks, shortcuts, and scripts as JSON.

## Requirements

- Android 10+ (`minSdk 29`), `targetSdk 35`
- JDK 17+ (to build from source)
- Android System WebView

## Building

```bash
./gradlew :app:assembleRelease
```

The release APK is generated at `app/build/outputs/apk/release/app-release.apk`.

To sign local release builds, set:

```text
KEYSTORE_PATH
KEYSTORE_PASSWORD
KEY_ALIAS
KEY_PASSWORD
```

### GitHub Actions

Pushes to `main` run [`.github/workflows/build.yml`](.github/workflows/build.yml) and upload `Webee-release-apk` under **Actions → Artifacts**. Tagging `v*` attaches `Webee-release.apk` to a GitHub Release.

| Secret | Description |
|---|---|
| `KEYSTORE_BASE64` | Base64-encoded release keystore |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Signing key alias |
| `KEY_PASSWORD` | Signing key password |

## Credits

- [`Miuix`](https://github.com/compose-miuix-ui/miuix) — UI components, glass top bars, preferences, blur effects, and popups
- [`AndroidLiquidGlass`](https://github.com/Kyant0/AndroidLiquidGlass) — Liquid Glass refraction, backdrop blur, and capsule/pill shapes for the floating navigation and address bars
- [`adblock-rust`](https://github.com/brave/adblock-rust) — Brave's ad & tracker blocking engine (network filtering, cosmetic rules, and scriptlets)
- [`TrueColorOS`](https://github.com/thedeadunknown/TrueColorOS) — Theme palette, hero card layout, and visual styling reference
