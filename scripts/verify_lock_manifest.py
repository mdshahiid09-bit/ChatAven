#!/usr/bin/env python3
"""
ChatAven Zero-Tamper Locked Manifest Guard.
Verifies SHA-256 digests of all PASS_LOCKED files in LOCKED_MANIFEST.json.
Blocks unauthorized modifications unless commit/PR text contains [unlock:<zone_id>].
"""

import argparse
import hashlib
import json
import os
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MANIFEST_PATH = ROOT / "LOCKED_MANIFEST.json"


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def update_manifest() -> int:
    if not MANIFEST_PATH.exists():
        print("ERROR: LOCKED_MANIFEST.json not found.")
        return 1
    data = json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))
    for zone in data.get("zones", []):
        for entry in zone.get("files", []):
            p = ROOT / entry["path"]
            if not p.exists():
                print(f"MISSING FILE: {entry['path']}")
                return 1
            entry["sha256"] = sha256_file(p)
    MANIFEST_PATH.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
    print("Updated LOCKED_MANIFEST.json with current SHA-256 hashes.")
    return 0


def verify_manifest(unlock_context: str) -> int:
    if not MANIFEST_PATH.exists():
        print("ERROR: LOCKED_MANIFEST.json not found.")
        return 1
    data = json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))
    failures = []
    checked = 0

    for zone in data.get("zones", []):
        zone_id = zone["zone_id"]
        status = zone.get("status", "PASS_LOCKED")
        unlocked = f"[unlock:{zone_id}]" in unlock_context
        for entry in zone.get("files", []):
            rel = entry["path"]
            expected = entry["sha256"]
            p = ROOT / rel
            checked += 1
            if not p.exists():
                failures.append(f"[{zone_id}] MISSING: {rel}")
                continue
            actual = sha256_file(p)
            if actual != expected:
                if status == "PASS_LOCKED" and not unlocked:
                    failures.append(
                        f"[{zone_id}] TAMPER DETECTED in {rel} "
                        f"(add [unlock:{zone_id}] and run --update to authorize)"
                    )
                else:
                    print(f"[{zone_id}] Authorized change in {rel} (unlock token present).")

    if failures:
        print("LOCKED MANIFEST VERIFICATION FAILED:")
        for f in failures:
            print("  -", f)
        return 1

    print(f"LOCKED MANIFEST PASS: Verified {checked} locked files across {len(data.get('zones', []))} zones.")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--update", action="store_true", help="Recompute SHA-256 hashes in LOCKED_MANIFEST.json")
    parser.add_argument("--unlock-text", default="", help="Commit message / PR title to check for [unlock:<zone_id>]")
    args = parser.parse_args()
    if args.update:
        return update_manifest()
    ctx = args.unlock_text or os.environ.get("CHATAVEN_UNLOCK_CONTEXT", "")
    return verify_manifest(ctx)


if __name__ == "__main__":
    sys.exit(main())
