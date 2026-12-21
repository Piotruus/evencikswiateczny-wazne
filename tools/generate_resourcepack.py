#!/usr/bin/env python3
"""
Generuje resource pack FirestarSniezynki (tekstury + modele 3D prezentow + sniezynka).
Uruchom z katalogu glownego repo:  python3 tools/generate_resourcepack.py
Wymaga: pip install pillow
Wynik: katalog resourcepack/ (ten sam, ktory Actions pakuje do zip).

Custom model data (zgodne z config.yml):
  4001            - sniezynka
  4101..4103      - prezenty poz. 1..3 (zamkniete)
  4111..4113      - prezenty poz. 1..3 (otwarte, uzywane w animacji)
"""
import json
import os
from PIL import Image

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "resourcepack")
NS = os.path.join(OUT, "assets", "firestar")
TEX = os.path.join(NS, "textures", "item")
MODELS = os.path.join(NS, "models", "item")
MC = os.path.join(OUT, "assets", "minecraft")


def mk(*parts):
    path = os.path.join(*parts)
    os.makedirs(path, exist_ok=True)
    return path


def rgba(c, a=255):
    return (c[0], c[1], c[2], a)


def shade(c, f):
    return rgba(tuple(max(0, min(255, int(v * f))) for v in c[:3]))


# ----------------------------------------------------------------- sniezynka
def make_snowflake():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    WHITE, ICE, TIP, OUTLINE = (255, 255, 255), (120, 205, 255), (60, 150, 240), (30, 80, 170)
    base = {}
    for k in range(1, 7):                        # ramiona osiowe
        base[(k, 0)] = WHITE if k < 3 else (TIP if k == 6 else ICE)
    for pt in [(4, 1), (5, 2)]:                  # galazki (V przy koncu ramienia)
        base[pt] = ICE
    for k in range(2, 5):                        # ramiona skosne (bez (1,1), zeby nie robic kulki)
        base[(k, k)] = ICE if k < 4 else TIP
    pts = {(0, 0): WHITE}
    for (x, y), col in base.items():
        for _ in range(4):                       # obrot o 90 stopni
            pts[(x, y)] = col
            x, y = -y, x
    for (x, y), col in list(pts.items()):        # odbicie lustrzane
        pts[(x, -y)] = col
    outline = {}
    for (x, y) in pts:
        for dx, dy in ((1, 1),):   # delikatny cien w prawo-dol
            n = (x + dx, y + dy)
            if n not in pts:
                outline[n] = OUTLINE
    for (x, y), col in {**outline, **pts}.items():
        px, py = x + 8, y + 8
        if 0 <= px < 16 and 0 <= py < 16:
            img.putpixel((px, py), rgba(col))
    return img


# ----------------------------------------------------------------- prezenty
TIERS = {
    1: dict(body=(60, 170, 70), ribbon=(245, 245, 245), bow=(210, 45, 45), candy=False, sparkle=False),
    2: dict(body=(40, 185, 190), ribbon=(240, 245, 250), bow=(225, 232, 240), candy=False, sparkle=True),
    3: dict(body=(235, 85, 165), ribbon=(255, 215, 90), bow=(255, 130, 195), candy=True, sparkle=False),
}
SPARKLES = [(3, 3), (11, 4), (4, 11), (12, 12), (2, 8), (13, 8), (8, 2), (9, 13)]


def body_texture(t, light=1.0, cross=False):
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = rgba(t["body"])
            if t["candy"] and ((x + y) // 3) % 2 == 0:
                c = rgba((245, 245, 245))
            if light != 1.0:
                c = shade(c, light)
            if x in (0, 15) or y in (0, 15):
                c = shade(t["body"], 0.65)
            rib_v = 6 <= x <= 9
            rib_h = cross and 6 <= y <= 9
            if rib_v or rib_h:
                c = shade(t["ribbon"], 0.85) if (x in (6, 9) and rib_v) or (y in (6, 9) and rib_h) else rgba(t["ribbon"])
            img.putpixel((x, y), c)
    if t["sparkle"]:
        for (x, y) in SPARKLES:
            if not (6 <= x <= 9):
                img.putpixel((x, y), rgba((255, 255, 255)))
    return img


def bow_texture(t):
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            c = rgba(t["bow"])
            if x in (0, 15) or y in (0, 15):
                c = shade(t["bow"], 0.7)
            elif (x + y) % 7 == 0:
                c = shade(t["bow"], 1.12)
            img.putpixel((x, y), c)
    return img


def inside_texture():
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5 / 10.6
            v = max(0.0, 1.0 - d)
            img.putpixel((x, y), (255, int(200 + 55 * v), int(70 + 150 * v), 255))
    return img


def face_set(side, up=None, down=None, side_uv=(0, 0, 16, 16), up_uv=(0, 0, 16, 16)):
    up = up or side
    down = down or side
    f = {}
    for name in ("north", "south", "east", "west"):
        f[name] = {"uv": list(side_uv), "texture": "#" + side}
    f["up"] = {"uv": list(up_uv), "texture": "#" + up}
    f["down"] = {"uv": list(up_uv), "texture": "#" + down}
    return f


DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
    "head": {"rotation": [0, 0, 0], "translation": [0, 14, 0], "scale": [1, 1, 1]},
}


def present_model(n, open_):
    def tex(name):
        return "firestar:item/presents/p%d_%s" % (n, name)

    textures = {"box": tex("box"), "lid": tex("lid"), "top": tex("top"), "bow": tex("bow"),
                "particle": tex("box")}
    lid_y0 = 17 if open_ else 10
    lid_y1 = lid_y0 + 3
    bow_y0 = lid_y1
    rot = {"angle": 22.5, "axis": "y", "origin": [8, lid_y0, 8]} if open_ else None

    def el(frm, to, faces, rotated=False):
        e = {"from": frm, "to": to, "faces": faces}
        if rotated and rot:
            e["rotation"] = rot
        return e

    elements = []
    if open_:
        textures["inside"] = "firestar:item/presents/inside"
        elements.append(el([2, 0, 2], [14, 10, 14],
                           face_set("box", up="inside", side_uv=(2, 3, 14, 13), up_uv=(2, 2, 14, 14))))
    else:
        elements.append(el([2, 0, 2], [14, 10, 14],
                           face_set("box", side_uv=(2, 3, 14, 13), up_uv=(2, 2, 14, 14))))
    elements.append(el([1, lid_y0, 1], [15, lid_y1, 15],
                       face_set("lid", up="top", side_uv=(1, 0, 15, 3), up_uv=(1, 1, 15, 15)), True))
    bow_uv = (4, 4, 12, 12)
    elements.append(el([3, bow_y0, 7], [8, bow_y0 + 3, 9], face_set("bow", side_uv=bow_uv, up_uv=bow_uv), True))
    elements.append(el([8, bow_y0, 7], [13, bow_y0 + 3, 9], face_set("bow", side_uv=bow_uv, up_uv=bow_uv), True))
    elements.append(el([7, bow_y0, 6], [9, bow_y0 + 2, 10], face_set("bow", side_uv=bow_uv, up_uv=bow_uv), True))
    return {"parent": "minecraft:block/block", "textures": textures, "elements": elements, "display": DISPLAY}


def write_json(path, data):
    with open(path, "w", encoding="utf-8") as f:
        json.dump(data, f, indent=2)


def main():
    pres_dir = mk(TEX, "presents")
    mk(MODELS)
    mk(MC, "items")
    mk(MC, "models", "item")

    snow = make_snowflake()
    snow.save(os.path.join(TEX, "snowflake.png"))
    write_json(os.path.join(MODELS, "snowflake.json"),
               {"parent": "minecraft:item/generated", "textures": {"layer0": "firestar:item/snowflake"}})

    inside_texture().save(os.path.join(pres_dir, "inside.png"))
    entries = [(4001, "firestar:item/snowflake")]
    legacy = [{"predicate": {"custom_model_data": 4001}, "model": "firestar:item/snowflake"}]
    for n, t in TIERS.items():
        body_texture(t).save(os.path.join(pres_dir, "p%d_box.png" % n))
        body_texture(t, light=1.1).save(os.path.join(pres_dir, "p%d_lid.png" % n))
        body_texture(t, light=1.1, cross=True).save(os.path.join(pres_dir, "p%d_top.png" % n))
        bow_texture(t).save(os.path.join(pres_dir, "p%d_bow.png" % n))
        write_json(os.path.join(MODELS, "present_%d.json" % n), present_model(n, False))
        write_json(os.path.join(MODELS, "present_%d_open.json" % n), present_model(n, True))
        entries.append((4100 + n, "firestar:item/present_%d" % n))
        entries.append((4110 + n, "firestar:item/present_%d_open" % n))
    entries.sort()
    for cmd, model in entries[1:]:
        legacy.append({"predicate": {"custom_model_data": cmd}, "model": model})

    # Minecraft 1.21.4+ (items/<material>.json)
    write_json(os.path.join(MC, "items", "paper.json"), {
        "model": {
            "type": "minecraft:range_dispatch",
            "property": "minecraft:custom_model_data",
            "index": 0,
            "fallback": {"type": "minecraft:model", "model": "minecraft:item/paper"},
            "entries": [{"threshold": cmd, "model": {"type": "minecraft:model", "model": model}}
                        for cmd, model in entries],
        }
    })
    # Starsze wersje (override w models/item/paper.json)
    write_json(os.path.join(MC, "models", "item", "paper.json"), {
        "parent": "minecraft:item/generated",
        "textures": {"layer0": "minecraft:item/paper"},
        "overrides": legacy,
    })

    write_json(os.path.join(OUT, "pack.mcmeta"), {
        "pack": {
            "pack_format": 46,
            "supported_formats": {"min_inclusive": 34, "max_inclusive": 999},
            "description": "§bFIRESTAR §fŚnieżynki & Prezenty"
        }
    })
    snow.resize((64, 64), Image.NEAREST).save(os.path.join(OUT, "pack.png"))
    print("Gotowe: " + os.path.abspath(OUT))


if __name__ == "__main__":
    main()
