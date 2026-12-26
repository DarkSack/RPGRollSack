import fs from "node:fs";
import zlib from "node:zlib";

/** Lectura suelta de un .jar: solo el índice en memoria y cada archivo cuando se pide. */
export class Zip {
  private readonly entries = new Map<string, { at: number; size: number; method: number }>();
  private readonly fd: number;

  constructor(file: string, keep: (name: string) => boolean) {
    this.fd = fs.openSync(file, "r");
    const size = fs.fstatSync(this.fd).size;
    const tail = this.read(Math.max(0, size - 65557), Math.min(size, 65557));
    const end = tail.lastIndexOf(Buffer.from([0x50, 0x4b, 5, 6]));
    if (end < 0) throw new Error("no es un jar");
    const dir = this.read(tail.readUInt32LE(end + 16), tail.readUInt32LE(end + 12));
    for (let p = 0; p + 46 <= dir.length && dir.readUInt32LE(p) === 0x02014b50;) {
      const n = dir.readUInt16LE(p + 28), name = dir.toString("utf8", p + 46, p + 46 + n);
      if (!name.endsWith("/") && keep(name)) this.entries.set(name, { method: dir.readUInt16LE(p + 10), size: dir.readUInt32LE(p + 20), at: dir.readUInt32LE(p + 42) });
      p += 46 + n + dir.readUInt16LE(p + 30) + dir.readUInt16LE(p + 32);
    }
  }

  private read(at: number, len: number): Buffer {
    const b = Buffer.alloc(len);
    fs.readSync(this.fd, b, 0, len, at);
    return b;
  }

  names(): IterableIterator<string> { return this.entries.keys(); }
  has(name: string): boolean { return this.entries.has(name); }

  get(name: string): Buffer | null {
    const e = this.entries.get(name);
    if (!e) return null;
    const h = this.read(e.at, 30);
    const d = this.read(e.at + 30 + h.readUInt16LE(26) + h.readUInt16LE(28), e.size);
    return e.method === 8 ? zlib.inflateRawSync(d) : d;
  }
}
