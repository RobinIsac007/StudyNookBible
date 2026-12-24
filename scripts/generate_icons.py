#!/usr/bin/env python3
"""Generate the app's icon set as Android vector drawables.

Every icon shares one 24-unit grid, one stroke width and round caps/joins, and is drawn in a
single colour so Compose can tint it for the Light, Sepia and Dark themes.

    python scripts/generate_icons.py

Writes core/designsystem/src/main/res/drawable/ic_<name>.xml and docs/icons/preview.html.
"""
from __future__ import annotations

import math
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DRAWABLES = ROOT / "core/designsystem/src/main/res/drawable"
PREVIEW = ROOT / "docs/icons/preview.html"
STROKE = 1.8

STROKE_STYLE, FILL_STYLE, HOLE_STYLE = "stroke", "fill", "evenodd"


def f(value: float) -> str:
    return f"{value:.2f}".rstrip("0").rstrip(".")


def circle(cx: float, cy: float, r: float) -> str:
    return f"M{f(cx - r)} {f(cy)}a{f(r)} {f(r)} 0 1 0 {f(2 * r)} 0a{f(r)} {f(r)} 0 1 0 {f(-2 * r)} 0z"


def rounded_rect(x: float, y: float, w: float, h: float, r: float = 1.5) -> str:
    return (f"M{f(x + r)} {f(y)}h{f(w - 2 * r)}a{f(r)} {f(r)} 0 0 1 {f(r)} {f(r)}v{f(h - 2 * r)}"
            f"a{f(r)} {f(r)} 0 0 1 {f(-r)} {f(r)}h{f(-(w - 2 * r))}a{f(r)} {f(r)} 0 0 1 {f(-r)} {f(-r)}"
            f"v{f(-(h - 2 * r))}a{f(r)} {f(r)} 0 0 1 {f(r)} {f(-r)}z")


def gear(cx: float = 12, cy: float = 12, outer: float = 9, inner: float = 6.9, teeth: int = 8) -> str:
    def point(angle_deg: float, r: float) -> str:
        a = math.radians(angle_deg - 90)
        return f"{f(cx + r * math.cos(a))} {f(cy + r * math.sin(a))}"

    step = 360 / teeth
    parts = []
    for i in range(teeth):
        centre = i * step
        parts.append(("M" if i == 0 else "L") + point(centre - 13, inner))
        parts.append("L" + point(centre - 7, outer))
        parts.append("L" + point(centre + 7, outer))
        parts.append("L" + point(centre + 13, inner))
        parts.append(f"A{f(inner)} {f(inner)} 0 0 1 " + point(centre + step - 13, inner))
    return "".join(parts) + "z" + circle(cx, cy, 2.9)


def link(a: tuple[float, float], b: tuple[float, float], r: float) -> str:
    """A line between two circles of radius r, starting and ending at their edges."""
    dx, dy = b[0] - a[0], b[1] - a[1]
    d = math.hypot(dx, dy)
    ux, uy = dx / d, dy / d
    return f"M{f(a[0] + ux * r)} {f(a[1] + uy * r)}L{f(b[0] - ux * r)} {f(b[1] - uy * r)}"


def share() -> str:
    r, top, mid, bottom = 2.6, (17.5, 5.5), (6.5, 12), (17.5, 18.5)
    gap = r + 0.9
    return circle(*top, r) + circle(*mid, r) + circle(*bottom, r) + link(mid, top, gap) + link(mid, bottom, gap)


BOOKMARK = "M7.5 3.5h9a1.5 1.5 0 0 1 1.5 1.5v15.5l-6-4-6 4V5a1.5 1.5 0 0 1 1.5-1.5z"
CHECK_HOLE = "M7.4 12.5l1.4-1.4 2 2 4.6-4.6 1.4 1.4-6 6z"

ICONS: dict[str, list[tuple[str, str]]] = {
    "arrow_back": [("M19 12H5M11 6l-6 6 6 6", STROKE_STYLE)],
    "arrow_forward": [("M5 12h14M13 6l6 6-6 6", STROKE_STYLE)],
    "account_circle": [(circle(12, 12, 9) + circle(12, 10, 3.2)
                        + "M6.7 18.3c1.3-2 3.1-3 5.3-3s4 1 5.3 3", STROKE_STYLE)],
    "bookmark": [(BOOKMARK, FILL_STYLE)],
    "bookmark_border": [(BOOKMARK, STROKE_STYLE)],
    "bookmarks": [("M6.5 7h8a1.5 1.5 0 0 1 1.5 1.5v12l-5.5-3.6-5.5 3.6v-12A1.5 1.5 0 0 1 6.5 7z"
                   "M9 3.5h8.5A1.5 1.5 0 0 1 19 5v12", STROKE_STYLE)],
    "check_circle": [(circle(12, 12, 9.5) + CHECK_HOLE, HOLE_STYLE)],
    "check_circle_outline": [(circle(12, 12, 9) + "M8 12.4l2.7 2.7L16 9.8", STROKE_STYLE)],
    "content_copy": [(rounded_rect(9, 8.5, 11, 12) + "M15.5 5.5V5A1.5 1.5 0 0 0 14 3.5H5.5A1.5 1.5 0 0 0 4 5v9.5"
                      "A1.5 1.5 0 0 0 5.5 16H6", STROKE_STYLE)],
    "date_range": [(rounded_rect(4, 5, 16, 15) + "M4 10h16M8.5 3v4M15.5 3v4"
                    "M7.75 14h.5M11.75 14h.5M15.75 14h.5M7.75 17h.5M11.75 17h.5", STROKE_STYLE)],
    "description": [("M13.5 3.5H7A1.5 1.5 0 0 0 5.5 5v14A1.5 1.5 0 0 0 7 20.5h10a1.5 1.5 0 0 0 1.5-1.5V8.5z"
                     "M13.5 3.5v5h5M9 13h6M9 16.5h4", STROKE_STYLE)],
    "format_color_fill": [("M14.8 4.2l5 5-8.6 8.6H6.2v-5zM12.3 6.7l5 5M4 21h16", STROKE_STYLE)],
    "home": [("M4 10.5L12 4l8 6.5M6 9v9.5A1.5 1.5 0 0 0 7.5 20h3v-5h3v5h3a1.5 1.5 0 0 0 1.5-1.5V9", STROKE_STYLE)],
    "menu_book": [("M12 6.6C10.2 5.3 7.8 4.6 3.5 4.6v13.2c4.3 0 6.7.7 8.5 2 1.8-1.3 4.2-2 8.5-2V4.6"
                   "c-4.3 0-6.7.7-8.5 2zM12 6.6v13.2", STROKE_STYLE)],
    "question_answer": [("M4.5 4.5h10a1.5 1.5 0 0 1 1.5 1.5v6.5a1.5 1.5 0 0 1-1.5 1.5H9l-4 3.5V14h-.5A1.5 1.5 0 0 1 3 12.5V6"
                         "a1.5 1.5 0 0 1 1.5-1.5zM19 9h.5A1.5 1.5 0 0 1 21 10.5V17a1.5 1.5 0 0 1-1.5 1.5H19v2.5l-3.2-2.5"
                         "H11.5A1.5 1.5 0 0 1 10 17v-.5", STROKE_STYLE)],
    "search": [(circle(10.5, 10.5, 6.5) + "M15.3 15.3L20 20", STROKE_STYLE)],
    "settings": [(gear(), STROKE_STYLE)],
    "share": [(share(), STROKE_STYLE)],
    "tune": [("M4 7h9M17 7h3M4 17h3M11 17h9" + circle(15, 7, 2) + circle(9, 17, 2), STROKE_STYLE)],
    "translate": [("M3.5 5.5h9M8 3.5v2M10.8 5.5c-.8 3.6-3 6.5-6.8 8.2M6.4 9c1 2 2.6 3.6 4.8 4.6"
                   "M13 20.5l4-9.5 4 9.5M14.4 17.3h5.2", STROKE_STYLE)],
    "vertical_split": [(rounded_rect(3, 5, 18, 14) + "M12 5v14", STROKE_STYLE)],
    "view_column": [(rounded_rect(3, 5, 18, 14) + "M9 5v14M15 5v14", STROKE_STYLE)],
    "more_vert": [(circle(12, 5.5, 1.6) + circle(12, 12, 1.6) + circle(12, 18.5, 1.6), FILL_STYLE)],
    "send": [("M4 11.8L20 4l-6.2 16-2.9-6.8zM10.9 13.2L20 4", STROKE_STYLE)],
    "close": [("M6 6l12 12M18 6L6 18", STROKE_STYLE)],
    "play_arrow": [("M8 5.5v13l10-6.5z", FILL_STYLE)],
    "link": [("M10 16H7.5a4 4 0 0 1 0-8H10M14 8h2.5a4 4 0 0 1 0 8H14M8.5 12h7", STROKE_STYLE)],
    "download": [("M12 4v11M7.5 10.5 12 15l4.5-4.5M5 19.5h14", STROKE_STYLE)],
    "stop": [(rounded_rect(6.5, 6.5, 11, 11, 1.5), FILL_STYLE)],
    "image": [(rounded_rect(3.5, 4.5, 17, 15) + circle(9, 9.8, 1.7) + "M3.5 17l5-4.5 3.5 3 3-2.5 5.5 4.5", STROKE_STYLE)],
    "history": [("M4.6 13.2A7.5 7.5 0 1 0 6.1 7.4M3.8 4.8v3.6h3.6M12 8v4.3l2.9 1.8", STROKE_STYLE)],
    "edit_note": [("M15.6 4.4l4 4L9 19H5v-4zM13.2 6.8l4 4M12.5 20h7.5", STROKE_STYLE)],
    "delete": [("M4.5 6.5h15M9.5 6.5V4.8A1.3 1.3 0 0 1 10.8 3.5h2.4a1.3 1.3 0 0 1 1.3 1.3v1.7"
                "M6.5 6.5l.9 12.6A1.5 1.5 0 0 0 8.9 20.5h6.2a1.5 1.5 0 0 0 1.5-1.4l.9-12.6M10.2 10.5v6M13.8 10.5v6", STROKE_STYLE)],
}


def vector_xml(paths: list[tuple[str, str]]) -> str:
    body = []
    for data, style in paths:
        if style == STROKE_STYLE:
            body.append(f'    <path android:pathData="{data}" android:fillColor="#00000000" android:strokeColor="#FF000000" '
                        f'android:strokeWidth="{STROKE}" android:strokeLineCap="round" android:strokeLineJoin="round"/>')
        else:
            fill_type = ' android:fillType="evenOdd"' if style == HOLE_STYLE else ""
            body.append(f'    <path android:pathData="{data}" android:fillColor="#FF000000"{fill_type}/>')
    return ('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" '
            'android:viewportWidth="24" android:viewportHeight="24">\n' + "\n".join(body) + "\n</vector>\n")


def svg(paths: list[tuple[str, str]], colour: str) -> str:
    parts = []
    for data, style in paths:
        if style == STROKE_STYLE:
            parts.append(f'<path d="{data}" fill="none" stroke="{colour}" stroke-width="{STROKE}" '
                         'stroke-linecap="round" stroke-linejoin="round"/>')
        else:
            rule = ' fill-rule="evenodd"' if style == HOLE_STYLE else ""
            parts.append(f'<path d="{data}" fill="{colour}"{rule}/>')
    return f'<svg viewBox="0 0 24 24" width="48" height="48">{"".join(parts)}</svg>'


def preview_html() -> str:
    themes = [("Light", "#F6F4EF", "#01411C"), ("Sepia", "#F4ECD8", "#3B2F24"), ("Dark", "#111311", "#E3E6E1")]
    rows = []
    for title, background, colour in themes:
        cells = "".join(f'<figure>{svg(paths, colour)}<figcaption>{name}</figcaption></figure>'
                        for name, paths in ICONS.items())
        rows.append(f'<section style="background:{background};color:{colour}"><h2>{title}</h2><div>{cells}</div></section>')
    return ("<!DOCTYPE html><html><head><meta charset='utf-8'><title>Study Nook icons</title><style>"
            "body{margin:0;font-family:sans-serif}section{padding:16px 24px}h2{margin:0 0 12px;font-size:16px}"
            "div{display:grid;grid-template-columns:repeat(auto-fill,96px);gap:8px}"
            "figure{margin:0;display:flex;flex-direction:column;align-items:center;gap:4px}"
            "figcaption{font-size:10px;opacity:.75;text-align:center}</style></head><body>"
            + "".join(rows) + "</body></html>\n")


def main() -> None:
    DRAWABLES.mkdir(parents=True, exist_ok=True)
    expected = {f"ic_{name}.xml" for name in ICONS}
    for old in DRAWABLES.glob("ic_*.xml"):
        if old.name not in expected:
            old.unlink()
    for name, paths in ICONS.items():
        (DRAWABLES / f"ic_{name}.xml").write_text(vector_xml(paths), encoding="utf-8")
    PREVIEW.parent.mkdir(parents=True, exist_ok=True)
    PREVIEW.write_text(preview_html(), encoding="utf-8")
    print(f"Wrote {len(ICONS)} icons to {DRAWABLES.relative_to(ROOT)} and {PREVIEW.relative_to(ROOT)}")


if __name__ == "__main__":
    main()
