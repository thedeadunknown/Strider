# Strider

A lightweight (~3.2 MB) Android WebView browser built with Kotlin, **KernelSU Miuix**, and **Kyant0 `AndroidLiquidGlass`**.

## Features

- **Liquid glass UI** — Floating bottom navigation pill and address bar with vibrancy, Gaussian blur, lens refraction, specular highlights, chromatic aberration on drag, and haptic feedback.
- **Full theme customization** — `Follow system` / `Light` / `Dark`, Material You / Monet dynamic color with key color presets, blur intensity slider (`2–20 dp`), liquid glass toggle, top/bottom address bar placement, and auto-hide on scroll.
- **Multi-tab browsing** — Persistent in-memory WebView tabs, visual tab switcher, and Private/Incognito tabs.
- **Built-in ad & tracker blocker** — Domain/subdomain filtering via `shouldInterceptRequest`, per-site shield toggle, and custom blocked domain rules.
- **Start page & Library** — Shield status hero card, quick search, customizable speed-dial shortcuts (long-press to remove), filterable bookmarks, and browsing history.
- **Power-user tools** — Userscripts & custom CSS injection (per-host or global `*`), Desktop mode & custom User-Agent presets, Force dark web CSS, Find in page, JavaScript/image/cookie/DNT/popup toggles, Downloads (`DownloadManager`), file uploads, fullscreen HTML5 video, and SSL warning confirmation.
- **Backup & Restore** — Export and import settings, bookmarks, shortcuts, and scripts as JSON via Android's Storage Access Framework.

## Requirements

- Android 10+ (`minSdk 29`), `targetSdk 36`, `compileSdk 37.2`
- JDK 17+ (local builds also work on JDK 25)
- Android System WebView

## Building

### Locally

```bash
./gradlew :app:assembleRelease
```

The shrunk release APK is output to `app/build/outputs/apk/release/app-release.apk`.

To sign local release builds with your own keystore, set:

```text
KEYSTORE_PATH
KEYSTORE_PASSWORD
KEY_ALIAS
KEY_PASSWORD
```

### GitHub Actions

Every push to `main` (or manual dispatch) runs [`.github/workflows/build.yml`](.github/workflows/build.yml), reports the APK size in the job summary, and uploads `Strider-release-apk` under **Actions → Artifacts**. Pushing a `v*` tag also attaches `Strider-release.apk` to a GitHub Release.

Configure these repository secrets for signed release builds:

| Secret | Description |
|---|---|
| `KEYSTORE_BASE64` | Base64-encoded `.jks` / `.p12` release keystore |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Signing key alias |
| `KEY_PASSWORD` | Signing key password |

Without those secrets, the workflow automatically falls back to debug signing.

## Credits

- Theme and liquid glass design adapted from [`thedeadunknown/TrueColorOS`](https://github.com/thedeadunknown/TrueColorOS)
- UI kit: [`Miuix`](https://github.com/compose-miuix-ui/miuix) (`0.9.4`)
- Liquid glass effects: [`AndroidLiquidGlass`](https://github.com/Kyant0/AndroidLiquidGlass) (`backdrop:2.0.2`, `shapes:1.2.1`)
