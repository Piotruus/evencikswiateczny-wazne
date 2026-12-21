#!/usr/bin/env python3
"""
Generuje osobna paczke eventowa (wbudowana w plugin): piernik, skrzynie (Santa/Slodyczy),
modele mobow (elf, renifer, balwanek). Namespace: firestarevent (nie koliduje z paczka serwera).
Uzycie: python3 tools/generate_event_pack.py <katalog_z_obrazkami> [plik_wyjsciowy.zip]
"""
import json, os, random, sys, zipfile, io
import numpy as np
from PIL import Image

SRC = sys.argv[1] if len(sys.argv) > 1 else "."
OUT = sys.argv[2] if len(sys.argv) > 2 else os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources", "event-pack.zip")
NS = "firestarevent"
files = {}   # sciezka w zip -> bytes


def png(img):
    b = io.BytesIO(); img.save(b, "PNG"); return b.getvalue()


def js(d):
    return json.dumps(d, indent=1, ensure_ascii=False).encode("utf-8")


def add_item(name, model_path):
    files[f"assets/{NS}/items/{name}.json"] = js({"model": {"type": "minecraft:model", "model": f"{NS}:{model_path}"}})


# ---------------------------------------------------------------- piernik
def make_piernik(path):
    im = Image.open(path).convert("RGBA")
    a = np.array(im)
    white = (a[:, :, :3] > 232).all(axis=2)
    a[:, :, 3] = np.where(white, 0, 255)
    im = Image.fromarray(a)
    bbox = im.getbbox()
    im = im.crop(bbox)
    s = max(im.size)
    sq = Image.new("RGBA", (s, s), (0, 0, 0, 0))
    sq.paste(im, ((s - im.size[0]) // 2, (s - im.size[1]) // 2))
    small = sq.resize((32, 32), Image.BOX)
    arr = np.array(small)
    arr[:, :, 3] = np.where(arr[:, :, 3] > 110, 255, 0)
    return Image.fromarray(arr)


piernik = make_piernik(os.path.join(SRC, "Piernikowy_Ludzik_w_Stylu_Minecraft.png"))
files[f"assets/{NS}/textures/item/piernik.png"] = png(piernik)
files[f"assets/{NS}/models/item/piernik.json"] = js({"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/piernik"}})
add_item("piernik", "item/piernik")

# ---------------------------------------------------------------- skrzynie
def crop(im, box, size=None, key_black=False):
    c = im.crop(box).convert("RGBA")
    if key_black:
        a = np.array(c)
        dark = a[:, :, :3].astype(int).sum(axis=2) < 35
        a[:, :, 3] = np.where(dark, 0, 255)
        c = Image.fromarray(a)
    if size:
        c = c.resize(size, Image.LANCZOS)
    return c


def stack(top, bottom):
    w = max(top.width, bottom.width)
    top = top.resize((w, int(top.height * w / top.width)), Image.LANCZOS)
    bottom = bottom.resize((w, int(bottom.height * w / bottom.width)), Image.LANCZOS)
    out = Image.new("RGBA", (w, top.height + bottom.height))
    out.paste(top, (0, 0)); out.paste(bottom, (0, top.height))
    return out


DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.62, 0.62, 0.62]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.3, 0.3, 0.3]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.35, 0.35, 0.35]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 2, 0], "scale": [0.4, 0.4, 0.4]},
    "head": {"rotation": [0, 0, 0], "translation": [0, 14, 0], "scale": [1, 1, 1]},
}


def chest_model(name, texmap, frm, to):
    tex = {k: f"{NS}:item/{name}_{k}" for k in texmap}
    tex["particle"] = tex["front"]
    faces = {"south": "front", "north": "back", "west": "left", "east": "right", "up": "top", "down": "bottom"}
    return {"textures": tex, "elements": [{"from": frm, "to": to, "faces": {f: {"uv": [0, 0, 16, 16], "texture": "#" + t} for f, t in faces.items()}}], "display": DISPLAY}


# Santa
S = Image.open(os.path.join(SRC, "Świąteczna_skrzynia_Santa_w_voxel_artcie.png")).convert("RGBA")
lid_front = crop(S, (530, 504, 1011, 674))
body_front = crop(S, (531, 677, 1016, 916))
front = stack(lid_front, body_front).resize((256, 214), Image.LANCZOS)
side_l = crop(S, (195, 678, 373, 915)).resize((160, 214), Image.LANCZOS)
side_r = crop(S, (1181, 678, 1337, 915)).resize((160, 214), Image.LANCZOS)
top = crop(S, (195, 504, 512, 666)).resize((256, 160), Image.LANCZOS)
santa = {"front": front, "back": front, "left": side_l, "right": side_r, "top": top, "bottom": top}
for k, v in santa.items():
    files[f"assets/{NS}/textures/item/chest_santa_{k}.png"] = png(v)
files[f"assets/{NS}/models/item/chest_santa.json"] = js(chest_model("chest_santa", santa, [0, 0, 3], [16, 13, 13]))
add_item("chest_santa", "item/chest_santa")

# Slodycze
C = Image.open(os.path.join(SRC, "Cukierkowa_skrzynia_i_atlas_tekstur.png")).convert("RGB")
front = crop(C, (403, 544, 1132, 901), (256, 125), True)
side_l = crop(C, (28, 617, 401, 992), (128, 128), True)
side_r = crop(C, (1134, 618, 1508, 992), (128, 128), True)
random.seed(7)
top = Image.new("RGBA", (128, 64), (250, 240, 248, 255))
px = top.load()
for x in range(128):
    for y in range(64):
        if x < 2 or x > 125 or y < 2 or y > 61:
            px[x, y] = (230, 170, 30, 255)
cols = [(255, 90, 160), (80, 190, 255), (255, 170, 60), (120, 220, 120), (190, 110, 255)]
for _ in range(28):
    x, y = random.randint(6, 118), random.randint(6, 56)
    c = random.choice(cols)
    for dx in range(4):
        for dy in range(2):
            px[x + dx, y + dy] = c
bottom = Image.new("RGBA", (16, 16), (110, 20, 100, 255))
candy = {"front": front, "back": front, "left": side_l, "right": side_r, "top": top, "bottom": bottom}
for k, v in candy.items():
    files[f"assets/{NS}/textures/item/chest_candy_{k}.png"] = png(v)
files[f"assets/{NS}/models/item/chest_candy.json"] = js(chest_model("chest_candy", candy, [0, 0, 4], [16, 8, 12]))
add_item("chest_candy", "item/chest_candy")

# ---------------------------------------------------------------- moby (paleta kolorow)
class Pal:
    def __init__(self): self.cols = []
    def idx(self, c):
        c = tuple(c)
        if c not in self.cols: self.cols.append(c)
        return self.cols.index(c)

def hexc(h):
    h = h.lstrip("#"); return tuple(int(h[i:i+2], 16) for i in (0, 2, 4))

C_ = {k: hexc(v) for k, v in dict(
    green="2f9e44", dgreen="1f6f2e", gold="e9b82c", skin="f1c39b", pink="e59a96", hair="7a4a28", white="f4f4f4",
    black="161616", brown="8b5a2b", dbrown="5e3b1c", tan="d2b48c", red="d62828", dred="9b1c1c", orange="f77f00",
    grey="cfd8dc", hoof="2b2b2b", snow="f1f7fa", snow2="dbe6ec", stick="6b4423", bell="ffd166").items()}


class Model:
    def __init__(self, pal): self.pal = pal; self.el = []
    def box(self, x1, y1, z1, x2, y2, z2, color):
        i = self.pal.idx(C_[color]); cx, cy = i % 16, i // 16
        f = {n: {"uv": [cx, cy, cx + 1, cy + 1], "texture": "#p"} for n in ("north", "south", "east", "west", "up", "down")}
        self.el.append({"from": [x1, y1, z1], "to": [x2, y2, z2], "faces": f})
    def json(self, name):
        return {"textures": {"p": f"{NS}:item/palette", "particle": f"{NS}:item/palette"}, "elements": self.el,
                "display": {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
                            "gui": {"rotation": [20, 200, 0], "translation": [0, -2, 0], "scale": [0.35, 0.35, 0.35]}}}

pal = Pal()

# ELF (twarz patrzy w +z / south)
m = Model(pal)
for dx in (5, 8.6):
    m.box(dx, 0, 5.5, dx + 2.4, 2, 10.5, "gold")          # buty
    m.box(dx + .1, 2, 6.5, dx + 2.3, 8, 9.5, "green")     # nogi
m.box(4.5, 8, 6, 11.5, 16, 10, "green")                   # tulow
m.box(4.4, 11, 5.9, 11.6, 12.6, 10.1, "dbrown")           # pas
m.box(7.2, 11, 10.1, 8.8, 12.6, 10.4, "gold")             # klamra
m.box(4.6, 8, 5.9, 11.4, 8.8, 10.1, "gold")               # dol szat
m.box(2.4, 9.5, 6.5, 4.5, 15.5, 9.5, "green"); m.box(11.5, 9.5, 6.5, 13.6, 15.5, 9.5, "green")
m.box(2.4, 8.2, 6.7, 4.4, 9.5, 9.3, "skin"); m.box(11.6, 8.2, 6.7, 13.6, 9.5, 9.3, "skin")
m.box(4, 16, 5, 12, 24, 11, "skin")                       # glowa
m.box(3.8, 19.5, 4.8, 12.2, 24.4, 6.6, "hair")            # wlosy z tylu
m.box(3.8, 20, 6.4, 4.4, 24, 10.8, "hair"); m.box(11.6, 20, 6.4, 12.2, 24, 10.8, "hair")
m.box(5.5, 20, 11.02, 6.9, 21.6, 11.2, "black"); m.box(9.1, 20, 11.02, 10.5, 21.6, 11.2, "black")
m.box(7.3, 18.2, 11, 8.7, 19.6, 12.3, "pink")
m.box(7, 17, 11.02, 9, 17.6, 11.2, "dred")                # usta
m.box(2.4, 20, 7, 4, 22.4, 9, "skin"); m.box(12, 20, 7, 13.6, 22.4, 9, "skin")   # uszy
m.box(3.6, 23.4, 4.6, 12.4, 25.2, 11.4, "white")          # futerko czapki
m.box(4.4, 25.2, 5.4, 11.6, 28.4, 10.6, "green")
m.box(5.4, 28.4, 6.4, 10.6, 31.4, 9.6, "green")
m.box(6.4, 31.4, 7.2, 9.6, 33.4, 9, "green")
m.box(9.4, 32.2, 7.4, 11.2, 34, 9.2, "bell")
files[f"assets/{NS}/models/item/mob_elf.json"] = js(m.json("elf")); add_item("mob_elf", "item/mob_elf")

# RENIFER
m = Model(pal)
for lx in (4.3, 9.9):
    for lz in (2.6, 11):
        m.box(lx, 1.6, lz, lx + 1.8, 9, lz + 2.2, "dbrown")
        m.box(lx - .1, 0, lz - .1, lx + 1.9, 1.6, lz + 2.3, "hoof")
m.box(4, 9, 2, 12, 17, 14.5, "brown")                     # tulow
m.box(3.9, 16.8, 3, 12.1, 18, 13.5, "red")                # kocyk
m.box(5, 18, 5, 11, 20.5, 10.5, "green"); m.box(5, 19, 4.8, 11, 19.8, 10.7, "gold")
m.box(6, 13, 14.4, 10, 17.5, 16, "white")                 # biala kryza
m.box(5.5, 15.5, 12.5, 10.5, 22, 15.5, "brown")           # szyja
m.box(5, 20, 14, 11, 26, 20, "brown")                     # glowa
m.box(6, 20.4, 19.9, 10, 23.4, 23.4, "tan")               # pysk
m.box(7.1, 21.2, 23.3, 8.9, 23, 24.7, "red")              # czerwony nos
m.box(5.9, 24, 19.9, 7.1, 25.2, 20.1, "dred"); m.box(8.9, 24, 19.9, 10.1, 25.2, 20.1, "dred")
m.box(3.6, 24.6, 15, 5, 26, 17, "brown"); m.box(11, 24.6, 15, 12.4, 26, 17, "brown")      # uszy
for sx in (5.6, 9.6):                                     # rogi
    m.box(sx, 26, 15.4, sx + .9, 32, 16.3, "tan")
    m.box(sx - 1.6 if sx < 8 else sx + .9, 29, 15.4, sx if sx < 8 else sx + 2.5, 29.9, 16.3, "tan")
    m.box(sx - 2.4 if sx < 8 else sx + .9, 31.2, 15.4, sx - .8 if sx < 8 else sx + 3.3, 32.1, 16.3, "tan")
m.box(7.2, 5, 1.4, 8.8, 9, 2.2, "white")                  # ogon
files[f"assets/{NS}/models/item/mob_reindeer.json"] = js(m.json("reindeer")); add_item("mob_reindeer", "item/mob_reindeer")

# BALWANEK
m = Model(pal)
m.box(3, 0, 3, 13, 10, 13, "snow")
m.box(4, 10, 4, 12, 17, 12, "snow2")
m.box(4.5, 17, 4.5, 11.5, 24, 11.5, "snow")
m.box(3.5, 24, 3.5, 12.5, 25, 12.5, "black")              # rondo
m.box(4.7, 25, 4.7, 11.3, 31, 11.3, "black")
m.box(4.6, 25.1, 4.6, 11.4, 26.9, 11.4, "red")
m.box(9.8, 26.2, 10.7, 11.6, 27.6, 11.5, "green")
m.box(5.6, 20.4, 11.52, 7, 21.8, 11.7, "black"); m.box(9, 20.4, 11.52, 10.4, 21.8, 11.7, "black")
m.box(7.2, 19, 11.5, 8.8, 20.2, 14.3, "orange")           # marchewka
for mx in (5.9, 7, 8.9, 10):
    m.box(mx, 17.8, 11.52, mx + .8, 18.6, 11.7, "black")
m.box(3.8, 15.6, 3.8, 12.2, 17.8, 12.2, "red")            # szalik
m.box(9.4, 9.5, 11.9, 11.6, 16, 12.9, "red")
for by in (12.5, 14.8, 5.2):
    m.box(7.3, by, 12.02 if by > 10 else 13.02, 8.7, by + 1.4, 12.2 if by > 10 else 13.2, "black")
m.box(.6, 13, 7.5, 4, 14, 8.5, "stick"); m.box(12, 13, 7.5, 15.4, 14, 8.5, "stick")
m.box(.6, 14, 7.5, 1.5, 15.6, 8.5, "stick"); m.box(14.5, 14, 7.5, 15.4, 15.6, 8.5, "stick")
files[f"assets/{NS}/models/item/mob_snowman.json"] = js(m.json("snowman")); add_item("mob_snowman", "item/mob_snowman")

# paleta
assert len(pal.cols) <= 256
pimg = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
for i, c in enumerate(pal.cols):
    cx, cy = (i % 16) * 2, (i // 16) * 2
    for dx in range(2):
        for dy in range(2):
            pimg.putpixel((cx + dx, cy + dy), (*c, 255))
files[f"assets/{NS}/textures/item/palette.png"] = png(pimg)

files["pack.mcmeta"] = js({"pack": {"pack_format": 46, "supported_formats": {"min_inclusive": 46, "max_inclusive": 999},
                                      "description": "\u00a7bFIRESTAR \u00a7fEvent \u015awi\u0105teczny"}})
files["pack.png"] = png(piernik.resize((64, 64), Image.NEAREST))

os.makedirs(os.path.dirname(os.path.abspath(OUT)), exist_ok=True)
with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED) as z:
    for p, data in sorted(files.items()):
        z.writestr(p, data)
print("OK", OUT, len(files), "plikow,", len(pal.cols), "kolorow")
