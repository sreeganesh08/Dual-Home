"""Generate downloads/latest.properties from the versioned APK using Android build tools."""
import argparse
import hashlib
import re
import subprocess
from pathlib import Path

root = Path(__file__).resolve().parents[1]
args = argparse.ArgumentParser()
args.add_argument("version")
args.add_argument("notes")
options = args.parse_args()
version = options.version
notes = options.notes.strip()
if not re.fullmatch(r"[0-9]{1,5}(?:[.][0-9]{1,5}){1,2}", version):
    args.error("Expected a dotted numeric version")
if not 1 <= len(notes) <= 700 or not notes.isprintable():
    args.error("Use a short single line for the changelog")

def signer(apk):
    report = subprocess.check_output(["apksigner", "verify", "--print-certs", apk], text=True)
    keys = set(re.findall(r"certificate SHA-256 digest: ([a-f0-9]+)", report))
    if not keys:
        raise ValueError("No signer found")
    return keys

downloads = root / "downloads"
apk = downloads / f"v{version}" / f"DualHome-{version}.apk"
if signer(apk) != signer(downloads / "v2.2/DualHome-2.2.apk"):
    args.error("The APK signer differs from the original installation")
info = subprocess.check_output(["aapt", "dump", "badging", apk], text=True)
match = re.search(r"package: name='dev[.]dualhome' versionCode='([0-9]+)' versionName='([^']+)'", info)
if not match or match[2] != version:
    args.error("Unexpected package or version")
size = apk.stat().st_size
if not 0 < size <= 128 * 1024 * 1024:
    args.error("APK exceeds the updater size limit")
feed = downloads / "latest.properties"
if feed.exists():
    previous = re.search(r"^code=([0-9]+)$", feed.read_text(), re.M)
    if previous and int(match[1]) <= int(previous[1]):
        args.error("Increment versionCode before publishing a new build")
sha = hashlib.sha256(apk.read_bytes()).hexdigest()
notes = notes.replace(chr(92), chr(92) * 2)
feed.write_text(f"version={version}\ncode={match[1]}\nbytes={size}\nsha256={sha}\nnotes={notes}\n", encoding="utf-8")
