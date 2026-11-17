"""Génère les icônes OptiTry à partir du logo fourni (carré bleu marine + pictogramme blanc)."""
import sys
from pathlib import Path
from PIL import Image, ImageDraw

SRC = Path(sys.argv[1])
RES = Path(sys.argv[2])
NAVY = (0x02, 0x17, 0x69)

logo = Image.open(SRC).convert("RGB")
W = logo.width

# Pictogramme : blanc -> opaque, marine -> transparent (anticrénelage conservé).
gray = logo.convert("L")
# Marge au-dessus de la luminance du marine (~26) : le bruit de l'image ne doit pas compter.
navy_l = 70
alpha = gray.point(lambda v: 0 if v <= navy_l else min(255, int((v - navy_l) * 255 / (255 - navy_l))))
# Les coins noirs hors du carré arrondi ont une luminance < marine : déjà transparents.
glyph = Image.new("RGBA", logo.size, (255, 255, 255, 0))
glyph.putalpha(alpha)
glyph = glyph.crop(glyph.getbbox())
print("pictogramme", glyph.size)


def fit(img, box):
    r = box / max(img.size)
    return img.resize((max(1, round(img.width * r)), max(1, round(img.height * r))), Image.LANCZOS)


def centered(canvas_px, content, bg=None):
    c = Image.new("RGBA", (canvas_px, canvas_px), bg or (0, 0, 0, 0))
    c.alpha_composite(content, ((canvas_px - content.width) // 2, (canvas_px - content.height) // 2))
    return c


def rounded_logo(px, radius_ratio=0.22, circle=False):
    bg = Image.new("RGBA", (px, px), NAVY + (255,))
    bg.alpha_composite(fit(glyph, round(px * (0.56 if circle else 0.62))),
                       ((px - fit(glyph, round(px * (0.56 if circle else 0.62))).width) // 2,
                        (px - fit(glyph, round(px * (0.56 if circle else 0.62))).height) // 2))
    mask = Image.new("L", (px * 4, px * 4), 0)
    d = ImageDraw.Draw(mask)
    if circle:
        d.ellipse((0, 0, px * 4 - 1, px * 4 - 1), fill=255)
    else:
        d.rounded_rectangle((0, 0, px * 4 - 1, px * 4 - 1), radius=round(px * 4 * radius_ratio), fill=255)
    bg.putalpha(mask.resize((px, px), Image.LANCZOS))
    return bg


densities = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
for name, k in densities.items():
    folder = RES / f"mipmap-{name}"
    folder.mkdir(exist_ok=True)
    # Icône adaptative : calque 108 dp, pictogramme de 48 dp (reste visible même sous un masque rond).
    fg = centered(round(108 * k), fit(glyph, round(48 * k)))
    fg.save(folder / "ic_launcher_foreground.png")
    # Icônes classiques (48 dp), utilisées seulement par les lanceurs sans icône adaptative.
    rounded_logo(round(48 * k)).save(folder / "ic_launcher.webp", "WEBP", lossless=True)
    rounded_logo(round(48 * k), circle=True).save(folder / "ic_launcher_round.webp", "WEBP", lossless=True)

nodpi = RES / "drawable-nodpi"
nodpi.mkdir(exist_ok=True)
centered(512, fit(glyph, 512)).save(nodpi / "optitry_glyph.png")
rounded_logo(512).save(nodpi / "optitry_logo.png")
print("ok")
