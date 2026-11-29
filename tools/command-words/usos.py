"""Pasa los textos de uso de es.yml y pt_BR.yml de cada módulo al idioma del jugador.

Uso: python tools/command-words/usos.py [--check]

Lee el command-words.yml de cada módulo y, en sus lang/es.yml y lang/pt_BR.yml, cambia
  «/guild create <nombre>»  por  «/gremio crear <nombre>»
y, en los bloques de uso que empiezan con «/guild», las viñetas «• &bcreate» por «• &bcrear».
Las palabras de siempre (en inglés) siguen funcionando: BrigadierCommands acepta las dos.
Solo toca comandos de command-words.yml; los de admin no están ahí y se quedan como están.
Con --check no escribe nada y sale con 1 si queda algo por cambiar.
"""
import os
import re
import sys

import yaml

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
LANGS = {'es.yml': 'es', 'pt_BR.yml': 'pt'}


def tables():
    """{módulo: {comando: (nombre por idioma, {subcomando: palabra por idioma})}}"""
    out = {}
    for module in sorted(os.listdir(ROOT)):
        path = os.path.join(ROOT, module, 'src', 'main', 'resources', 'command-words.yml')
        if not os.path.isfile(path):
            continue
        data = yaml.safe_load(open(path, encoding='utf-8')) or {}
        cmds = {}
        for name, entry in (data.get('commands') or {}).items():
            entry = entry or {}
            cmds[str(name)] = (entry.get('names') or {}, {str(k): v or {} for k, v in (entry.get('subcommands') or {}).items()})
        out[module] = cmds
    return out


def localize(text, cmds, lang):
    """El texto con «/cmd sub» y las viñetas de los bloques de uso en el idioma lang."""
    names = {c: (n.get(lang) or c) for c, (n, _) in cmds.items()}
    subs = {c: {s: (w.get(lang) or s) for s, w in sw.items()} for c, (_, sw) in cmds.items()}
    if not names:
        return text
    alt = '|'.join(sorted(map(re.escape, names), key=len, reverse=True))
    pattern = re.compile(r'(?:(?<=&[0-9a-fk-or])|(?<![\w.:/-]))/(%s)(?![\w-])(?: ([a-z][\w-]*))?' % alt)

    def one(m):
        cmd, sub = m.group(1), m.group(2)
        word = names[cmd]
        if sub is None:
            return '/' + word
        return '/%s %s' % (word, subs[cmd].get(sub, sub))

    lines = text.split('\n')
    block_cmd = None
    block_indent = None
    for i, line in enumerate(lines):
        indent = len(line) - len(line.lstrip(' '))
        if block_cmd is not None and line.strip() and indent < block_indent:
            block_cmd = None
        if block_cmd is not None and line.strip():
            # Viñeta de un bloque de uso: «&7 • &bcreate» o «&7 • &bcreate &7— crea un gremio».
            lines[i] = re.sub(r'(•\s*(?:&[0-9a-fk-or])*)([a-z][\w-]*)',
                              lambda m: m.group(1) + subs[block_cmd].get(m.group(2), m.group(2)), line, count=1)
        else:
            # Primera línea de un bloque «usage: |-» con «Uso: /cmd» sola: las viñetas de debajo son suyas.
            if re.search(r'\|-?\s*$', line) and i + 1 < len(lines):
                head = re.match(r'\s*(?:&[0-9a-fk-or])*[^/\n]*/(%s)\s*$' % alt, lines[i + 1])
                if head:
                    block_cmd = head.group(1)
                    block_indent = len(lines[i + 1]) - len(lines[i + 1].lstrip(' '))
        lines[i] = pattern.sub(one, lines[i])
    return '\n'.join(lines)


def main():
    check = '--check' in sys.argv
    pending = []
    for module, cmds in tables().items():
        for file, lang in LANGS.items():
            path = os.path.join(ROOT, module, 'src', 'main', 'resources', 'lang', file)
            if not os.path.isfile(path):
                continue
            raw = open(path, 'rb').read().decode('utf-8')
            crlf = '\r\n' in raw
            text = raw.replace('\r\n', '\n')
            new = localize(text, cmds, lang)
            if new != text:
                pending.append('%s/%s' % (module, file))
                if not check:
                    open(path, 'wb').write((new.replace('\n', '\r\n') if crlf else new).encode('utf-8'))
    print(('por cambiar: ' if check else 'cambiados: ') + (', '.join(pending) or 'ninguno'))
    sys.exit(1 if check and pending else 0)


if __name__ == '__main__':
    if '--test' in sys.argv:
        cmds = {'guild': ({'es': 'gremio'}, {'create': {'es': 'crear'}, 'browser': {'es': 'explorar'}})}
        assert localize('a: "&eUso: /guild create <n>"', cmds, 'es') == 'a: "&eUso: /gremio crear <n>"'
        assert localize('a: "usa /guild browser."', cmds, 'es') == 'a: "usa /gremio explorar."'
        assert localize('a: "/guildadmin create"', cmds, 'es') == 'a: "/guildadmin create"'
        assert localize('a: "/guild ranking"', cmds, 'es') == 'a: "/gremio ranking"'
        block = 'u: |-\n  &eUso: /guild\n  &7 • &bcreate\n  &7 • &9ranking\nx: "/guild"'
        assert localize(block, cmds, 'es') == 'u: |-\n  &eUso: /gremio\n  &7 • &bcrear\n  &7 • &9ranking\nx: "/gremio"'
        assert localize('a: "/guild create"', cmds, 'pt') == 'a: "/guild create"'
        assert localize('a: "&f/guild create"', cmds, 'es') == 'a: "&f/gremio crear"'
        assert localize('a: "docs.x/guild y plugins/guild"', cmds, 'es') == 'a: "docs.x/guild y plugins/guild"'
        print('ok')
    else:
        main()
