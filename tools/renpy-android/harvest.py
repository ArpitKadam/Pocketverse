# SPDX-License-Identifier: GPL-3.0-only
"""Fills engine/engine-renpy with the generic parts of the official Ren'Py Android runtime.

Inputs (both from renpy.org, Ren'Py 8.5.3):
  --rapt   renpy-8.5.3-rapt.zip   the Java glue (SDL's activity, Ren'Py's PythonSDLActivity) and librenpython.so
  --apk    any APK built by the official `renpy launcher android_build <project>`; only its game-free parts are taken:
           assets/private.mp3 (Python library and the compiled engine) and assets/x-renpy (the engine's common scripts)

Output, all gitignored: engine/engine-renpy/src/renpy/java, src/renpy/res, src/main/jniLibs/arm64-v8a, src/main/assets.

One edit is made to the official code: PythonSDLActivity's Google Play asset-pack support (Constants.assetPacks is empty
for us) is cut out, so no Google Play library is linked into the app. Run with `python -I tools/renpy-android/harvest.py`.
"""
import argparse
import hashlib
import re
import shutil
import sys
import zipfile
from pathlib import Path

RAPT_JAVA = "rapt/prototype/renpyandroid/src/main/java/"
RAPT_LIB = "rapt/prototype/renpyandroid/src/main/jniLibs/arm64-v8a/librenpython.so"

CONSTANTS = """package org.renpy.android;

public class Constants {
    // No in-app purchasing and no Google Play asset packs (Pocketverse has neither).
    public static String store = "none";

    public static String assetPacks[ ] = { };
}
"""


def patch_activity(text: str) -> str:
    text = text.replace("\r\n", "\n")
    text = re.sub(r"^import com\.google\.android\.(play|gms)\..*\n", "", text, flags=re.M)
    text = text.replace(" implements AssetPackStateUpdateListener", "")
    # The pack manager field, the progress bar field and checkPack(), up to onCreate.
    text, n = re.subn(
        r"    boolean mAllPacksReady = false;.*?(?=    @Override\n    protected void onCreate\()",
        "    boolean mAllPacksReady = true;\n\n    // The pack download progress bar (never shown: there are no packs).\n    ProgressBar mProgressBar = null;\n\n",
        text, count=1, flags=re.S)
    assert n == 1, "asset-pack fields block not found"
    # The pack fetching inside onCreate.
    text, n = re.subn(
        r"        boolean allPacksReady = true;\n\n        if \(Constants\.assetPacks\.length > 0\) \{.*?(?=        mAllPacksReady = allPacksReady;)",
        "        boolean allPacksReady = true;\n\n",
        text, count=1, flags=re.S)
    assert n == 1, "asset-pack block in onCreate not found"
    # The state listener, up to the public API section.
    text, n = re.subn(
        r"    HashMap<String, AssetPackState> assetPackStates.*?(?=    // Support public APIs\.)",
        "", text, count=1, flags=re.S)
    assert n == 1, "onStateUpdate block not found"
    assert "AssetPack" not in text and "google" not in text, "Google Play code is left in PythonSDLActivity"
    return text


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--rapt", required=True, type=Path)
    ap.add_argument("--apk", required=True, type=Path)
    ap.add_argument("--out", type=Path, default=Path(__file__).resolve().parents[2] / "engine" / "engine-renpy")
    args = ap.parse_args()
    out: Path = args.out

    for sub in ("src/renpy", "src/main/jniLibs", "src/main/assets"):
        shutil.rmtree(out / sub, ignore_errors=True)

    with zipfile.ZipFile(args.rapt) as z:
        for name in z.namelist():
            if name.startswith(RAPT_JAVA) and name.endswith(".java"):
                dest = out / "src/renpy/java" / name[len(RAPT_JAVA):]
                dest.parent.mkdir(parents=True, exist_ok=True)
                data = z.read(name).decode("utf-8")
                if name.endswith("/PythonSDLActivity.java"):
                    data = patch_activity(data)
                if name.endswith("/RenPyFileProvider.java"):
                    # The official build puts its R class in org.renpy.android; in this module R belongs to its namespace.
                    data = data.replace("super(R.xml.file_paths)", "super(com.pocketverse.engine.renpy.R.xml.file_paths)")
                    assert "com.pocketverse.engine.renpy.R" in data
                dest.write_text(data.replace("\r\n", "\n"), encoding="utf-8", newline="\n")
        (out / "src/renpy/java/org/renpy/android/Constants.java").write_text(CONSTANTS, encoding="utf-8", newline="\n")
        xml = out / "src/renpy/res/xml/file_paths.xml"
        xml.parent.mkdir(parents=True, exist_ok=True)
        xml.write_bytes(z.read("rapt/prototype/renpyandroid/src/main/res/xml/file_paths.xml"))
        lib = out / "src/main/jniLibs/arm64-v8a/librenpython.so"
        lib.parent.mkdir(parents=True, exist_ok=True)
        lib.write_bytes(z.read(RAPT_LIB))

    with zipfile.ZipFile(args.apk) as z:
        private = z.read("assets/private.mp3")
        (out / "src/main/assets").mkdir(parents=True, exist_ok=True)
        (out / "src/main/assets/private.mp3").write_bytes(private)
        common = [n for n in z.namelist() if n.startswith("assets/x-renpy/") and not n.endswith("/")]
        assert common, "no assets/x-renpy in the APK"
        for name in common:
            dest = out / "src/main" / name
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_bytes(z.read(name))

    res = out / "src/renpy/res/values"
    res.mkdir(parents=True, exist_ok=True)
    (res / "renpy_private.xml").write_text(
        '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
        '    <!-- Generated by tools/renpy-android/harvest.py. private_version tells the activity when to unpack private.mp3 again. -->\n'
        f'    <string name="private_version">{hashlib.md5(private).hexdigest()}</string>\n'
        '    <string name="appName">Pocketverse Renpy</string>\n'
        '    <string name="iconName">Pocketverse Renpy</string>\n'
        '</resources>\n', encoding="utf-8", newline="\n")
    print(f"done: {len(common)} common assets, private.mp3 {len(private)} bytes, librenpython.so {lib.stat().st_size} bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
