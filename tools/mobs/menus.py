"""Fondo dibujado del menú /altares de RPGRoll-Mobs, dentro del pack del jar (namespace rpgroll_mobs).

Lo dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py) con una familia propia, «altar»:
piedra labrada de noche, velas y un círculo de runas alrededor de las nueve casillas del altar. Los demás menús de Mobs
siguen usando menus.pack.

Las casillas son las constantes de AltarsGUI: si cambias una aquí, cámbiala también allí (lo vigila AltarsGUITest).

Desde la raíz del repo:

    python -I tools/mobs/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import json
import math
import sys
from pathlib import Path

NS = 'rpgroll_mobs'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'mobs' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

ROWS = 6
LIST = [row * 9 + col for row in range(1, 5) for col in range(4)]
ALTAR = [row * 9 + col for row in range(1, 4) for col in range(5, 8)]
OFFERING = 42


def altar_family(m, mj):
    ink, mix, width = m.INK, m.mix, m.W
    stone, moss, rune, gold = (58, 66, 72), (74, 104, 72), (96, 214, 190), (214, 172, 84)

    class Altar(mj.Family):
        name = 'altar'
        base, light, dark, edge = stone, (98, 110, 116), (34, 40, 46), (12, 14, 18)
        slot_fill, slot_shadow, slot_light = (28, 33, 38), (12, 14, 18), (92, 104, 110)
        plate, plate_edge, accent = (172, 180, 178), (12, 14, 18), rune
        tile_face, tile_rim = (24, 28, 32), gold

        def fill(self, d, x0, y0, x1, y1):
            d.rectangle([x0, y0, x1, y1], fill=(36, 42, 48))
            for k, y in enumerate(range(y0, y1 + 1, 12)):
                for n, x in enumerate(range(x0 - (k % 2) * 11, x1 + 1, 22)):
                    xa, xb, yb = max(x, x0), min(x + 20, x1), min(y + 10, y1)
                    if xb <= xa or yb <= y:
                        continue
                    seed = (k * 5 + n * 11 + y0) % 13
                    tone = mix(stone, (44, 50, 56), (seed % 4) / 4)
                    d.rectangle([xa, y, xb, yb], fill=tone)
                    d.line([(xa, y), (xb, y)], fill=mix(tone, (255, 255, 255), 0.14))
                    d.line([(xa, yb), (xb, yb)], fill=mix(tone, ink, 0.35))
                    if seed in (2, 7, 11) and xb - xa > 12 and yb - y > 8:
                        for mx in range(8):
                            d.point((xa + 2 + mx + seed % 4, yb - (mx * seed) % 3), fill=moss)

        def pill(self, d, x1):
            slab = (30, 36, 40)
            d.rectangle([4, 4, x1, 15], fill=slab, outline=self.edge)
            d.line([(5, 5), (x1 - 1, 5)], fill=mix(slab, (255, 255, 255), 0.2))
            d.rectangle([5, 5, 6, 14], fill=rune)

        def candle(self, d, cx, base, tall):
            """Vela con su luz; `base` es el suelo."""
            px = d._image.load()
            for y in range(base - tall - 14, base + 4):
                for x in range(cx - 13, cx + 14):
                    t = 1 - math.hypot(x - cx, y - (base - tall - 2)) / 13
                    if t > 0 and 3 < x < width - 4:
                        px[x, y] = (*mix(px[x, y][:3], (255, 190, 96), 0.45 * (1 + int(t * 3)) / 3), 255)
            d.rectangle([cx - 2, base - tall, cx + 2, base], fill=(226, 212, 178), outline=ink)
            d.line([(cx - 1, base - tall + 1), (cx - 1, base - 1)], fill=(248, 240, 214))
            d.polygon([(cx - 1, base - tall - 2), (cx, base - tall - 6), (cx + 1, base - tall - 2)], fill=(255, 176, 64))
            d.point((cx, base - tall - 3), fill=(255, 240, 180))

        def banner(self, d, y0, y1):
            """Noche con luna, copas de árboles y piedras en pie."""
            for y in range(y0, y1 + 1):
                d.line([(4, y), (width - 5, y)], fill=mix((18, 24, 44), (44, 70, 78), (y - y0) / (y1 - y0)))
            for n in range(26):
                d.point((8 + (n * 37) % (width - 16), y0 + 1 + (n * 5) % 9), fill=(170, 190, 210))
            cx = width // 2
            d.ellipse([cx - 7, y0 + 1, cx + 7, y0 + 15], fill=(232, 236, 214))
            d.point([(cx - 3, y0 + 6), (cx + 2, y0 + 10), (cx + 3, y0 + 5)], fill=(196, 202, 180))
            for x in range(2, width - 2, 9):
                h = 5 + (x * 7) % 5
                if abs(x - cx) > 16:
                    d.polygon([(x, y1), (x + 5, y1 - h), (x + 10, y1)], fill=(16, 30, 32))
            for x, h in ((cx - 24, 10), (cx - 14, 7), (cx + 11, 7), (cx + 21, 10)):
                d.rectangle([x, y1 - h, x + 4, y1], fill=(70, 80, 88), outline=ink)
                d.point((x + 2, y1 - h + 3), fill=rune)
            d.rectangle([4, y0, width - 5, y1], outline=self.edge)

        def decorate(self, d, rows, content):
            """Losa del altar con su círculo de runas, y la rama que baja a la ofrenda."""
            cx, cy = m.center(24)
            ox, oy = m.center(OFFERING)
            d.rectangle([cx - 37, cy - 28, cx + 37, cy + 28], fill=(42, 49, 55), outline=ink)
            d.line([(cx, cy + 28), (cx, oy)], fill=rune)
            for step in range(120):
                a = math.tau * step / 120
                x, y = round(cx + 34 * math.cos(a)), round(cy + 34 * math.sin(a))
                if abs(y - cy) < 28:
                    d.point((x, y), fill=rune if step % 10 < 7 else mix(rune, ink, 0.5))
            for sx in (-1, 1):
                for sy in (-1, 1):
                    x, y = cx + sx * 34, cy + sy * 25
                    d.line([(x - 2, y), (x + 2, y)], fill=gold)
                    d.line([(x, y - 2), (x, y + 2)], fill=gold)

        def finish(self, d, rows, content, icons, sockets):
            top = 17 + rows * 18
            d.rectangle([4, top - 18, width - 5, top - 1], fill=(34, 40, 46), outline=self.edge)
            d.line([(5, top - 17), (width - 6, top - 17)], fill=self.light)
            for x, tall in ((98, 6), (107, 9), (151, 9), (160, 6)):
                self.candle(d, x, top - 3, tall)
            ox, oy = m.center(OFFERING)
            self.tile(d, ox, oy, rune)

    mj.FAMILIES['altar'] = Altar()


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8', newline='\n')


def main(maquinas, preview):
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image, ImageDraw
    altar_family(m, mj)
    mj.MENUS_JUGADOR['altares'] = ('altar', ROWS, LIST + ALTAR, {}, [OFFERING])
    image = mj.build_jugador('altares')
    assert image.size == (m.W, 114 + ROWS * 18), image.size
    texture = OUT / 'textures' / 'menus' / 'altares.png'
    texture.parent.mkdir(parents=True, exist_ok=True)
    image.save(texture)
    write_json(OUT / 'font' / 'menus' / 'altares.json', {'providers': [
        {'type': 'bitmap', 'file': f'{NS}:menus/altares.png', 'height': image.height, 'ascent': m.ASCENT,
         'chars': ['\ue000']},
        {'type': 'space', 'advances': {'\uf801': m.SHIFT_LEFT, '\uf802': m.SHIFT_BACK}},
    ]})
    for name, draw in (('invisible', None), ('previous', m.icon_back), ('next', m.icon_next)):
        item = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        if draw:
            draw(ImageDraw.Draw(item), 8, 8)
        path = OUT / 'textures' / 'item' / 'menus' / f'{name}.png'
        path.parent.mkdir(parents=True, exist_ok=True)
        item.save(path)
        write_json(OUT / 'models' / 'menus' / f'{name}.json',
                   {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/menus/{name}'}})
        write_json(OUT / 'items' / 'menus' / f'{name}.json',
                   {'model': {'type': 'minecraft:model', 'model': f'{NS}:menus/{name}'}})
    Path(preview).parent.mkdir(parents=True, exist_ok=True)
    image.resize((image.width * 4, image.height * 4), Image.NEAREST).save(preview)


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'mobs' / 'arte' / 'altares.png')
