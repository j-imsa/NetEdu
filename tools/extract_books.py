#!/usr/bin/env python3
"""متن دو کتاب را صفحه‌به‌صفحه از PDF بیرون می‌کشد: resources/text/<book>/pNNNN.md

شمارهٔ هر فایل همان شمارهٔ صفحهٔ PDF است. خروجی وارد گیت نمی‌شود.
نیازمند: pdftotext و pdfinfo (بستهٔ poppler-utils)
"""
import pathlib, re, subprocess, sys

ROOT = pathlib.Path(__file__).resolve().parent.parent / "resources"
BOOKS = {"tanenbaum": "*Tanenbaum*.pdf", "kurose": "*Kurose*.pdf"}

for name, pattern in BOOKS.items():
    pdfs = sorted(ROOT.glob(pattern))
    if not pdfs:
        sys.exit(f"{name}: PDF not found in {ROOT}")
    info = subprocess.run(["pdfinfo", pdfs[0]], capture_output=True, text=True, check=True).stdout
    total = int(re.search(r"Pages:\s+(\d+)", info).group(1))
    text = subprocess.run(["pdftotext", pdfs[0], "-"], capture_output=True, text=True, check=True).stdout
    pages = text.split("\f")[:total]
    out = ROOT / "text" / name
    out.mkdir(parents=True, exist_ok=True)
    for number, page in enumerate(pages, 1):
        (out / f"p{number:04d}.md").write_text(f"<!-- {name}, PDF page {number} -->\n\n{page.strip()}\n", encoding="utf-8")
    print(f"{name}: {len(pages)} pages")
