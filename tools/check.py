#!/usr/bin/env python3
"""Run before every push: python3 tools/check.py --docs <docs clone>"""
import argparse, pathlib, re, sys

APP = pathlib.Path(__file__).resolve().parent.parent
SECRET = re.compile(r"github_pat_[A-Za-z0-9_]{20,}|ghp_[A-Za-z0-9]{20,}|sk-[A-Za-z0-9_-]{20,}|BEGIN [A-Z ]*PRIVATE KEY")
EMAIL = re.compile(r"[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[a-z]{2,}")
GATED = re.compile(r"android\.webkit|java\.net\.|okhttp|HttpsURLConnection|android\.permission\.INTERNET")
APPROVED = {  # files allowed to hold network or web view code; see the connection register
    "app/src/main/AndroidManifest.xml",
    "app/src/main/kotlin/io/github/gc3/myourai/providers/UrlTransport.kt",
    "app/src/sideload/kotlin/io/github/gc3/myourai/update/Updater.kt",
}
errors = []

def files(root):
    for p in root.rglob("*"):
        rel = p.relative_to(root).as_posix()
        if p.is_file() and not rel.startswith((".git/", ".gradle/", "build/", "app/build/")):
            yield p, rel

def scan(root, app):
    for p, rel in files(root):
        try:
            text = p.read_text(encoding="utf-8")
        except UnicodeDecodeError:
            continue
        if SECRET.search(text):
            errors.append(f"secret: {rel}")
        if EMAIL.search(text) and rel != "gradle/verification-metadata.xml":
            errors.append(f"e-mail address: {rel}")
        if app and rel.startswith("app/src/") and not rel.startswith("app/src/test") and GATED.search(text) and rel not in APPROVED:
            errors.append(f"unapproved network or web view code: {rel}")

def docs(root):
    for p, rel in files(root):
        if rel.endswith(".md") and p.stat().st_size > 64 * 1024:
            errors.append(f"over 64 KB: {rel}")
    if (root / "INDEX.md").stat().st_size > 5 * 1024:
        errors.append("INDEX.md over 5 KB")
    decisions = (root / "DECISIONS.md").read_text(encoding="utf-8")
    known = [int(n) for n in re.findall(r"^## (\d+)\.", decisions, re.M)]
    if known != list(range(1, len(known) + 1)):
        errors.append("decision numbers are not 1..N in order")
    index = (root / "INDEX.md").read_text(encoding="utf-8")
    for name, pattern in (("DECISIONS", r"^## (\d+)\."), ("NOTES", r"^## (\d+)\."), ("ROADMAP", r"DP(\d+)")):
        numbers = [int(n) for n in re.findall(pattern, (root / f"{name}.md").read_text(encoding="utf-8"), re.M)]
        row = re.search(rf"^\| {name}\.md \|.*?(\d+) \|$", index, re.M) if name != "ROADMAP" else re.search(r"DP1 to DP(\d+)", index)
        if not row or int(row.group(1)) != max(numbers):
            errors.append(f"INDEX range for {name}.md is not up to {max(numbers)}")
    for name in ("ROADMAP.md", "ARCHITECTURE.md", "SESSIONS.md", "INDEX.md"):
        for m in re.finditer(r"[Dd]ecisions? (\d+)", (root / name).read_text(encoding="utf-8")):
            if int(m.group(1)) not in known:
                errors.append(f"{name} cites missing decision {m.group(1)}")

args = argparse.ArgumentParser()
args.add_argument("--docs", type=pathlib.Path)
a = args.parse_args()
scan(APP, app=True)
if a.docs:
    scan(a.docs, app=False)
    docs(a.docs)
for e in errors:
    print("ERROR", e)
print(f"{len(errors)} error(s)")
sys.exit(1 if errors else 0)
