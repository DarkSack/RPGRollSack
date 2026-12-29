"""Boceto a vista de pájaro de una carretera de nueve de ancho: líneas de bloque entero (izquierda) y finas (derecha). python carreteras.py"""
import random, struct, zlib
P, S, W, L, GAP = 16, 3, 13, 17, 1
random.seed(4)
TEX = {'asphalt': (52, 54, 59, 7), 'grass': (96, 148, 62, 16), 'white': (207, 213, 214, 3), 'yellow': (240, 175, 21, 3), 'curb': (125, 125, 120, 9)}
def tile(k):
    r, g, b, n = TEX[k]; out = []
    for _ in range(P * P):
        d = random.randint(-n, n) + (random.choice((0, 0, 0, 14)) if k == 'asphalt' and random.random() < .3 else 0); out.append((max(0, min(255, r + d)), max(0, min(255, g + d)), max(0, min(255, b + d))))
    return out
def road(thin):
    img = [[None] * (W * P) for _ in range(L * P)]
    for z in range(L):
        for x in range(W):
            k = 'grass' if x < 1 or x > 11 else 'curb' if x in (1, 11) else 'asphalt'
            if not thin:
                if x in (2, 10): k = 'white'
                if x == 6 and z % 5 < 3 and z > 4: k = 'yellow'
                if z in (1, 2, 3) and 3 <= x <= 9 and x % 2: k = 'white'
            t = tile(k)
            for j in range(P):
                for i in range(P): img[z * P + j][x * P + i] = t[j * P + i]
    if thin:
        def paint(x0, z0, x1, z1, c):
            for z in range(int(z0 * P), int(z1 * P)):
                for x in range(int(x0 * P), int(x1 * P)):
                    if random.random() > .01: d = random.randint(-5, 5); img[z][x] = tuple(max(0, min(255, v + d)) for v in c)
        w, y = (226, 230, 230), (240, 180, 30)
        paint(2.3, 0, 2.5, L, w); paint(10.5, 0, 10.7, L, w)
        for z in (4.9, 8.4, 11.9, 15.4): paint(6.4, z, 6.6, min(L, z + 2), y)
        for i in range(8): paint(2.75 + i, 1.2, 3.25 + i, 3.4, w)
        paint(6.7, 4, 10.4, 4.35, w)
        for k in range(10): paint(8.5 - k * .055, 7 + k * .08, 8.7 + k * .055, 7.08 + k * .08, w)
        paint(8.52, 7.8, 8.68, 9.3, w)
    return img
a, b = road(False), road(True); rows = []
for ra, rb in zip(a, b):
    line = b''.join(bytes(c) * S for c in ra + [(245, 245, 245)] * (GAP * P) + rb); rows += [b'\0' + line] * S
w, h = (W * 2 + GAP) * P * S, L * P * S
chunk = lambda t, d: struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
open('carreteras.png', 'wb').write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 2, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(b''.join(rows), 9)) + chunk(b'IEND', b''))
