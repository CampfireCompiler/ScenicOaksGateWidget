"""Generate the oak drawables in res/drawable/.

Run from the repo root:  python3 tools/gen_oak.py [--svg]

  ic_oak.xml               tree only (app icon, header)
  widget_open_wide.xml     tree + "Open Gate" on one line (2x2 widget)
  widget_open_stacked.xml  tree + "Open" / "Gate" stacked (1x1 widget)
  widget_setup.xml         tree + "Set up" (widget before sign-in)
  widget_banner_open.xml   green "Open Gate" beside the tree, like the app
                           header (1x4, 1x5, 2x4, 2x5 widgets)
  widget_banner_setup.xml  same with "Set up"

The widget labels are drawn as outlines from res/font/nunito_extrabold.ttf, so
they always sit on the canopy whatever shape the launcher makes the tile.
Needs fontTools for the widget drawables (pip install fonttools).
--svg also writes previews/*.svg for viewing in a browser.
"""
import math
import os
import random
import sys

G = "#355E3B"  # hunter green
FONT = "res/font/nunito_extrabold.ttf"

# Canopy: a wide, low dome with a fine leafy edge, built from overlapping circles.
random.seed(7)
circles = []
cx, cy, rx, ry = 54, 47, 45, 28
n = 30
for i in range(n + 1):  # leafy edge; the sides hang a little below the center line
    a = math.pi - 0.22 + (math.pi + 0.44) * i / n
    circles.append((cx + rx * math.cos(a), cy + ry * math.sin(a), random.uniform(4.6, 6.4)))
for i in range(15):  # underside: lower at the sides, open near the trunk
    x = 14 + i * 5.7
    y = 60 + 4.5 * ((x - 54) / 40) ** 2
    circles.append((x, y, random.uniform(4.2, 5.4)))

trunk = "M38,88 C44,87 47,84 48,79 L49,63 L59,63 L60,79 C61,84 64,87 70,88 Z"
ground = "M28,88 L80,88"
branches = ["M54,73 L24,60", "M53,71 L36,58", "M55,71 L72,58", "M54,73 L84,60", "M52,68 L45,58", "M56,68 L63,58"]


def circle_path(x, y, r):
    return f"M{x-r:.1f},{y:.1f} a{r:.1f},{r:.1f} 0 1,0 {2*r:.1f},0 a{r:.1f},{r:.1f} 0 1,0 {-2*r:.1f},0 Z"


# Separate paths so overlapping fills never cancel each other out. The half
# ellipse and the band below it overlap by 2 units so no anti-aliased seam shows.
canopy_parts = [
    "M11,47 a43,26 0 0,1 86,0 Z",
    "M11,45 L97,45 L95,60 L76,58 L54,56 L32,58 L13,60 Z",
    " ".join(circle_path(*c) for c in circles),
]


def text_path(lines, center_y, max_width, max_cap):
    """Outline `lines` in the Nunito font, centered at x=54 around center_y."""
    from fontTools.pens.svgPathPen import SVGPathPen
    from fontTools.pens.transformPen import TransformPen
    from fontTools.ttLib import TTFont

    font = TTFont(FONT)
    gs, cmap = font.getGlyphSet(), font.getBestCmap()
    cap = font["OS/2"].sCapHeight
    adv = lambda s: sum(gs[cmap[ord(c)]].width for c in s)
    scale = min(max_width / max(adv(l) for l in lines), max_cap / cap)
    gap = cap * scale * 1.45                       # baseline-to-baseline
    block = cap * scale + gap * (len(lines) - 1)   # cap top of line 1 to baseline of last
    baseline = center_y - block / 2 + cap * scale
    pen = SVGPathPen(gs, ntos=lambda v: f"{v:.2f}".rstrip("0").rstrip("."))
    for line in lines:
        x = 54 - adv(line) * scale / 2
        for ch in line:
            g = gs[cmap[ord(ch)]]
            g.draw(TransformPen(pen, (scale, 0, 0, -scale, x, baseline)))
            x += g.width * scale
        baseline += gap
    return pen.getCommands()


def line_path(text, x, baseline, cap_h):
    """Outline one line of text starting at x; returns (path, width)."""
    from fontTools.pens.svgPathPen import SVGPathPen
    from fontTools.pens.transformPen import TransformPen
    from fontTools.ttLib import TTFont

    font = TTFont(FONT)
    gs, cmap = font.getGlyphSet(), font.getBestCmap()
    scale = cap_h / font["OS/2"].sCapHeight
    pen = SVGPathPen(gs, ntos=lambda v: f"{v:.2f}".rstrip("0").rstrip("."))
    start = x
    for ch in text:
        g = gs[cmap[ord(ch)]]
        g.draw(TransformPen(pen, (scale, 0, 0, -scale, x, baseline)))
        x += g.width * scale
    return pen.getCommands(), x - start


# Banner layout (viewport units): text cap height, tree height, gap, margin.
B_H, B_CAP, B_TREE_H, B_GAP, B_M = 60, 24, 56, 7, 3
TREE_CROP = (2, 10, 104, 82)


def banner_layout(text):
    path, w = line_path(text, B_M, B_H / 2 + B_CAP / 2 - 1, B_CAP)
    ts = B_TREE_H / TREE_CROP[3]
    tx = B_M + w + B_GAP
    width = tx + TREE_CROP[2] * ts + B_M
    return path, ts, tx, (B_H - B_TREE_H) / 2, round(width, 1)


def tree_xml(indent):
    paths = [f'<path android:strokeColor="{G}" android:strokeWidth="2" android:strokeLineCap="round" android:pathData="{ground}"/>',
             f'<path android:fillColor="{G}" android:pathData="{trunk}"/>']
    paths += [f'<path android:strokeColor="{G}" android:strokeWidth="4.5" android:strokeLineCap="round" android:pathData="{p}"/>' for p in branches]
    paths += [f'<path android:fillColor="{G}" android:pathData="{p}"/>' for p in canopy_parts]
    return "\n".join(indent + p for p in paths)


def banner_vector(text):
    path, ts, tx, ty, width = banner_layout(text)
    return f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{width}dp"
    android:height="{B_H}dp"
    android:viewportWidth="{width}"
    android:viewportHeight="{B_H}">
    <!-- "{text}" beside the oak, hunter green. Generated by tools/gen_oak.py; do not edit by hand. -->
    <path android:fillColor="{G}" android:pathData="{path}"/>
    <group android:translateX="{tx:.2f}" android:translateY="{ty:.2f}" android:scaleX="{ts:.4f}" android:scaleY="{ts:.4f}">
        <group android:translateX="{-TREE_CROP[0]}" android:translateY="{-TREE_CROP[1]}">
{tree_xml("            ")}
        </group>
    </group>
</vector>
'''


def banner_svg(text):
    path, ts, tx, ty, width = banner_layout(text)
    s = "".join(f'<path d="{p}" fill="none" stroke="{G}" stroke-width="4.5" stroke-linecap="round"/>' for p in branches)
    c = "".join(f'<path d="{p}" fill="{G}"/>' for p in canopy_parts)
    tree = (f'<path d="{ground}" stroke="{G}" stroke-width="2" stroke-linecap="round"/>'
            f'<path d="{trunk}" fill="{G}"/>{s}{c}')
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {width} {B_H}" width="{width*4}" height="{B_H*4}">'
            f'<path d="{path}" fill="{G}"/>'
            f'<g transform="translate({tx:.2f},{ty:.2f}) scale({ts:.4f}) translate({-TREE_CROP[0]},{-TREE_CROP[1]})">{tree}</g></svg>')


def vector(label=None, crop=False):
    # Widget art is cropped to the tree's bounds so it fills narrow tiles.
    vx, vy, vw, vh = (2, 10, 104, 82) if crop else (0, 0, 108, 108)
    paths = [f'<path android:strokeColor="{G}" android:strokeWidth="2" android:strokeLineCap="round" android:pathData="{ground}"/>',
             f'<path android:fillColor="{G}" android:pathData="{trunk}"/>']
    paths += [f'<path android:strokeColor="{G}" android:strokeWidth="4.5" android:strokeLineCap="round" android:pathData="{p}"/>' for p in branches]
    paths += [f'<path android:fillColor="{G}" android:pathData="{p}"/>' for p in canopy_parts]
    if label:
        paths.append(f'<path android:fillColor="#FFFFFF" android:pathData="{label}"/>')
    body = "\n".join("        " + p for p in paths)
    return f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="{vw}dp"
    android:height="{vh}dp"
    android:viewportWidth="{vw}"
    android:viewportHeight="{vh}">
    <!-- Spreading oak, hunter green. Generated by tools/gen_oak.py; do not edit by hand. -->
    <group android:translateX="{-vx}" android:translateY="{-vy}">
{body}
    </group>
</vector>
'''


def svg(label=None, crop=False):
    vx, vy, vw, vh = (2, 10, 104, 82) if crop else (0, 0, 108, 108)
    s = "".join(f'<path d="{p}" fill="none" stroke="{G}" stroke-width="4.5" stroke-linecap="round"/>' for p in branches)
    c = "".join(f'<path d="{p}" fill="{G}"/>' for p in canopy_parts)
    t = f'<path d="{label}" fill="#fff"/>' if label else ""
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{vx} {vy} {vw} {vh}" width="{vw*4}" height="{vh*4}">'
            f'<path d="{ground}" stroke="{G}" stroke-width="2" stroke-linecap="round"/>'
            f'<path d="{trunk}" fill="{G}"/>{s}{c}{t}</svg>')


if __name__ == "__main__":
    out = {
        "ic_oak": (None, False),
        "widget_open_wide": (text_path(["Open Gate"], 40, 70, 14), True),
        "widget_open_stacked": (text_path(["Open", "Gate"], 41, 56, 15), True),
        "widget_setup": (text_path(["Set up"], 40, 60, 15), True),
    }
    for name, (label, crop) in out.items():
        with open(f"res/drawable/{name}.xml", "w") as f:
            f.write(vector(label, crop))
    banners = {"widget_banner_open": "Open Gate", "widget_banner_setup": "Set up"}
    for name, text in banners.items():
        with open(f"res/drawable/{name}.xml", "w") as f:
            f.write(banner_vector(text))
    if "--svg" in sys.argv:
        os.makedirs("previews", exist_ok=True)
        for name, (label, crop) in out.items():
            with open(f"previews/{name}.svg", "w") as f:
                f.write(svg(label, crop))
        for name, text in banners.items():
            with open(f"previews/{name}.svg", "w") as f:
                f.write(banner_svg(text))
