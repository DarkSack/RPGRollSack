"""Fondos dibujados de los menús de RPGRoll-Traders, dentro del pack del jar (namespace rpgroll_traders).

Los dibuja el generador de Sackito (sackito-network/infra/maquinas/menus_jugador.py), como los de RPGRoll-Utilities, con
una familia propia, «caravana»: tablones oscuros, lona turquesa con flecos, herrajes de latón y, en los menús con la
primera fila libre, un campamento al atardecer. `menus.pack: auto` los usa en cualquier servidor con SackResourcePack.

Formato: una fuente por menú (font/menus/<id>.json) con el glifo U+E000 y dos espacios (U+F801 lleva el dibujo al borde
del menú, U+F802 devuelve el cursor al título), el ítem invisible items/menus/invisible.json para los botones pintados y
los botones que no siempre salen: las flechas de página (previous, next), el tablero de la tienda (board) y aceptar,
entregar y abandonar un encargo (accept, deliver, abandon), hablar con un comerciante (talk) y usar un cupón (coupon).

Por menú: contenido (huecos; el ítem real va encima), iconos (placa con su dibujo; en Java el ítem pasa a «invisible» con
skin.button y conserva nombre y lore) y huecos (placa sin icono; el ítem se ve: cambia o no siempre sale). Los ids y las
casillas son los de las clases *Menu del paquete gui (cada una con su ID): si cambias uno aquí, cámbialo también allí.

Desde la raíz del repo:

    python -I tools/traders/menus.py [ruta a sackito-network/infra/maquinas] [vista previa .png]
"""
import json
import sys
from pathlib import Path

NS = 'rpgroll_traders'
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / 'traders' / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / NS

# id: (familia, filas, contenido, {casilla: icono}, huecos), como MENUS_JUGADOR.
MENUS = {
    'shop': ('caravana', 6, list(range(45)), {49: 'cerrar'}, [45, 53]),
    'confirm': ('caravana', 3, [], {10: 'uno', 11: 'ocho', 12: 'sesenta_y_cuatro', 13: 'todo', 15: 'si', 16: 'volver',
                                    24: 'comparar'}, [4]),
    'hub': ('caravana', 3, [], {10: 'buzon', 12: 'reputacion', 14: 'contratos', 16: 'historial', 20: 'catalogo',
                                24: 'desbloqueados'}, []),
    'mailbox': ('caravana', 6, list(range(45)), {45: 'volver', 49: 'recuperar'}, []),
    'history': ('caravana', 6, list(range(45)), {49: 'volver'}, []),
    'catalog': ('caravana', 6, list(range(45)), {49: 'volver'}, [45, 53]),
    'offers': ('caravana', 6, list(range(45)), {49: 'volver'}, [45, 53]),
    'compare': ('caravana', 6, list(range(45)), {49: 'volver'}, [45, 53]),
    'unlocked': ('caravana', 6, list(range(45)), {49: 'volver'}, [45, 53]),
    'talk': ('caravana', 3, list(range(10, 17)), {22: 'volver'}, [4]),
    'reputation': ('caravana', 6, list(range(45)), {49: 'volver'}, [45, 53]),
    'board': ('caravana', 6, [*range(10, 17), *range(19, 26), 31], {47: 'contratos', 49: 'volver', 51: 'sortear'}, []),
    'contracts': ('caravana', 3, list(range(10, 17)), {22: 'volver'}, []),
    'contract': ('caravana', 3, [], {15: 'volver'}, [4, 11, 13]),
    'admin': ('caravana', 6, list(range(45)), {47: 'nuevo', 49: 'volver', 51: 'monitor'}, [45, 53]),
    'monitor': ('caravana', 6, list(range(45)), {47: 'dinero', 49: 'volver'}, [45, 53]),
    'admin_trader': ('caravana', 3, [], {10: 'nombre', 11: 'faccion', 12: 'contratos', 13: 'intercambios', 14: 'poner',
                                         15: 'reponer', 22: 'volver'}, [4, 16]),
    'admin_trades': ('caravana', 6, list(range(45)), {47: 'anadir', 49: 'volver', 51: 'nuevo'}, [45, 53]),
    'admin_trade': ('caravana', 6, [*range(10, 13), *range(14, 17)], {28: 'dinero', 30: 'usos', 32: 'sentido',
                                                                     34: 'quitar', 49: 'volver'}, [4]),
    'stall': ('caravana', 6, list(range(36)), {49: 'cerrar'}, []),
    'stall_buy': ('caravana', 3, [], {10: 'uno', 11: 'ocho', 12: 'sesenta_y_cuatro', 15: 'si', 16: 'volver'}, [4]),
    'stall_owner': ('caravana', 6, list(range(36)), {47: 'escaparate', 49: 'cerrar', 51: 'recoger'}, []),
    # El inventario del barril del cofre comercial: el dibujo va en su título.
    'stall_chest': ('caravana', 3, list(range(27)), {}, []),
}


def caravan(m, mj):
    """La familia y sus iconos. Va en una función porque hereda del generador, que se importa por ruta."""
    ink, white, mix, width = m.INK, m.WHITE, m.mix, m.W
    teal, teal_dark, teal_light = (34, 122, 122), (20, 82, 88), (74, 176, 168)
    brass, cream = (222, 172, 74), (244, 230, 194)

    class Caravana(mj.Family):
        name = 'caravana'
        base, light, dark, edge = (98, 66, 46), (148, 104, 72), (62, 40, 30), (34, 22, 20)
        slot_fill, slot_shadow, slot_light = (54, 37, 32), (30, 20, 20), (136, 96, 66)
        plate, plate_edge, accent = cream, (34, 22, 20), teal
        tile_face, tile_rim = (44, 32, 34), brass

        def fill(self, d, x0, y0, x1, y1):
            # Tablones a lo ancho con vetas, juntas y clavos.
            for y in range(y0, y1 + 1):
                k = (y - y0) // 9
                d.line([(x0, y), (x1, y)], fill=self.base if k % 2 == 0 else (90, 60, 42))
                if (y - y0) % 9 == 0:
                    d.line([(x0, y), (x1, y)], fill=self.dark)
            for k, y in enumerate(range(y0, y1 - 8, 9)):
                for x in range(x0 + 20 + (k * 37) % 60, x1 - 2, 72):
                    d.line([(x, y), (x, y + 8)], fill=self.dark)
                    for nx in (x - 3, x + 3):
                        d.point((nx, y + 4), fill=mix(brass, ink, 0.35))
                xa = x0 + (k * 53) % 110
                d.line([(xa, y + 5), (min(x1, xa + 22), y + 5)], fill=mix(self.base, self.dark, 0.35))

        def frame_border(self, d, h):
            super().frame_border(d, h)
            for x, y, sx, sy in [(2, 2, 1, 1), (width - 3, 2, -1, 1), (2, h - 3, 1, -1), (width - 3, h - 3, -1, -1)]:
                # Escuadra de latón.
                d.line([(x, y), (x + 9 * sx, y)], fill=brass)
                d.line([(x, y), (x, y + 9 * sy)], fill=brass)
                d.line([(x + sx, y + sy), (x + 7 * sx, y + sy)], fill=mix(brass, ink, 0.4))
                d.line([(x + sx, y + sy), (x + sx, y + 7 * sy)], fill=mix(brass, ink, 0.4))

        def banner(self, d, y0, y1):
            """Campamento al atardecer: dunas, dos tiendas, un carromato y una hoguera."""
            x0, x1 = 4, width - 5
            for y in range(y0, y1 + 1):
                d.line([(x0, y), (x1, y)], fill=mix((70, 52, 104), (246, 152, 92), (y - y0) / (y1 - y0)))
            for sx, sy in [(12, 3), (34, 2), (70, 4), (104, 2), (140, 3), (162, 5)]:
                d.point((x0 + sx, y0 + sy), fill=cream)
            d.ellipse([112, y0 + 4, 122, y0 + 14], fill=(255, 224, 150))
            ground = y1 - 3
            d.polygon([(x0, ground), (30, ground - 5), (64, ground), (x0, y1)], fill=(150, 92, 76))
            d.polygon([(90, ground), (132, ground - 6), (x1, ground), (x1, y1)], fill=(150, 92, 76))
            d.rectangle([x0, ground, x1, y1], fill=(188, 126, 84))
            for cx, color in ((20, teal), (54, (176, 62, 58))):  # tiendas a rayas
                d.polygon([(cx, y0 + 3), (cx - 11, ground + 1), (cx + 11, ground + 1)], fill=color, outline=ink)
                d.polygon([(cx, y0 + 4), (cx - 5, ground), (cx - 1, ground)], fill=cream)
                d.polygon([(cx, y0 + 6), (cx + 3, ground), (cx + 6, ground)], fill=mix(color, ink, 0.5))
                d.line([(cx, y0 + 1), (cx, y0 + 3)], fill=brass)
            # Carromato con toldo.
            d.rectangle([130, ground - 5, 156, ground - 1], fill=(124, 78, 46), outline=ink)
            d.pieslice([130, y0 + 1, 156, ground + 4], 180, 360, fill=cream, outline=ink)
            for rx in (136, 143, 150):
                d.line([(rx, y0 + 3), (rx, ground - 6)], fill=teal)
            for wx in (135, 151):
                d.ellipse([wx - 3, ground - 3, wx + 3, y1 - 1], fill=(82, 52, 34), outline=ink)
                d.point((wx, ground), fill=brass)
            d.polygon([(164, ground + 1), (167, ground - 7), (170, ground + 1)], fill=(246, 132, 48))
            d.polygon([(165, ground + 1), (167, ground - 3), (169, ground + 1)], fill=(255, 226, 120))
            d.rectangle([x0, y0, x1, y1], outline=self.edge)

        def awning(self, d, y, depth):
            """Lona turquesa y crema con ondas, bajo la placa del título."""
            for i, x in enumerate(range(4, width - 4, 12)):
                color, shade = (teal, teal_dark) if i % 2 == 0 else (cream, (204, 184, 144))
                x1 = min(x + 11, width - 5)
                d.rectangle([x, y, x1, y + depth - 3], fill=color)
                d.pieslice([x, y + depth - 8, x1, y + depth], 0, 180, fill=color, outline=shade)
                d.line([(x, y), (x1, y)], fill=mix(color, white, 0.35))

        def finish(self, d, rows, content, icons, sockets):
            used = set(content) | set(icons) | set(sockets)
            if rows != 6:
                return
            # Menús grandes: la fila de abajo es el mostrador, con la lona y farolillos entre los botones.
            top = 17 + 5 * 18
            for col in range(9):
                slot = 45 + col
                x = 7 + col * 18
                if slot in used:
                    continue
                d.rectangle([x, top + 1, x + 17, top + 3], fill=teal if col % 2 else cream)
                d.pieslice([x, top - 2, x + 17, top + 8], 0, 180, fill=teal if col % 2 else cream,
                           outline=teal_dark if col % 2 else (204, 184, 144))
                if col in (2, 6):
                    cx = x + 9
                    d.line([(cx, top + 8), (cx, top + 10)], fill=brass)
                    d.rectangle([cx - 3, top + 10, cx + 3, top + 16], fill=(255, 214, 110), outline=ink)
                    d.line([(cx - 3, top + 10), (cx + 3, top + 10)], fill=brass)
                    d.point((cx, top + 13), fill=white)

    def number(text):
        """Cantidad con cifras de 3 x 5 al doble de tamaño."""
        def draw(d, cx, cy):
            x0 = cx - (len(text) * 7 - 1) // 2
            for color, off in ((ink, 1), (cream, 0)):
                for n, digit in enumerate(text):
                    for r, bits in enumerate(mj.DIGITS[digit]):
                        for c, bit in enumerate(bits):
                            if bit == '1':
                                x, y = x0 + n * 7 + c * 2 + off, cy - 5 + r * 2 + off
                                d.rectangle([x, y, x + 1, y + 1], fill=color)
        return draw

    def sack(d, cx, cy):
        """Saco lleno de monedas: todo lo que pueda."""
        d.ellipse([cx - 6, cy - 3, cx + 6, cy + 7], fill=(190, 142, 88), outline=ink)
        d.polygon([(cx - 4, cy - 6), (cx + 4, cy - 6), (cx + 2, cy - 2), (cx - 2, cy - 2)], fill=(212, 168, 112), outline=ink)
        d.line([(cx - 2, cy - 2), (cx + 2, cy - 2)], fill=(176, 62, 58))
        d.ellipse([cx - 2, cy, cx + 2, cy + 4], fill=brass, outline=mix(brass, ink, 0.5))

    def envelope(d, cx, cy):
        d.rectangle([cx - 7, cy - 5, cx + 7, cy + 5], fill=cream, outline=ink)
        d.line([(cx - 6, cy - 4), (cx, cy + 1), (cx + 6, cy - 4)], fill=(150, 116, 78))
        d.ellipse([cx - 2, cy - 1, cx + 2, cy + 3], fill=(176, 62, 58), outline=mix((176, 62, 58), ink, 0.5))

    def ledger(d, cx, cy):
        """Libro de cuentas abierto."""
        d.rectangle([cx - 8, cy - 5, cx + 8, cy + 6], fill=teal_dark, outline=ink)
        for x0, x1 in ((cx - 7, cx - 1), (cx + 1, cx + 7)):
            d.rectangle([x0, cy - 5, x1, cy + 4], fill=cream)
            for y in (cy - 3, cy - 1, cy + 1):
                d.line([(x0 + 1, y), (x1 - 2, y)], fill=(150, 116, 78))
            d.point((x1 - 1, cy + 1), fill=brass)
        d.line([(cx, cy - 5), (cx, cy + 5)], fill=ink)

    def medal(d, cx, cy):
        """Insignia de latón con una estrella, colgada de una cinta."""
        red = (176, 62, 58)
        d.polygon([(cx - 6, cy - 7), (cx - 2, cy - 7), (cx + 2, cy), (cx - 2, cy)], fill=teal, outline=ink)
        d.polygon([(cx + 2, cy - 7), (cx + 6, cy - 7), (cx + 2, cy), (cx - 2, cy)], fill=red, outline=ink)
        d.ellipse([cx - 5, cy - 2, cx + 5, cy + 8], fill=brass, outline=ink)
        d.arc([cx - 4, cy - 1, cx + 4, cy + 7], 180, 300, fill=mix(brass, white, 0.6))
        d.line([(cx, cy + 1), (cx, cy + 5)], fill=cream)
        d.line([(cx - 2, cy + 3), (cx + 2, cy + 3)], fill=cream)
        d.rectangle([cx - 1, cy + 2, cx + 1, cy + 4], fill=cream)

    red, ink_brown = (176, 62, 58), (150, 116, 78)

    def note(d, x0, y0, x1, y1, lines):
        """Hoja de papel con renglones."""
        d.rectangle([x0, y0, x1, y1], fill=cream, outline=ink)
        for y in range(y0 + 2, y0 + 2 + lines * 2, 2):
            d.line([(x0 + 2, y), (x1 - 2, y)], fill=ink_brown)

    def scroll(d, cx, cy):
        """Encargo: pergamino con lacre."""
        note(d, cx - 5, cy - 6, cx + 5, cy + 6, 4)
        for y in (cy - 7, cy + 5):
            d.rectangle([cx - 7, y, cx + 7, y + 2], fill=(212, 184, 136), outline=ink)
        d.ellipse([cx + 1, cy, cx + 5, cy + 4], fill=red, outline=mix(red, ink, 0.5))

    def die(d, cx, cy):
        """Dado en perspectiva: volver a sortear."""
        d.polygon([(cx, cy - 7), (cx + 7, cy - 4), (cx, cy), (cx - 7, cy - 4)], fill=white, outline=ink)
        d.polygon([(cx - 7, cy - 4), (cx, cy), (cx, cy + 7), (cx - 7, cy + 4)], fill=cream, outline=ink)
        d.polygon([(cx + 7, cy - 4), (cx, cy), (cx, cy + 7), (cx + 7, cy + 4)], fill=(204, 184, 144), outline=ink)
        d.rectangle([cx - 1, cy - 4, cx, cy - 4], fill=red)
        for x, y in ((cx - 5, cy - 1), (cx - 3, cy + 4), (cx + 2, cy + 4), (cx + 4, cy + 1), (cx + 6, cy - 1)):
            d.rectangle([x, y, x, y + 1], fill=ink)

    def accept(d, cx, cy):
        """Encargo con la marca de aceptado."""
        note(d, cx - 6, cy - 7, cx + 4, cy + 6, 5)
        check = [(cx - 3, cy + 1), (cx, cy + 5), (cx + 6, cy - 3)]
        d.line(check, fill=ink, width=4)
        d.line(check, fill=(96, 224, 120), width=2)

    def deliver(d, cx, cy):
        """Caja abierta con una flecha que entra."""
        wood = (168, 112, 62)
        d.rectangle([cx - 7, cy, cx + 6, cy + 7], fill=wood, outline=ink)
        d.line([(cx - 6, cy + 4), (cx + 5, cy + 4)], fill=mix(wood, ink, 0.4))
        d.rectangle([cx - 5, cy, cx + 4, cy + 1], fill=ink)
        d.polygon([(cx - 2, cy - 7), (cx + 1, cy - 7), (cx + 1, cy - 4), (cx + 4, cy - 4), (cx, cy), (cx - 1, cy),
                   (cx - 5, cy - 4), (cx - 2, cy - 4)], fill=(96, 224, 120), outline=ink)

    def abandon(d, cx, cy):
        """Encargo tachado."""
        note(d, cx - 6, cy - 7, cx + 4, cy + 6, 5)
        for a, b in (((cx - 2, cy - 2), (cx + 6, cy + 6)), ((cx + 6, cy - 2), (cx - 2, cy + 6))):
            d.line([a, b], fill=ink, width=4)
        for a, b in (((cx - 2, cy - 2), (cx + 6, cy + 6)), ((cx + 6, cy - 2), (cx - 2, cy + 6))):
            d.line([a, b], fill=(232, 72, 64), width=2)

    def board(d, cx, cy):
        """Tablón con notas clavadas. Llena la casilla: en la tienda no tiene placa debajo."""
        d.rectangle([cx - 8, cy - 8, cx + 7, cy + 7], fill=brass, outline=ink)
        d.rectangle([cx - 6, cy - 6, cx + 5, cy + 5], fill=(150, 98, 60), outline=mix(brass, ink, 0.6))
        for x0, y0, x1, y1, pin in ((cx - 5, cy - 5, cx - 2, cy, red), (cx, cy - 4, cx + 4, cy + 1, teal_light),
                                    (cx - 4, cy + 2, cx, cy + 4, brass)):
            d.rectangle([x0, y0, x1, y1], fill=cream)
            d.line([(x0 + 1, y0 + 2), (x1 - 1, y0 + 2)], fill=ink_brown)
            d.point(((x0 + x1) // 2, y0), fill=pin)

    def guide(d, cx, cy):
        """Guía de comerciantes: libro cerrado con una tienda en la tapa."""
        d.rectangle([cx - 6, cy - 7, cx + 6, cy + 7], fill=teal, outline=ink)
        d.rectangle([cx - 6, cy - 7, cx - 4, cy + 7], fill=teal_dark, outline=ink)
        d.line([(cx - 3, cy + 6), (cx + 5, cy + 6)], fill=cream)
        d.polygon([(cx + 1, cy - 4), (cx - 3, cy + 2), (cx + 5, cy + 2)], fill=cream, outline=ink)
        d.line([(cx + 1, cy - 2), (cx + 1, cy + 1)], fill=red)
        d.rectangle([cx - 3, cy + 4, cx + 5, cy + 4], fill=brass)

    def key(d, cx, cy):
        """Llave de latón: lo que ya se abre."""
        for off, color in ((1, ink), (0, brass)):
            d.ellipse([cx - 7 + off, cy - 6 + off, cx + off, cy + 1 + off], outline=color, width=2)
            d.line([(cx - 1 + off, cy + off), (cx + 6 + off, cy + 6 + off)], fill=color, width=2)
            d.line([(cx + 3 + off, cy + 4 + off), (cx + 1 + off, cy + 6 + off)], fill=color, width=1)
            d.line([(cx + 5 + off, cy + 6 + off), (cx + 3 + off, cy + 7 + off)], fill=color, width=1)
        d.point((cx - 5, cy - 4), fill=white)

    def scales(d, cx, cy):
        """Balanza: comparar precios."""
        d.line([(cx, cy - 6), (cx, cy + 5)], fill=brass, width=2)
        d.rectangle([cx - 3, cy + 5, cx + 4, cy + 7], fill=brass, outline=ink)
        d.line([(cx - 6, cy - 3), (cx + 7, cy - 6)], fill=cream, width=2)
        for x, y in ((cx - 6, cy - 2), (cx + 6, cy - 5)):
            d.line([(x, y), (x - 2, y + 4)], fill=ink_brown)
            d.line([(x, y), (x + 2, y + 4)], fill=ink_brown)
            d.pieslice([x - 3, y + 1, x + 3, y + 7], 0, 180, fill=teal_light, outline=ink)

    def speech(d, cx, cy):
        """Bocadillo. Llena la casilla: en la tienda no tiene placa debajo."""
        d.rectangle([cx - 8, cy - 8, cx + 7, cy + 7], fill=brass, outline=ink)
        d.rectangle([cx - 6, cy - 6, cx + 5, cy + 5], fill=teal_dark, outline=mix(brass, ink, 0.6))
        d.rectangle([cx - 5, cy - 4, cx + 4, cy + 1], fill=cream)
        d.polygon([(cx - 3, cy + 1), (cx, cy + 1), (cx - 3, cy + 4)], fill=cream)
        for x in (cx - 3, cx, cx + 3):
            d.point([(x, cy - 1), (x - 1, cy - 1)], fill=ink)

    def coupon(d, cx, cy):
        """Vale con su tanto por ciento. Llena la casilla: solo sale si se lleva uno."""
        d.rectangle([cx - 8, cy - 8, cx + 7, cy + 7], fill=brass, outline=ink)
        d.rectangle([cx - 6, cy - 6, cx + 5, cy + 5], fill=teal_dark, outline=mix(brass, ink, 0.6))
        d.rectangle([cx - 5, cy - 4, cx + 4, cy + 3], fill=cream)
        d.line([(cx - 5, cy - 4), (cx - 5, cy + 3)], fill=(96, 184, 100))
        d.line([(cx - 2, cy + 2), (cx + 2, cy - 2)], fill=red)
        d.point([(cx - 2, cy - 2), (cx - 1, cy - 2), (cx + 2, cy + 1), (cx + 1, cy + 1)], fill=red)

    def quill(d, cx, cy):
        """Hoja en blanco y pluma: crear algo."""
        note(d, cx - 7, cy - 6, cx + 2, cy + 7, 3)
        for off, color in ((1, ink), (0, teal_light)):
            d.line([(cx - 1 + off, cy + 4 + off), (cx + 6 + off, cy - 6 + off)], fill=color, width=3)
        d.line([(cx - 1, cy + 4), (cx + 6, cy - 6)], fill=white)
        d.point((cx - 2, cy + 5), fill=ink)

    def tag(d, cx, cy):
        """Etiqueta con un cordel."""
        d.polygon([(cx - 8, cy), (cx - 4, cy - 5), (cx + 7, cy - 5), (cx + 7, cy + 5), (cx - 4, cy + 5)], fill=cream, outline=ink)
        d.ellipse([cx - 5, cy - 1, cx - 3, cy + 1], fill=ink)
        for y in (cy - 2, cy + 1):
            d.line([(cx, y), (cx + 4, y)], fill=ink_brown)
        d.line([(cx - 5, cy), (cx - 8, cy - 6)], fill=red)

    def flag(d, cx, cy):
        """Estandarte."""
        d.line([(cx - 5, cy - 7), (cx - 5, cy + 8)], fill=brass, width=2)
        d.polygon([(cx - 3, cy - 7), (cx + 7, cy - 7), (cx + 4, cy - 2), (cx + 7, cy + 3), (cx - 3, cy + 3)], fill=red, outline=ink)
        d.ellipse([cx - 1, cy - 4, cx + 2, cy - 1], fill=cream)

    def swap(d, cx, cy):
        """Dos flechas enfrentadas: lo que se da por lo que se recibe."""
        for dy, way, color in ((-4, 1, (96, 224, 120)), (4, -1, brass)):
            y = cy + dy
            d.polygon([(cx + 7 * way, y), (cx + 2 * way, y - 4), (cx + 2 * way, y - 1), (cx - 6 * way, y - 1),
                       (cx - 6 * way, y + 1), (cx + 2 * way, y + 1), (cx + 2 * way, y + 4)], fill=color, outline=ink)

    def pin(d, cx, cy):
        """Marca en el suelo: aquí."""
        d.ellipse([cx - 7, cy + 3, cx + 7, cy + 8], fill=(188, 126, 84), outline=ink)
        d.polygon([(cx - 5, cy - 2), (cx + 5, cy - 2), (cx, cy + 6)], fill=red, outline=ink)
        d.ellipse([cx - 5, cy - 8, cx + 5, cy + 1], fill=red, outline=ink)
        d.rectangle([cx - 4, cy - 2, cx + 4, cy], fill=red)
        d.ellipse([cx - 2, cy - 5, cx + 2, cy - 1], fill=cream, outline=ink)

    def crate(d, cx, cy):
        """Caja llena con una flecha hacia arriba."""
        wood = (168, 112, 62)
        d.rectangle([cx - 8, cy - 1, cx + 2, cy + 7], fill=wood, outline=ink)
        d.line([(cx - 7, cy + 3), (cx + 1, cy + 3)], fill=mix(wood, ink, 0.4))
        for x in (cx - 7, cx - 4, cx - 1):
            d.ellipse([x, cy - 5, x + 3, cy - 1], fill=brass, outline=ink)
        d.polygon([(cx + 5, cy - 7), (cx + 1, cy - 2), (cx + 4, cy - 2), (cx + 4, cy + 6), (cx + 6, cy + 6), (cx + 6, cy - 2),
                   (cx + 9, cy - 2)], fill=(96, 224, 120), outline=ink)

    def plus(d, cx, cy):
        """Encargo con un más."""
        note(d, cx - 7, cy - 7, cx + 3, cy + 6, 5)
        d.rectangle([cx, cy + 1, cx + 8, cy + 5], fill=ink)
        d.rectangle([cx + 2, cy - 1, cx + 6, cy + 7], fill=ink)
        d.rectangle([cx + 1, cy + 2, cx + 7, cy + 4], fill=(96, 224, 120))
        d.rectangle([cx + 3, cy, cx + 5, cy + 6], fill=(96, 224, 120))

    def coins(d, cx, cy):
        """Pila de monedas."""
        for x, ys in ((cx - 4, (5, 2, -1, -4)), (cx + 4, (5, 2))):
            for dy in ys:
                d.ellipse([x - 4, cy + dy - 2, x + 4, cy + dy + 2], fill=brass, outline=ink)
                d.line([(x - 2, cy + dy - 1), (x + 1, cy + dy - 1)], fill=mix(brass, white, 0.6))

    def hourglass(d, cx, cy):
        """Reloj de arena: los usos que quedan."""
        d.polygon([(cx - 5, cy - 6), (cx + 5, cy - 6), (cx, cy), ], fill=white, outline=ink)
        d.polygon([(cx - 5, cy + 6), (cx + 5, cy + 6), (cx, cy)], fill=white, outline=ink)
        d.polygon([(cx - 3, cy - 4), (cx + 3, cy - 4), (cx, cy - 1)], fill=brass)
        d.polygon([(cx - 4, cy + 5), (cx + 4, cy + 5), (cx, cy + 2)], fill=brass)
        for y in (cy - 8, cy + 6):
            d.rectangle([cx - 6, y, cx + 6, y + 2], fill=(168, 112, 62), outline=ink)

    def chart(d, cx, cy):
        """Barras que suben."""
        d.line([(cx - 8, cy - 7), (cx - 8, cy + 7), (cx + 8, cy + 7)], fill=cream, width=2)
        for x, top, color in ((-5, 2, red), (-1, -2, brass), (3, -6, (96, 224, 120))):
            d.rectangle([cx + x, cy + top, cx + x + 3, cy + 5], fill=color, outline=ink)

    def stand(d, cx, cy):
        """Puesto con su toldo: verlo como un cliente."""
        for x in (cx - 6, cx + 5):
            d.line([(x, cy - 2), (x, cy + 7)], fill=ink)
        for n, x in enumerate(range(cx - 8, cx + 7, 4)):
            d.rectangle([x, cy - 7, x + 3, cy - 3], fill=red if n % 2 == 0 else cream)
            d.line([(x + 1, cy - 2), (x + 2, cy - 2)], fill=red if n % 2 == 0 else cream)
        d.line([(cx - 8, cy - 8), (cx + 7, cy - 8)], fill=ink)
        d.rectangle([cx - 8, cy + 2, cx + 7, cy + 7], fill=(168, 112, 62), outline=ink)
        d.line([(cx - 7, cy + 5), (cx + 6, cy + 5)], fill=mix((168, 112, 62), ink, 0.4))
        for x, color in ((cx - 5, brass), (cx - 1, teal_light), (cx + 3, red)):
            d.rectangle([x, cy - 1, x + 2, cy + 1], fill=color)

    def pack_up(d, cx, cy):
        """Barril con una flecha que sale hacia arriba: recoger el puesto."""
        wood = (168, 112, 62)
        d.rectangle([cx - 6, cy, cx + 6, cy + 8], fill=wood, outline=ink)
        for y in (cy + 2, cy + 6):
            d.line([(cx - 5, y), (cx + 5, y)], fill=(120, 120, 128))
        d.polygon([(cx, cy - 8), (cx - 5, cy - 3), (cx - 2, cy - 3), (cx - 2, cy + 2), (cx + 2, cy + 2), (cx + 2, cy - 3),
                   (cx + 5, cy - 3)], fill=(246, 152, 92), outline=ink)

    mj.FAMILIES['caravana'] = Caravana()
    mj.ICONS.update(uno=number('1'), ocho=number('8'), sesenta_y_cuatro=number('64'), todo=sack, buzon=envelope,
                    historial=ledger, reputacion=medal, contratos=scroll, sortear=die, catalogo=guide, desbloqueados=key, comparar=scales,
                    nuevo=quill, nombre=tag, faccion=flag, intercambios=swap, sentido=swap, poner=pin, reponer=crate, anadir=plus,
                    quitar=abandon, dinero=coins, usos=hourglass, monitor=chart, escaparate=stand, recoger=pack_up)
    return {'board': board, 'accept': accept, 'deliver': deliver, 'abandon': abandon, 'talk': speech, 'coupon': coupon}


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, indent=2) + '\n', encoding='utf-8', newline='\n')


def flat_item(name, image):
    """Modelo plano de un ítem. Su textura va en textures/item/: es la carpeta que junta el atlas de ítems."""
    tex = OUT / 'textures' / 'item' / 'menus' / f'{name}.png'
    tex.parent.mkdir(parents=True, exist_ok=True)
    image.save(tex)
    write_json(OUT / 'models' / 'menus' / f'{name}.json',
               {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{NS}:item/menus/{name}'}})
    write_json(OUT / 'items' / 'menus' / f'{name}.json',
               {'model': {'type': 'minecraft:model', 'model': f'{NS}:menus/{name}'}})


def main(maquinas, preview_file):
    sys.path.insert(0, str(maquinas))
    import menus as m
    import menus_jugador as mj
    from PIL import Image, ImageDraw
    buttons = caravan(m, mj)
    mj.MENUS_JUGADOR.update(MENUS)
    images = []
    for menu_id, (_, rows, *_rest) in MENUS.items():
        im = mj.build_jugador(menu_id)
        assert im.size == (m.W, 114 + rows * 18), f'{menu_id}: {im.size}'
        tex = OUT / 'textures' / 'menus' / f'{menu_id}.png'
        tex.parent.mkdir(parents=True, exist_ok=True)
        im.save(tex)
        write_json(OUT / 'font' / 'menus' / f'{menu_id}.json', {'providers': [
            {'type': 'bitmap', 'file': f'{NS}:menus/{menu_id}.png', 'height': im.height, 'ascent': m.ASCENT,
             'chars': ['\ue000']},
            {'type': 'space', 'advances': {'\uf801': m.SHIFT_LEFT, '\uf802': m.SHIFT_BACK}},
        ]})
        images.append((menu_id, im))
    # Ítems: el invisible de los botones pintados y los que no siempre salen, con el mismo trazo que los del fondo.
    loose = []
    for name, draw in (('invisible', None), ('previous', m.icon_back), ('next', m.icon_next), *buttons.items()):
        item = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        if draw:
            draw(ImageDraw.Draw(item), 8, 8)
        flat_item(name, item)
        loose.append(item)
    strip = Image.new('RGBA', (m.W, 24), (54, 37, 32, 255))
    for n, item in enumerate(loose[1:]):
        strip.alpha_composite(item, (6 + n * 24, 4))
    preview([*images, ('sueltos', strip)], Path(preview_file))
    print(f'fondos: {len(images)} menús en {OUT}\nvista previa: {preview_file}')


def preview(images, out, scale=3, pad=18):
    """Los fondos juntos a triple tamaño, para mirarlos."""
    from PIL import Image
    cols = 2
    cell_w, cell_h = max(i.width for _, i in images) * scale + pad, max(i.height for _, i in images) * scale + pad
    order = sorted(images, key=lambda x: -x[1].height)
    heights = [im.height * scale + pad for _, im in order[::cols]]
    sheet = Image.new('RGBA', (cols * cell_w + pad, sum(heights) + pad), (40, 40, 44, 255))
    for n, (_, im) in enumerate(order):
        sheet.alpha_composite(im.resize((im.width * scale, im.height * scale), Image.NEAREST),
                              (pad + (n % cols) * cell_w, pad + sum(heights[:n // cols])))
    out.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out)


if __name__ == '__main__':
    main(Path(sys.argv[1] if len(sys.argv) > 1 else 'E:/Dev/sackito-network/infra/maquinas'),
         sys.argv[2] if len(sys.argv) > 2 else ROOT / 'docs' / 'traders' / 'arte' / 'menus.png')
