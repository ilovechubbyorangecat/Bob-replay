# Geometry Dash 2.2091 (Android) compatibility notes

This file documents how Bob Replay targets **vanilla Geometry Dash 2.2091 on
Android without depending on Geode** (Geode does not exist on Android).

## Two integration paths

Bob Replay ships two independent ways to drive vanilla GD:

| Path | What it does | Root needed | Geode needed |
|------|--------------|-------------|--------------|
| Accessibility replay (`app/.../accessibility/MacroService`) | Records `TYPE_VIEW_CLICKED` events while GD is in the foreground, plays them back as synthetic gestures via `AccessibilityService.dispatchGesture` | No | No |
| APK injection (`tools/inject_gd.py`) | Repackages a vanilla GD 2.2091 APK with a smali bridge (`tools/smali_patches/com/bobreplay/GdBridge.smali`) that launches Bob Replay's overlay from inside GD's process | No | No |

Use the accessibility path for quick testing on an unmodified game; use the
injection path when you want tighter integration (e.g. launching the overlay
automatically when GD resumes).

## Package / class names (verify for your build)

- GD package (Play Store): `com.robtopx.geometryjump`
  - Some builds use `com.robtopx.geometryjump.full`. Check with:
    `pm list packages | grep -i geometry`
- GD main Unity activity: `com.robtopx.geometryjump.GeometryJump`
  - Confirm the real class name after `apktool d` of your 2.2091 APK:
    `grep -r "GeometryJump" decoded/smali/`
- Native library: `libil2cpp.so` (Unity/IL2CPP)

Verify all of the above before injecting; offsets/class names change between
2.2 builds.

## Hook points for frame-exact integration (offsets TBD)

The accessibility path records high-level click events, which is enough for
GD's tap-based gameplay but not frame-exact. For native-level capture, hook
inside `libil2cpp.so`:

| Target | Purpose |
|--------|---------|
| `PlayLayer::update` | Per-frame hook; capture frame/state |
| `GameLayer` / touch dispatch (`ccTouchesBegan` … `onTouchEvent`) | Capture raw gameplay touches with screen coordinates |
| `GameManager::sharedState()` | Read shared game state (practice mode, progress, etc.) |

### How to verify offsets for your 2.2091 build

1. `apktool d GeometryDash_2.2.091.apk -o gd_decoded`
2. `Il2CppDumper` on `gd_decoded/lib/arm64-v8a/libil2cpp.so` + `lib/arm64-v8a/libil2cpp.so` + `assets/bin/Data/Managed/GlobalMetadata.dat` → gives method offsets.
3. Virtual address = `il2cpp_base + method_offset`; file offset = `vaddr - vaddr_base_of_segment + file_offset_of_segment` (read the ELF program headers).
4. Patch bytes at the file offset (e.g. branch/nop or a trampoline), or insert smali calls at the Java↔native boundary.
5. Repack and sign: see `tools/inject_gd.py`.

Recorded offsets belong in this document (keep a small table: method → offset →
verified-on-build). Do not guess offsets: a wrong patch crashes GD on launch.

## APK injection (`tools/inject_gd.py`)

Usage:

```
python3 tools/inject_gd.py \
    --apk GeometryDash_2.2091.apk \
    --out GeometryDash_2.2091_bobreplay.apk \
    --keystore my.keystore --keyalias myalias
```

What it does:

1. Decodes the vanilla APK with `apktool`.
2. Copies `tools/smali_patches/com/bobreplay/GdBridge.smali` into the decoded smali tree.
3. Patches GD's main activity `onResume` so it starts Bob Replay's overlay
   service (`com.bobreplay.OverlayService`, exported in Bob Replay's manifest)
   when GD resumes.
4. Rebuilds with `apktool b` and signs with `apksigner`.

Requirements on your workstation: `apktool`, `apksigner` (Android SDK
build-tools), Python 3. The Bob Replay app itself must be installed on the
device because the injected code starts `com.bobreplay.OverlayService`
explicitly.

## Permissions Bob Replay needs

- `SYSTEM_ALERT_WINDOW` — draw the floating panel on top of GD. Granted by the
  user in Settings → Special app access → Display over other apps
  (`Settings.ACTION_MANAGE_OVERLAY_PERMISSION`).
- `android.permission.BIND_ACCESSIBILITY_SERVICE` — declared on `MacroService`;
  bound by the system after the user enables "Bob Replay" in Settings →
  Accessibility. No runtime dangerous permissions are required; replays are
  stored in the app's external files directory (no storage permission).

## Known limitations

- Accessibility click events are the input granularity available without
  modifying GD. Custom-drawn gameplay objects may not emit accessibility click
  events; for full coverage use the APK injection path with native hooks.
- `dispatchGesture` (API 24+) is used for playback; older Android versions are
  not supported for playback (recording still works).
- Replaying inputs into an online game can violate its Terms of Service and may
  result in bans. Test offline, on a secondary account, and only with replays
  you recorded yourself.

## Testing checklist

- [ ] Package name confirmed for the target 2.2091 APK (`pm list packages`).
- [ ] Overlay permission granted; floating panel appears on top of GD.
- [ ] Accessibility service enabled; taps in GD show up as recorded events.
- [ ] Replay saves/loads from the replay list.
- [ ] Playback replays taps at the original timing.
- [ ] (Injection path) Repackaged GD installs, launches, and opens the overlay
  on resume; offsets verified against the 2.2091 dump.
