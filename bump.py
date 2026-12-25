#!/usr/bin/env python3
"""Usage: python3 bump.py 1.3.0  (updates VERSION and the wiki text, never the download URLs)."""
import pathlib, re, sys

new = sys.argv[1]
version = pathlib.Path("VERSION")
old = version.read_text().strip()
page = pathlib.Path("web/index.html")
pattern = r'(https?://[^"\'\\<\s]+)|(?<![\d.])' + re.escape(old) + r'(?!\.?\d)'
page.write_text(re.sub(pattern, lambda m: m.group(1) or new, page.read_text(encoding="utf-8")), encoding="utf-8")
version.write_text(new + "\n")
print(old, "->", new, "| update the download links in web/index.html by hand")
