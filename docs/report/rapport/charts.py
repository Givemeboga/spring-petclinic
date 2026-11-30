"""Graphiques du rapport, générés en SVG à partir des données réelles du projet.

    python docs/report/rapport/charts.py

Sources :
- durées des étapes : Stage View Jenkins du build v4.2.0 #1 (docs/evidence/screenshots/E02-stage-view-*.png)
- SonarQube avant / après : docs/evidence/sonar-01-before.md et sonar-02-after.md
- nombre de tests : build v4.2.0 #1 (rapports JUnit) et scripts/smoke-test.sh
"""
from pathlib import Path

OUT = Path(__file__).resolve().parent / "img"
FONT = "Liberation Sans, Arial, Helvetica, sans-serif"
INK, INK_SOFT, MUTED, GRID = "#1d1d1f", "#46464b", "#6b6b70", "#e4e2de"
BLUE, ORANGE = "#2a78d6", "#eb6834"   # palette de référence, validée (lumière, daltonisme, contraste)


def svg(width, height, body):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {width} {height}" '
            f'width="{width}" height="{height}" font-family="{FONT}">\n{body}</svg>\n')


def text(x, y, s, size=11, fill=INK, anchor="start", weight="normal"):
    return (f'<text x="{x}" y="{y}" font-size="{size}" fill="{fill}" text-anchor="{anchor}" '
            f'font-weight="{weight}">{s}</text>\n')


def hbar(x, y, w, h, color):
    """Barre horizontale ancrée à gauche, extrémité droite arrondie (4 px)."""
    if w <= 0:
        return ""
    r = min(4, h / 2, w)
    return (f'<path d="M{x},{y} H{x + w - r} Q{x + w},{y} {x + w},{y + r} V{y + h - r} '
            f'Q{x + w},{y + h} {x + w - r},{y + h} H{x} Z" fill="{color}"/>\n')


def vbar(x, y_base, w, h, color):
    """Barre verticale ancrée sur l'axe, extrémité haute arrondie (4 px)."""
    if h <= 0:
        return ""
    r = min(4, w / 2, h)
    top = y_base - h
    return (f'<path d="M{x},{y_base} V{top + r} Q{x},{top} {x + r},{top} H{x + w - r} '
            f'Q{x + w},{top} {x + w},{top + r} V{y_base} Z" fill="{color}"/>\n')


def legend(x, y, items):
    out = ""
    for label, color in items:
        out += f'<rect x="{x}" y="{y - 9}" width="11" height="11" rx="2" fill="{color}"/>\n'
        out += text(x + 17, y, label, 11, INK_SOFT)
        x += 24 + len(label) * 6.1
    return out


def fmt_s(v):
    if v < 1:
        return f"{v:.1f} s".replace(".", ",")
    if v >= 60:
        m, s = divmod(int(round(v)), 60)
        return f"{m} min {s:02d} s"
    return f"{v:g} s"


def chart_stages():
    stages = [("Checkout", 9, BLUE), ("Build", 7, BLUE), ("Unit tests", 75, BLUE), ("Integration tests", 31, BLUE),
              ("SonarQube analysis", 10, BLUE), ("Quality Gate", 0.6, BLUE), ("OWASP Dependency-Check", 7, BLUE),
              ("Package", 7, BLUE), ("Publish to Nexus", 9, ORANGE), ("Docker build", 25, BLUE),
              ("Trivy image scan", 5, BLUE), ("Push image", 3, ORANGE), ("Deploy to Minikube", 24, ORANGE),
              ("Smoke tests", 2, ORANGE)]
    W, left, top, row, bh = 640, 168, 44, 21, 14
    plot_w = 400
    vmax = 80
    H = top + row * len(stages) + 34
    b = legend(left, 20, [("Toutes les branches et pull requests", BLUE), ("main et tags uniquement", ORANGE)])
    for t in range(0, vmax + 1, 20):
        gx = left + plot_w * t / vmax
        b += f'<line x1="{gx}" y1="{top - 6}" x2="{gx}" y2="{top + row * len(stages)}" stroke="{GRID}" stroke-width="1"/>\n'
        b += text(gx, top + row * len(stages) + 15, f"{t} s", 10, MUTED, "middle")
    for i, (name, v, color) in enumerate(stages):
        y = top + i * row
        b += text(left - 8, y + bh - 3, name, 10.5, INK_SOFT, "end")
        w = plot_w * v / vmax
        b += hbar(left, y, max(w, 2), bh, color)
        b += text(left + max(w, 2) + 6, y + bh - 3, fmt_s(v), 10, INK)
    b += f'<line x1="{left}" y1="{top - 6}" x2="{left}" y2="{top + row * len(stages)}" stroke="{MUTED}" stroke-width="1"/>\n'
    b += text(W - 8, H - 4, "total ≈ 3 min 47 s", 10, MUTED, "end")
    return svg(W, H, b)


def chart_sonar():
    rows = [("Vulnérabilités", 10, 0), ("Anomalies bloquantes", 3, 0), ("Anomalies de sévérité élevée", 15, 0),
            ("Anomalies ouvertes (toutes)", 48, 22)]
    W, left, top, group, bh, gap = 640, 190, 44, 46, 14, 2
    plot_w, vmax = 380, 50
    H = top + group * len(rows) + 26
    b = legend(left, 20, [("Première analyse", BLUE), ("Après corrections", ORANGE)])
    for t in range(0, vmax + 1, 10):
        gx = left + plot_w * t / vmax
        b += f'<line x1="{gx}" y1="{top - 6}" x2="{gx}" y2="{top + group * len(rows) - 10}" stroke="{GRID}" stroke-width="1"/>\n'
        b += text(gx, top + group * len(rows) + 5, str(t), 10, MUTED, "middle")
    for i, (name, before, after) in enumerate(rows):
        y = top + i * group
        b += text(left - 8, y + bh + 4, name, 10.5, INK_SOFT, "end")
        for j, (v, color) in enumerate([(before, BLUE), (after, ORANGE)]):
            yy = y + j * (bh + gap)
            w = plot_w * v / vmax
            b += hbar(left, yy, w, bh, color)
            b += text(left + w + 6, yy + bh - 3, str(v), 10, INK)
    b += f'<line x1="{left}" y1="{top - 6}" x2="{left}" y2="{top + group * len(rows) - 10}" stroke="{MUTED}" stroke-width="1"/>\n'
    return svg(W, H, b)


def chart_tests():
    bars = [("Unitaires", 98), ("Intégration", 10), ("Fumée", 5)]
    W, H, base, left = 640, 200, 160, 120
    bw, step, vmax, plot_h = 90, 150, 100, 120
    b = ""
    for t in range(0, vmax + 1, 25):
        gy = base - plot_h * t / vmax
        b += f'<line x1="{left - 10}" y1="{gy}" x2="{left + step * len(bars)}" y2="{gy}" stroke="{GRID}" stroke-width="1"/>\n'
        b += text(left - 16, gy + 4, str(t), 10, MUTED, "end")
    for i, (name, v) in enumerate(bars):
        x = left + 20 + i * step
        h = plot_h * v / vmax
        b += vbar(x, base, bw, h, BLUE)
        b += text(x + bw / 2, base - h - 6, str(v), 11, INK, "middle", "bold")
        b += text(x + bw / 2, base + 16, name, 10.5, INK_SOFT, "middle")
    b += f'<line x1="{left - 10}" y1="{base}" x2="{left + step * len(bars)}" y2="{base}" stroke="{MUTED}" stroke-width="1"/>\n'
    b += text(left + step * len(bars) + 14, 64, "100 % de réussite", 11, INK, "start", "bold")
    b += text(left + step * len(bars) + 14, 80, "sur le build v4.2.0 #1", 10.5, INK_SOFT)
    b += text(left + step * len(bars) + 14, 104, "couverture JaCoCo :", 10.5, INK_SOFT)
    b += text(left + step * len(bars) + 14, 120, "95,8 % (seuil 60 %)", 11, INK, "start", "bold")
    return svg(W, H, b)


if __name__ == "__main__":
    for name, fn in [("stages", chart_stages), ("sonar", chart_sonar), ("tests", chart_tests)]:
        (OUT / f"chart-{name}.svg").write_text(fn(), encoding="utf-8")
        print("img/chart-" + name + ".svg")
