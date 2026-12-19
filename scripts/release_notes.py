#!/usr/bin/env python3
"""Writes a release's notes on GitHub from app/src/main/assets/whats-new.txt, the file the app shows after an update.

  release_notes.py 1.11.0      Cibim 1.11.0's lines
  release_notes.py --dev SHA   the top release's lines, for a Cibim Dev build of SHA

The notes have the lines in English and Azerbaijani for people reading GitHub, and the same lines, as written in the file,
inside an HTML comment, which GitHub doesn't show and the app reads before an update (whatsNewInReleaseNotes).
"""
import pathlib
import sys

FILE = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/assets/whats-new.txt"
KINDS = {"new": ("New", "Yeni"), "better": ("Better", "Daha yaxşı"), "fixed": ("Fixed", "Düzəldildi")}


def sections():
    found, version = {}, None
    order = []
    for raw in FILE.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if line.startswith("## "):
            version = line[3:].strip()
            order.append(version)
            found[version] = []
        elif line and not line.startswith("#") and version:
            parts = [p.strip() for p in line.split("|")]
            if len(parts) == 3 and all(parts) and parts[0].lower() in KINDS:
                found[version].append((parts[0].lower(), parts[1], parts[2]))
    return order, found


def notes(lines):
    if not lines:
        return ""
    english = "\n".join(f"- {KINDS[k][0]}: {en}" for k, en, _ in lines)
    azerbaijani = "\n".join(f"- {KINDS[k][1]}: {az}" for k, _, az in lines)
    hidden = "\n".join(f"{k} | {en} | {az}" for k, en, az in lines)
    return f"### What's new\n{english}\n\n### Yeniliklər\n{azerbaijani}\n\n<!-- cibim-whats-new\n{hidden}\n-->\n"


def main(args):
    order, found = sections()
    if args[:1] == ["--dev"]:
        sha = args[1] if len(args) > 1 else ""
        top = found[order[0]] if order else []
        print(f"Cibim Dev from {sha}. For testing: it has its own data.\n\n" + notes(top))
    elif len(args) == 1:
        lines = found.get(args[0], [])
        if not lines:
            sys.exit(f"whats-new.txt has no lines for {args[0]}: add them before tagging.")
        print(notes(lines))
    else:
        sys.exit(__doc__)


if __name__ == "__main__":
    main(sys.argv[1:])
