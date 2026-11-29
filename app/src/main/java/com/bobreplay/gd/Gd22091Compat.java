package com.bobreplay.gd;

/**
 * Compatibility notes for vanilla Geometry Dash 2.2091 on Android.
 *
 * <p>Bob Replay does NOT depend on Geode (there is no Geode for Android). It
 * works with vanilla GD in two ways:
 * <ul>
 *   <li>{@link com.bobreplay.accessibility.MacroService} records/replays taps
 *   through Android's Accessibility API, which works against the unmodified
 *   game (no root, no repackage).</li>
 *   <li>{@code tools/inject_gd.py} repackages a vanilla GD 2.2091 APK with a
 *   small smali bridge so the repackaged game can launch Bob Replay's overlay
 *   from its own process (no Geode required).</li>
 * </ul>
 *
 * <p>IMPORTANT: the hook points/offsets below are templates. Geometry Dash
 * updates its native layout between builds, so you MUST verify them against the
 * exact 2.2091 APK you target (see docs/GD_22091_COMPAT.md).
 */
public final class Gd22091Compat {
    private Gd22091Compat() {
    }

    /** GD package name on Play Store builds. Alternatives seen: com.robtopx.geometryjump.full. */
    public static final String GD_PACKAGE = "com.robtopx.geometryjump";

    /** GD's main Unity activity. Confirm the exact class name with `apktool d` + grep. */
    public static final String GD_MAIN_ACTIVITY = "com.robtopx.geometryjump.GeometryJump";

    /** Unity/IL2CPP native library. */
    public static final String IL2CPP_LIB = "libil2cpp.so";

    /**
     * Hook points to verify for 2.2091 (offsets TBD per build):
     * <ul>
     *   <li>PlayLayer.update — per-frame hook; useful for frame-accurate state capture.</li>
     *   <li>GameLayer / touch dispatch (onTouchEvent / touchBegan/touchEnded) —
     *   capture raw gameplay touches directly.</li>
     *   <li>GameManager.sharedState() — access to shared game state.</li>
     * </ul>
     * Verification workflow: dump the APK with apktool, run Il2CppDumper on
     * libil2cpp.so to get method offsets, add the base address to get virtual
     * addresses, then patch the .so at fileOffset = vaddr - lib base, or insert
     * smali calls at the Java/Native boundary.
     */
    public static final String HOOK_NOTES =
            "Verify offsets with Il2CppDumper on the 2.2091 libil2cpp.so; " +
                    "document them in docs/GD_22091_COMPAT.md before injecting.";

    /** Smali hook snippet injected by tools/inject_gd.py into GD's main activity onResume. */
    public static final String SMALI_BRIDGE_CLASS = "com/bobreplay/GdBridge";

    public static String packageLabel() {
        return "Geometry Dash 2.2091 (vanilla, no Geode)";
    }
}
