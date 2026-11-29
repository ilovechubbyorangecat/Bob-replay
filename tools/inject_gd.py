#!/usr/bin/env python3
"""
Inject Bob Replay's replay bridge into a vanilla Geometry Dash 2.2091 APK.

This repackages the unmodified GD APK (no Geode dependency) by adding a small
smali bridge that launches Bob Replay's floating overlay from inside GD's
process, then rebuilds and signs the APK.

Usage:
    python3 tools/inject_gd.py \
        --apk GeometryDash_2.2091.apk \
        --out GeometryDash_2.2091_bobreplay.apk \
        --keystore release.keystore --keyalias mykey

If --keystore is omitted, a temporary debug keystore is generated (suitable for
sideloading on your own devices; not for Play Store distribution).

Prerequisites (workstation): apktool, apksigner (Android SDK build-tools),
keytool, python3.
"""

import argparse
import hashlib
import os
import re
import shutil
import subprocess
import sys
import tempfile

GD_MAIN_ACTIVITY_SMALI = "com/robtopx/geometryjump/GeometryJump.smali"
BRIDGE_SMALI_SRC = os.path.join(
    os.path.dirname(__file__), "smali_patches", "com", "bobreplay", "GdBridge.smali")
HOOK_METHOD = ".method public onResume()V"
HOOK_SUPER_CALL = "invoke-super {p0}, Landroid/app/Activity;->onResume()V"
HOOK_INJECTION = (
    "    invoke-static {p0}, Lcom/bobreplay/GdBridge;->startOverlay(Landroid/content/Context;)V\n"
)


def run(cmd, **kwargs):
    print("$", " ".join(cmd))
    subprocess.run(cmd, check=True, **kwargs)


def require_tool(name):
    if shutil.which(name) is None:
        sys.exit(
            f"error: '{name}' not found on PATH. Install it (e.g. Android SDK "
            f"build-tools for apksigner, apktool for apktool) and re-run."
        )


def decode_apk(apk, out_dir):
    run(["apktool", "d", "-f", "-o", out_dir, apk])


def copy_bridge(decoded_dir):
    dest_dir = os.path.join(decoded_dir, "smali", "com", "bobreplay")
    os.makedirs(dest_dir, exist_ok=True)
    shutil.copy(BRIDGE_SMALI_SRC, os.path.join(dest_dir, "GdBridge.smali"))
    print(f"copied GdBridge.smali into {dest_dir}")


def find_activity_smali(decoded_dir):
    # Allow overrides: common GD package variants
    candidates = [
        os.path.join(decoded_dir, "smali", GD_MAIN_ACTIVITY_SMALI),
        os.path.join(decoded_dir, "smali_classes2", GD_MAIN_ACTIVITY_SMALI),
    ]
    for c in candidates:
        if os.path.exists(c):
            return c
    # Fallback: search for any GeometryJump activity
    for root, _, files in os.walk(os.path.join(decoded_dir, "smali")):
        for f in files:
            if f == "GeometryJump.smali":
                return os.path.join(root, f)
    sys.exit("error: could not locate GeometryJump.smali in decoded APK")


def inject_hook(smali_path):
    with open(smali_path, "r", encoding="utf-8") as f:
        content = f.read()

    if HOOK_INJECTION.strip() in content:
        print("hook already present, skipping")
        return

    # Insert the bridge call right after the Activity.onResume() super call
    # inside GeometryJump.onResume.
    pattern = re.compile(re.escape(HOOK_SUPER_CALL) + r"\n")
    match = pattern.search(content)
    if not match:
        sys.exit(
            f"error: could not find '{HOOK_SUPER_CALL}' in {smali_path}; "
            "the onResume shape differs for this build — patch manually."
        )
    pos = match.end()
    content = content[:pos] + HOOK_INJECTION + content[pos:]

    with open(smali_path, "w", encoding="utf-8") as f:
        f.write(content)
    print(f"injected bridge hook into {smali_path}")


def build_apk(decoded_dir, unsigned_apk):
    run(["apktool", "b", "-o", unsigned_apk, decoded_dir])


def sign_apk(unsigned_apk, signed_apk, keystore, keyalias, storepass=None):
    if keystore is None:
        # Temporary debug keystore
        fd, keystore = tempfile.mkstemp(suffix=".keystore")
        os.close(fd)
        run([
            "keytool", "-genkeypair", "-v", "-keystore", keystore,
            "-alias", "androiddebugkey", "-keyalg", "RSA", "-keysize", "2048",
            "-validity", "10000", "-dname", "CN=Android Debug",
            "-storepass", "android", "-keypass", "android"
        ], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        keyalias = "androiddebugkey"
        storepass = "android"

    cmd = ["apksigner", "sign", "--ks", keystore, "--ks-key-alias", keyalias,
           "--out", signed_apk, unsigned_apk]
    if storepass is not None:
        cmd.extend(["--ks-pass", f"pass:{storepass}"])
    run(cmd)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--apk", required=True, help="vanilla GD 2.2091 APK")
    parser.add_argument("--out", required=True, help="output modded APK path")
    parser.add_argument("--keystore", help="signing keystore (debug keystore if omitted)")
    parser.add_argument("--keyalias", help="key alias")
    parser.add_argument("--storepass", help="keystore password")
    args = parser.parse_args()

    require_tool("apktool")
    require_tool("apksigner")
    require_tool("keytool")

    with tempfile.TemporaryDirectory(prefix="bobreplay-inject-") as work:
        decoded = os.path.join(work, "gd_decoded")
        unsigned = os.path.join(work, "gd_unsigned.apk")

        print(f"[1/4] Decoding {args.apk}")
        decode_apk(args.apk, decoded)

        print("[2/4] Injecting smali bridge")
        copy_bridge(decoded)
        inject_hook(find_activity_smali(decoded))

        print("[3/4] Rebuilding APK")
        build_apk(decoded, unsigned)

    print("[4/4] Signing APK")
    sign_apk(unsigned, args.out, args.keystore, args.keyalias, args.storepass)
    print(f"done: {args.out}")
    print("Note: install Bob Replay on the device and grant overlay + accessibility "
          "permissions before launching the modded GD.")


if __name__ == "__main__":
    main()
