"""Construit le rapport PDF à partir de rapport.html.

    python docs/report/rapport/build.py

1. Remplit le sommaire et remplace chaque <figure data-shot="x.png"> par la capture img/x.png
   (ou par un cadre « capture à ajouter » si elle n'existe pas encore).
2. Imprime la page avec Chrome headless (A4).
3. Retrouve la page de chaque titre grâce aux liens du sommaire, inscrit les numéros de page,
   imprime une seconde fois.
4. Ajoute l'en-tête (titre + logo) et le pied de page (numéro) avec PyMuPDF.

Prérequis : Google Chrome ou Microsoft Edge, Python avec PyMuPDF (pip install pymupdf).
"""
import html
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

import fitz  # PyMuPDF

HERE = Path(__file__).resolve().parent
SOURCE = HERE / "rapport.html"
OUTPUT = HERE.parents[2] / "livrables" / "Rapport_technique_PetClinic_DevOps.pdf"
HEADER_TEXT = "Spring PetClinic — Rapport technique DevOps / DevSecOps"
RED = (0x91 / 255, 0x00 / 255, 0x14 / 255)
BROWSERS = [
    r"C:\Program Files\Google\Chrome\Application\chrome.exe",
    r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
    "google-chrome",
    "chromium",
]

# Sections qui ouvrent une page sans en-tête (comme les ouvertures de chapitre du modèle)
OPENERS = ["intro", "ch1", "ch2", "ch3", "ch4", "ch5", "ch6", "ch7", "ch8", "conclusion", "annexes"]


def browser():
    for b in BROWSERS:
        if os.path.isabs(b) and os.path.exists(b):
            return b
    sys.exit("Chrome ou Edge introuvable")


def toc_entries(src):
    """(niveau, id, libellé) pour chaque chapitre et chaque section numérotée."""
    entries = []
    chapter = 0
    for sec in re.finditer(r'<section class="chapter([^"]*)" id="([^"]+)">(.*?)</section>', src, re.S):
        classes, sid, body = sec.group(1), sec.group(2), sec.group(3)
        title = re.search(r"<h2>(.*?)</h2>", body, re.S).group(1)
        title = re.sub(r"<[^>]+>", "", title).strip()
        if "unnumbered" in classes:
            entries.append((1, sid, title))
            if sid == "annexes":
                for m in re.finditer(r'<h3 class="plain" id="([^"]+)">(.*?)</h3>', body, re.S):
                    entries.append((2, m.group(1), re.sub(r"<[^>]+>", "", m.group(2)).strip()))
            continue
        chapter += 1
        entries.append((1, sid, f"{chapter}. {title}"))
        n = 0
        for m in re.finditer(r'<h3( class="plain")?(?: id="([^"]+)")?>(.*?)</h3>', body, re.S):
            if m.group(1):
                continue
            n += 1
            entries.append((2, m.group(2), f"{chapter}.{n} {re.sub(r'<[^>]+>', '', m.group(3)).strip()}"))
    return entries


def prepare(src, pages):
    toc = []
    for level, sid, label in toc_entries(src):
        num = pages.get(sid, "")
        toc.append(f'<li class="l{level}"><a href="#{sid}">{label}</a><span class="dots"></span>'
                   f'<a href="#{sid}">{num}</a></li>')
    src = src.replace('<ul class="toc" id="toc"><!-- rempli par build.py --></ul>',
                      '<ul class="toc" id="toc">' + "\n".join(toc) + "</ul>")

    def shot(m):
        name, cls, cap = m.group(1), (m.group(2) or ""), html.unescape(m.group(3))
        caption = f'<div class="caption fcap">{cap}</div>'
        if (HERE / "img" / name).exists():
            return f'<figure{cls}><img src="img/{name}" alt="">{caption}</figure>'
        return f'<figure><div class="shot-missing">Capture à ajouter : img/{html.escape(name)}</div>{caption}</figure>'

    src = re.sub(r'<figure data-shot="([^"]+)"( class="[^"]+")? data-caption="([^"]*)"></figure>', shot, src)

    def chart(m):
        # Graphiques vectoriels générés par charts.py, insérés tels quels dans la page
        svg = (HERE / "img" / f"chart-{m.group(1)}.svg").read_text(encoding="utf-8")
        return f'<figure class="chart">{svg}<div class="caption fcap">{html.unescape(m.group(2))}</div></figure>'

    return re.sub(r'<figure data-chart="([^"]+)" data-caption="([^"]*)"></figure>', chart, src)


def print_pdf(page_html, out_pdf):
    tmp = HERE / "_build.html"
    tmp.write_text(page_html, encoding="utf-8")
    try:
        subprocess.run([browser(), "--headless=new", "--disable-gpu", "--no-pdf-header-footer",
                        "--run-all-compositor-stages-before-draw", "--virtual-time-budget=5000",
                        f"--print-to-pdf={out_pdf}", tmp.as_uri()],
                       check=True, capture_output=True, timeout=180)
    finally:
        tmp.unlink(missing_ok=True)


def heading_pages(pdf):
    """id du titre -> index de page (0 = couverture), lu dans les liens internes du sommaire."""
    doc = fitz.open(pdf)
    found = {}
    for pno in range(min(5, doc.page_count)):
        for link in doc[pno].get_links():
            if link.get("nameddest") and "page" in link:
                found[link["nameddest"]] = link["page"]
    doc.close()
    return found


def roman(n):
    vals = [(10, "x"), (9, "ix"), (5, "v"), (4, "iv"), (1, "i")]
    out = ""
    for v, s in vals:
        while n >= v:
            out += s
            n -= v
    return out


def main():
    src = SOURCE.read_text(encoding="utf-8")
    with tempfile.TemporaryDirectory() as d:
        first = os.path.join(d, "pass1.pdf")
        print_pdf(prepare(src, {}), first)
        idx = heading_pages(first)
        missing = [sid for _, sid, _ in toc_entries(src) if sid not in idx]
        if missing:
            sys.exit(f"Titres introuvables dans le PDF : {missing}")
        body_start = idx["intro"]
        labels = {sid: str(p - body_start + 1) for sid, p in idx.items()}

        second = os.path.join(d, "pass2.pdf")
        print_pdf(prepare(src, labels), second)
        if heading_pages(second) != idx:
            sys.exit("La pagination a changé entre les deux passes")

        doc = fitz.open(second)
        logo = str(HERE / "img" / "logo-esprim.png")
        openers = {idx[s] for s in OPENERS}
        for pno in range(1, doc.page_count):
            page = doc[pno]
            w, h = page.rect.width, page.rect.height
            label = roman(pno) if pno < body_start else str(pno - body_start + 1)
            page.insert_textbox(fitz.Rect(0, h - 42, w, h - 24), label, fontname="Times-Roman",
                                fontsize=10.5, align=fitz.TEXT_ALIGN_CENTER)
            if pno >= body_start and pno not in openers:
                page.insert_text((62, 44), HEADER_TEXT, fontname="Times-Roman", fontsize=10)
                page.insert_image(fitz.Rect(w - 62 - 64, 24, w - 62, 47), filename=logo, keep_proportion=True)
                page.draw_line((62, 52), (w - 62, 52), color=(0.4, 0.4, 0.4), width=0.6)
        doc.set_metadata({"title": "Spring PetClinic — Rapport technique DevOps / DevSecOps",
                          "author": "Youssef Ben Chaouacha, Jasser Fattouhi, Iheb Ben Massaoud",
                          "subject": "Projet fil rouge DevOps / DevSecOps 2026-2027",
                          "creator": "rapport.html + build.py", "producer": ""})
        doc.save(str(OUTPUT), garbage=4, deflate=True)
        body_pages = (idx["annexes"] - body_start)
        print(f"{OUTPUT.name} : {doc.page_count} pages, corps du rapport {body_pages} pages "
              f"(introduction à la conclusion), annexes à partir de la page {idx['annexes'] - body_start + 1}")
        doc.close()


if __name__ == "__main__":
    main()
