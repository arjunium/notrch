<p align="center">
  <img src="docs/notrch.png" width="88" alt="notrch icon">
</p>

<h1 align="center">notrch</h1>

<p align="center">
  A clean, card-based notes app for Android with its own identity.<br>
  Notes, checklists, labels, photos, and hand-drawn sketches — completely offline.
</p>

<p align="center">
  <a href="https://github.com/arjunium/notrch/releases/latest/download/notrch-0.1.0.apk"><strong>Download APK</strong></a>
  · <a href="https://github.com/arjunium/notrch/releases">Release notes and checksums</a>
</p>

## Install

Download and install `notrch-0.1.0.apk` on **Android 8.0 (API 26) or later**, then open **notrch** from your launcher. On Android 12 and newer the interface adapts to Material You dynamic color; older versions use notrch's teal accent in light and dark themes.

You can compare the output of the following PowerShell command with the SHA-256 checksum published on the release page (also attached as `notrch-0.1.0.apk.sha256`):

```powershell
Get-FileHash .\notrch-0.1.0.apk -Algorithm SHA256
```

> **Already running a locally built debug version?** Release APKs are signed with notrch's release key, while `./gradlew assembleDebug` signs with your machine's Android debug key. Android will refuse to update a debug install with a differently signed APK (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`), and uninstalling the debug app permanently deletes its on-device notes. Copy anything you want to keep out of a debug build before switching to the release build.

## Features

- **Notes and checklists**: full-screen editor in the note's color with borderless title and body, autosave on exit, and automatic discard of empty notes. Switch between plain text and checklists without losing item text or order; check items off, reorder items, or convert back to text.
- **Grid and list home screen**: 2-column staggered grid with 8dp gaps, 12dp rounded cards, label chips, checklist previews, and a grid/list toggle inside the floating pill search bar (which also holds the menu button).
- **Drag to reorder**: press and drag a card to move it within its Pinned or Others group. The background blurs while you hold a card, and your chosen order is saved in Room alongside edit timestamps.
- **Pinned and Others sections**: headings appear only when at least one note is pinned. Pin or unpin from the editor, the card context actions, or multi-select.
- **Multi-select and organization**: long-press a card to select several notes and use the contextual top bar to pin, apply one of seven note colors (Default, Rose, Peach, Honey, Mint, Sky, Lilac), assign labels, archive, or move to Trash.
- **Labels and search**: create, rename, and delete labels (deleting a label leaves the notes intact), filter notes by label from the navigation drawer, and search titles and bodies from the pill search bar.
- **Archive and Trash with undo**: archive notes out of the main list, move notes to Trash with an undo snackbar, restore them later, or confirm permanent deletion. Trash never empties on a timer — notes stay until you restore or delete them forever.
- **Photos and attachments**: attach multiple images per note from the Android Photo Picker or the camera. Files are copied into app-private storage (original bytes and EXIF rotation preserved) with only paths stored in Room. Cards show photos on top, and the editor's full-screen pager supports swiping, pinch-to-zoom (up to 5×), pan, double-tap zoom, remove with undo, and drawing. Removed image files are deleted from disk only when the note itself is permanently deleted.
- **Whiteboard**: **New drawing** opens an expanded Compose Canvas whiteboard with pen, marker, highlighter, and whole-stroke eraser, 8 ink colors, 4 stroke widths, undo/redo, clear with confirmation, and zoom with reset. Strokes are saved as editable vector data (tool, color, width, normalized points that stay aligned on rotation and zoom) plus a rendered PNG for card previews, autosaved on leaving the screen.
- **Draw on images**: use the same drawing tools over any attached photo. Strokes are stored as editable layers so you can reopen and redraw them, and the original photo file is never modified.
- **Keep-style, not a copy**: floating pill search bar, navigation drawer (Notes, Archive, Trash, label management, and labels), rounded glass surfaces, press-bounce micro-interactions, dynamic color on Android 12+, and a custom teal-to-deep-teal launcher icon and wordmark. UI text lives in `strings.xml`.

## Privacy and offline design

- **Offline and permission-free**: `AndroidManifest.xml` declares no `<uses-permission>` entries — not even `INTERNET`. The merged APK manifest contains only AndroidX's self-declared internal signature permission (`com.notrch.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`) to secure local broadcasts. No permissions are requested at install or runtime, and notrch cannot open a network socket.
- **No cloud or telemetry**: no accounts, analytics, ads, or sync. Everything is stored locally in a Room SQLite database and app-private files.
- **No backup leakage**: `allowBackup="false"`, `fullBackupContent="false"`, and data-extraction rules exclude the database and image files from cloud backup and device transfer.
- **Safe upgrades**: Room schema changes use migrations (currently schema version 8, with schema JSON exported to `schemas/`), never destructive fallback that wipes notes.

## Build from source

Requirements:

- JDK 17 or newer on `PATH` (built and tested with JDK 27)
- Android SDK with platform 37 (minor API level 2) and Build Tools 37.0.0
- `local.properties` with `sdk.dir=...` (or `ANDROID_HOME` set)

From the repository root:

```powershell
# Windows
.\gradlew.bat assembleDebug

# macOS / Linux
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk` (package `com.notrch.app`, `minSdk 26`, `targetSdk 37`).

| Directory / file | Contents |
| --- | --- |
| `app/src/main/java/com/notrch/app/data/` | Room database (v8) and DAO, note/label/checklist/image models, non-destructive migrations, private image storage, stroke file persistence |
| `app/src/main/java/com/notrch/app/ui/home/` | Staggered grid and list, floating search bar, drawer, drag-to-reorder with blur, multi-select actions |
| `app/src/main/java/com/notrch/app/ui/editor/` | Full-screen note editor and checklist editor |
| `app/src/main/java/com/notrch/app/ui/images/` | Photo Picker / camera import, card and editor galleries, full-screen zoom pager |
| `app/src/main/java/com/notrch/app/ui/drawing/` | Whiteboard and draw-on-photo Canvas surface, toolbox pill, vector stroke model and PNG rendering |
| `app/src/main/java/com/notrch/app/ui/theme/` | Material 3 color schemes, dynamic color, glass modifiers, motion |
| `schemas/` | Exported Room schema JSON files for each database version |
| `release.ps1`, `RELEASE.md` | Signed release build script, verification, and signing-key backup instructions |

## Release signing

Signed release APKs are produced on Windows with `release.ps1`, which reads signing credentials from environment variables (supported by `signingConfigs.release` in `app/build.gradle.kts`) rather than storing them in the repository:

```powershell
.\release.ps1
```

It runs `assembleRelease` and `lintRelease`, verifies the APK signature and expected release certificate with `apksigner`, and writes `artifacts\notrch-<version>.apk` plus `artifacts\notrch-<version>.apk.sha256`. Keystore location, DPAPI password storage, portable backups, and release publishing steps are documented in [RELEASE.md](RELEASE.md).
