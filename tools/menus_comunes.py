"""Lo que comparten los generadores de fondos de los módulos (tools/<módulo>/menus.py) desde RPGRoll-Workers.

El dibujo base es el de Sackito (sackito-network/infra/maquinas/menus_jugador.py); aquí van el marco, la placa del
título, las piezas a píxel y la escritura del pack del jar. Cada módulo pone sus menús, sus piezas y sus familias.
"""
import importlib.util
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAQUINAS = Path('E:/Dev/sackito-network/infra/maquinas')
# De estos se reutilizan las piezas; si dos tienen el mismo nombre, vale la última, y siempre la del propio módulo.
SOURCES = ('chat', 'dungeons', 'ascension', 'effects', 'quests', 'worldforge', 'extras', 'economy', 'npcs', 'seasons',
           'workers', 'traps', 'magic', 'fishing', 'guilds', 'core', 'items', 'ranching')
SWITCHES = ('on', 'off')


def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path)
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def even(sprites):
    """Todas las filas de cada pieza con el mismo ancho."""
    return {name: [row.ljust(max(map(len, rows)), '.') for row in rows] for name, rows in sprites.items()}


class Kit:
    """El generador base ya cargado, las piezas y los trazos que usan todas las familias."""

    def __init__(self, module, sprites, rim):
        sys.dont_write_bytecode = True
        sys.path.insert(0, str(MAQUINAS))
        import menus as m
        import menus_jugador as mj
        self.m, self.mj = m, mj
        loaded = {name: load(f'{name}_menus', ROOT / 'tools' / name / 'menus.py') for name in SOURCES}
        self.tools, self.extras = loaded['dungeons'], loaded['extras']
        self.module, self.ns = module, f'rpgroll_{module}'
        self.out = ROOT / module / 'src' / 'main' / 'resources' / 'resourcepack' / 'assets' / self.ns
        self.tools.NS, self.tools.OUT = self.ns, self.out
        self.rows = {}
        for source in loaded.values():
            self.rows.update(even(getattr(source, 'SPRITES', {})))
        self.rows.update(even(sprites))
        self.icons = {name: self.tools.sprite(rows) for name, rows in self.rows.items()}
        self.ink, self.white, self.mix, self.width, self.rim = m.INK, m.WHITE, m.mix, m.W, rim

    def box(self, d, h, face, light, dark):
        """Marco de 4 píxeles con su bisel."""
        w = self.width - 1
        for area in ([0, 0, w, 3], [0, h - 4, w, h - 1], [0, 0, 3, h - 1], [w - 3, 0, w, h - 1]):
            d.rectangle(area, fill=face, outline=self.ink)
        d.line([(1, 1), (w - 1, 1)], fill=light)
        d.line([(1, 1), (1, h - 2)], fill=light)
        d.line([(1, h - 2), (w - 1, h - 2)], fill=dark)
        d.line([(w - 1, 1), (w - 1, h - 2)], fill=dark)

    def corners(self, d, h, size, light, dark):
        w = self.width - 1
        for x, y, sx, sy in ((0, 0, 1, 1), (w, 0, -1, 1), (0, h - 1, 1, -1), (w, h - 1, -1, -1)):
            for k in range(size):
                for t in range(4):
                    tone = self.ink if t in (0, 3) or k == size - 1 else light if t == 1 else dark
                    d.point((x + sx * k, y + sy * t), fill=tone)
                    d.point((x + sx * t, y + sy * k), fill=tone)

    def base(self, dark_title, strip, shelf):
        """La clase de la que heredan las familias del módulo."""
        kit, ink, white, mix, width = self, self.ink, self.white, self.mix, self.width

        class Base(self.mj.Family):
            menu = ''
            accent = tile_rim = kit.rim  # el filo de las placas: MenuArtTest lo busca, así que no se usa en nada más
            mark = (222, 68, 60)       # el filo de la placa del título
            ground = (90, 60, 40)      # la balda de la fila de botones
            shadow = (50, 34, 26)

            def pill(self, d, x1):
                face = (44, 34, 36) if self.menu in dark_title else (200, 198, 194)
                d.rectangle([4, 4, x1, 15], fill=face, outline=self.edge)
                d.line([(5, 5), (x1 - 1, 5)], fill=mix(face, white, 0.35))
                d.line([(5, 14), (x1 - 1, 14)], fill=mix(face, ink, 0.3))
                d.rectangle([5, 5, 6, 14], fill=self.mark)

            def put(self, d, name, x, base):
                """Apoya la pieza en `base`."""
                rows = kit.rows[name]
                half = len(rows[0]) // 2
                d.line([(x - half, base + 1), (x + half, base + 1)], fill=self.shadow)
                kit.icons[name](d, x, base - len(rows) + len(rows) // 2)

            def fill(self, d, x0, y0, x1, y1):
                self.material(d, x0, y0, x1, y1)
                if y0 > 1:
                    for name, x in strip[self.name]:
                        self.put(d, name, x, y0 + 9)

            def wall(self, d, y0, y1):
                """La pared de la fila de botones."""

            def decorate(self, d, rows, content):
                last = 17 + (rows - 1) * 18
                scene = getattr(self, 'scene_' + self.menu, None)
                if scene:
                    scene(d, last + 17)
                    return
                self.wall(d, last, last + 17)
                d.rectangle([4, last + 14, width - 5, last + 17], fill=self.ground)
                d.line([(4, last + 14), (width - 5, last + 14)], fill=mix(self.ground, white, 0.3))
                d.line([(4, last + 17), (width - 5, last + 17)], fill=self.shadow)
                for name, x in shelf.get(self.menu, ()):
                    self.put(d, name, x, last + 14)

        return Base

    def bare(self, draw):
        """Un ítem sin placa: la pone el fondo."""
        from PIL import Image, ImageDraw
        image = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        draw(ImageDraw.Draw(image), 8, 8)
        return image

    def plated(self, icon):
        """Un ítem con su placa: para el botón que a veces no está."""
        return self.extras.button(self.m, self.icons[icon] if isinstance(icon, str) else icon)

    def lamp(self, icon, on):
        """Un ítem con su luz: verde y a color encendido; en gris y con la luz roja apagado."""
        from PIL import ImageDraw
        image = self.bare(self.icons[icon])
        if not on:
            alpha = image.getchannel('A')
            image = image.convert('L').point(lambda v: v * 2 // 3).convert('RGBA')
            image.putalpha(alpha)
        ImageDraw.Draw(image).rectangle([12, 12, 15, 15], fill=(88, 222, 96) if on else (222, 60, 56), outline=self.ink)
        return image

    def write(self, menus, families, items, shown, icon_colors=None, cols=4, pack=True):
        """Escribe fondos, fuentes e ítems en el pack del jar y la vista previa en docs/<módulo>/arte/menus.png.

        `items` se escriben todos; de los comunes (flechas e interruptores), los que salen en `shown`. Con pack=False no
        toca el pack.yml: el módulo ya tiene el suyo.
        """
        from PIL import Image
        m, mj, tools = self.m, self.mj, self.tools
        mj.ICONS.update({name: self.icons[name] for _, _, _, buttons, _ in menus.values() for name in buttons.values()
                         if name in self.icons})
        mj.ICON_COLORS.update(icon_colors or {})
        mj.FAMILIES.update({family.name: family for family in families})
        mj.MENUS_JUGADOR.update(menus)
        own = set(items)
        items = {'invisible': Image.new('RGBA', (16, 16), (0, 0, 0, 0)), 'previous': self.plated(m.icon_back),
                 'next': self.plated(m.icon_next), 'on': self.bare(self.extras.switch(True)),
                 'off': self.bare(self.extras.switch(False)), **items}
        used = {name for slots in shown.values() for name in slots.values()}
        items = {name: image for name, image in items.items() if name == 'invisible' or name in own | used
                 or name in SWITCHES and used & set(SWITCHES)}
        images = []
        for menu_id, (family, rows, *_rest) in menus.items():
            mj.FAMILIES[family].menu = menu_id
            im = mj.build_jugador(menu_id)
            assert im.size == (m.W, 114 + rows * 18), f'{menu_id}: {im.size}'
            tex = self.out / 'textures' / 'menus' / f'{menu_id}.png'
            tex.parent.mkdir(parents=True, exist_ok=True)
            im.save(tex)
            tools.write_json(self.out / 'font' / 'menus' / f'{menu_id}.json', {'providers': [
                {'type': 'bitmap', 'file': f'{self.ns}:menus/{menu_id}.png', 'height': im.height, 'ascent': m.ASCENT,
                 'chars': ['\ue000']},
                {'type': 'space', 'advances': {'\uf801': m.SHIFT_LEFT, '\uf802': m.SHIFT_BACK}},
            ]})
            for slot, name in shown.get(menu_id, {}).items():
                im.alpha_composite(items[name], tuple(v + 1 for v in m.slot_xy(slot)))
            images.append((menu_id, im))
        for name, image in items.items():
            tools.flat_item(name, image)
        plugin = f'RPGRoll-{self.module.capitalize()}'
        if pack:
            (self.out.parents[1] / 'pack.yml').write_text(
                f"# Fondos de los menús de {plugin}, generados con tools/{self.module}/menus.py.\nid: {plugin.lower()}\n"
                f"name: {plugin.lower()}\nversion: '1.0'\nauthor: 'RPGRoll'\nnamespace: {self.ns}\npriority: 25\n"
                f"description: 'Menús de {plugin}'\n", encoding='utf-8', newline='\n')
        preview = ROOT / 'docs' / self.module / 'arte' / 'menus.png'
        tools.preview(images, preview, scale=2, cols=cols)
        print(f'fondos: {len(images)} menús en {self.out}\nítems: {", ".join(items)}\nvista previa: {preview}')
