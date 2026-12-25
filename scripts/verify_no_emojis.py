#!/usr/bin/env python3
"""
ChatAven Zero-Emoji Compliance Verifier.
Fails if any emoji codepoint appears in Kotlin, XML, JS/MJS, JSON, YAML, or Markdown files.
"""

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
EXTENSIONS = {".kt", ".kts", ".xml", ".mjs", ".js", ".json", ".yml", ".yaml", ".md", ".sh", ".py"}
SKIP_DIRS = {".git", ".gradle", "build", ".idea", "__pycache__"}

EMOJI_RE = re.compile(
    "["
    "\U0001F300-\U0001F5FF"
    "\U0001F600-\U0001F64F"
    "\U0001F680-\U0001F6FF"
    "\U0001F700-\U0001F77F"
    "\U0001F780-\U0001F7FF"
    "\U0001F800-\U0001F8FF"
    "\U0001F900-\U0001F9FF"
    "\U0001FA00-\U0001FAFF"
    "\U00002600-\U000026FF"
    "\U00002700-\U000027BF"
    "\U0000FE0F"
    "]+",
    flags=re.UNICODE,
)


def main() -> int:
    violations = []
    scanned = 0
    for path in ROOT.rglob("*"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        if not path.is_file() or path.suffix not in EXTENSIONS:
            continue
        scanned += 1
        try:
            text = path.read_text(encoding="utf-8")
        except UnicodeDecodeError:
            continue
        for idx, line in enumerate(text.splitlines(), start=1):
            if EMOJI_RE.search(line):
                violations.append(f"{path.relative_to(ROOT)}:{idx}: emoji detected")

    if violations:
        print("ZERO-EMOJI VERIFICATION FAILED:")
        for v in violations:
            print("  -", v)
        return 1

    print(f"ZERO-EMOJI PASS: Scanned {scanned} files, 0 emojis found.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
