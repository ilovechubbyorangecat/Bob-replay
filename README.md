# Bob Replay

Replay/macro tool for **Geometry Dash 2.2091 on Android**, built without
depending on Geode (Geode does not exist on Android).

Bob Replay records player inputs, saves/loads replays, and plays them back
through a floating overlay that sits on top of vanilla Geometry Dash — no root,
no Geode, no modified game required for the basic flow.

## What's in this repo

```
app/                          Android app (Gradle, Java 1.7, minSdk 21 / targetSdk 34)
  src/main/...                Overlay UI, accessibility record/play, replay store
  src/test/...                JVM unit tests for replay store + playback timing
tools/
  inject_gd.py                Repackages vanilla GD 2.2091 APK with a smali bridge
  smali_patches/              Smali injected into GD's main activity (no Geode)
docs/GD_22091_COMPAT.md       Compatibility notes & hook points for GD 2.2091
.github/workflows/build-apk.yml  CI: tests + debug APK assembly, artifact upload
```

## Features

- **Record** taps while Geometry Dash is in the foreground (accessibility
  service, no root).
- **Save** replays to the app's files directory; **load** from the replay list.
- **Play** replays back as synthetic gestures with the original timing
  (`AccessibilityService.dispatchGesture`, API 24+).
- **Floating overlay** UI (Record / Stop / Load / Play) drawn on top of GD via
  `SYSTEM_ALERT_WINDOW`.
- **APK injection path**: `tools/inject_gd.py` takes a vanilla GD 2.2091 APK,
  injects a smali bridge into GD's main activity, rebuilds and signs it — no
  Geode involved (see docs/GD_22091_COMPAT.md).
- **CI**: every push runs JUnit unit tests and assembles a clean debug APK via
  GitHub Actions; the APK is published as a workflow artifact.

## Build

This project uses Gradle (AGP 8.2.0, compileSdk 34). CI builds it with
`gradle test assembleDebug` (JDK 17, Android SDK API 34 / build-tools 34.0.0).

Locally:

```bash
gradle test assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

The GitHub Actions workflow at `.github/workflows/build-apk.yml` performs the
same build on every push and uploads the APK as an artifact.

## First-run setup (on the device)

1. Install `app-debug.apk`.
2. Open Bob Replay → **Grant overlay permission** → allow "Display over other
   apps".
3. **Open accessibility settings** → enable "Bob Replay" (the service is named
   `MacroService`).
4. **Start floating overlay** — the panel appears; drag it out of the way.
5. Open Geometry Dash, tap **Record** on the overlay, play a level, tap **Stop**,
   then **Save**.
6. Pick a replay from the list (or in MainActivity) and tap **Play** — the taps
   are replayed into GD.

## GD 2.2091 compatibility

See `docs/GD_22091_COMPAT.md` for package/activity names to verify, the native
hook points (`PlayLayer::update`, touch dispatch, `GameManager`), and the
offset verification workflow using apktool + Il2CppDumper.

## Injecting into vanilla GD (no Geode)

```bash
python3 tools/inject_gd.py \
    --apk GeometryDash_2.2091.apk \
    --out GeometryDash_2.2091_bobreplay.apk \
    --keystore my.keystore --keyalias myalias
```

Requires `apktool`, `apksigner`, `keytool`. The repackaged APK launches Bob
Replay's overlay when GD resumes. Bob Replay must be installed on the device
with overlay + accessibility permissions granted.

## Disclaimer

This is an educational/replay tool. Automating input in an online game may
violate its Terms of Service and can lead to account bans. Use offline, on a
secondary account, and only with replays you recorded yourself. The authors are
not affiliated with RobTop Games.
