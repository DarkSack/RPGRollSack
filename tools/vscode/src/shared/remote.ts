import { spawn } from "node:child_process";

/** Cómo se llega al servidor. Sale de los ajustes del usuario, nunca de los del proyecto. */
export interface Target { host: string; plugins: string; backups: string; console: string; sshArgs: string[] }
export interface Upload { path: string; content: Buffer; /** sha256 de lo que había al comparar, o "-" si no estaba. */ was: string; /** sha256 de lo que se sube. */ now: string }
export type Runner = (script: string) => Promise<string>;

/** Un fallo que se explica solo. */
export class RemoteError extends Error {}

const MARK = "@@rpgroll";
export const quote = (s: string) => `'${s.replaceAll("'", `'\\''`)}'`;

/** Rutas de contenido, siempre dentro de la carpeta plugins: Plugin/carpeta/archivo.yml */
export const safePath = (p: string) => /^[\w-]+(\/[^/\\\0\r\n]+)+\.ya?ml$/i.test(p) && !p.split("/").some((s) => s === ".." || s === ".");
export const badHost = (h: string) => !/^[\w][\w.@-]*$/.test(h);
export const badFolder = (d: string) => !/^\/[^\0\r\n]*[^/\0\r\n]$/.test(d) || d.split("/").includes("..");

/** Ejecuta un guion de sh por ssh. Va entero por la entrada: no hay límite de tamaño ni comillas que se rompan. */
export function ssh(t: Pick<Target, "host" | "sshArgs">, seconds = 60): Runner {
  return (script) => new Promise((resolve, reject) => {
    if (badHost(t.host)) { reject(new RemoteError(`«${t.host}» no es una dirección válida. Ejemplo: root@mi-servidor.com`)); return; }
    const p = spawn("ssh", ["-T", "-o", "BatchMode=yes", "-o", "ConnectTimeout=10", ...t.sshArgs, "--", t.host, "sh -s"], { windowsHide: true });
    const out: Buffer[] = [], err: Buffer[] = [];
    let late = false;
    const timer = setTimeout(() => { late = true; p.kill(); }, seconds * 1000);
    p.stdout.on("data", (d) => out.push(d));
    p.stderr.on("data", (d) => err.push(d));
    p.stdin.on("error", () => { /* se cerró antes: lo cuenta el código de salida */ });
    p.on("error", (e: NodeJS.ErrnoException) => { clearTimeout(timer); reject(new RemoteError(e.code === "ENOENT" ? "No se encuentra el programa ssh en este equipo." : e.message)); });
    p.on("close", (code) => {
      clearTimeout(timer);
      if (code === 0) resolve(Buffer.concat(out).toString("utf8"));
      else reject(new RemoteError(late ? `El servidor no ha contestado en ${seconds} s.` : explain(Buffer.concat(err).toString("utf8"), t.host, code)));
    });
    p.stdin.end(script);
  });
}
function explain(err: string, host: string, code: number | null): string {
  if (/Host key verification failed|authenticity of host/i.test(err)) return `Tu equipo aún no conoce ese servidor. Abre una terminal, ejecuta «ssh ${host}» una vez, acepta la huella y prueba otra vez.`;
  if (/REMOTE HOST IDENTIFICATION HAS CHANGED/i.test(err)) return `La huella de ${host} ha cambiado. No sigas hasta saber por qué.`;
  if (/Permission denied/i.test(err)) return `${host} no acepta tu clave SSH. La extensión entra solo con clave, sin contraseña.`;
  if (/Could not resolve|Connection (refused|timed out)|No route/i.test(err)) return `No se puede llegar a ${host}: ${err.trim().split("\n").at(-1)}`;
  return err.trim().split("\n").slice(-3).join(" ") || `ssh ha terminado con el código ${code}.`;
}

/** Lo que el guion escribe detrás de la marca; delante puede haber saludos del servidor. */
async function lines(run: Runner, body: string): Promise<string[]> {
  const out = await run(`set -eu\necho '${MARK}'\n${body}\necho '${MARK} fin'\n`), a = out.indexOf(MARK + "\n"), z = out.lastIndexOf(`${MARK} fin`);
  if (a < 0 || z < 0) throw new RemoteError("El servidor ha contestado algo inesperado.");
  return out.slice(a + MARK.length + 1, z).split("\n").slice(0, -1);
}

/** Todos los YAML de esos plugins, con su sha256. */
export async function list(run: Runner, t: Target, plugins: string[]): Promise<Map<string, string>> {
  const out = await lines(run, `cd ${quote(t.plugins)}
set --
for d in ${plugins.map(quote).join(" ")}; do if [ -d "$d" ]; then set -- "$@" "$d"; fi; done
if [ $# -gt 0 ]; then find "$@" -type f \\( -name '*.yml' -o -name '*.yaml' \\) -not -path '*/.*' -print0 | xargs -0 -r sha256sum; fi`);
  const map = new Map<string, string>();
  for (const l of out) { const m = l.match(/^([0-9a-f]{64}) [ *](.+)$/); if (m && safePath(m[2])) map.set(m[2], m[1]); }
  return map;
}

/** Lo que hay en esos archivos; null si no están. */
export async function read(run: Runner, t: Target, paths: string[]): Promise<(Buffer | null)[]> {
  paths.forEach(check);
  const out = await lines(run, `cd ${quote(t.plugins)}\n` + paths.map((p) => `echo '${MARK} archivo'\nif [ -f ${quote(p)} ]; then echo si; base64 < ${quote(p)}; else echo no; fi`).join("\n"));
  return out.join("\n").split(`${MARK} archivo`).slice(1).map((s) => { const [has, ...b] = s.trim().split("\n"); return has === "si" ? Buffer.from(b.join(""), "base64") : null; });
}
const check = (p: string) => { if (!safePath(p)) throw new RemoteError(`Ruta no admitida: ${p}`); };
const where = (t: Target) => (t.backups ? quote(t.backups) : '"$HOME/rpgroll-copias"');

const COMMON = `
hash() { if [ -L "$1" ]; then echo enlace; elif [ -f "$1" ]; then sha256sum < "$1" | cut -c1-64; else echo -; fi; }
owner() { stat -c %u:%g "$1"; }
# Crea la carpeta con el dueño de la que la contiene.
folder() { if [ ! -d "$1" ]; then folder "$(dirname "$1")"; mkdir "$1"; chown "$(owner "$(dirname "$1")")" "$1" 2>/dev/null || true; chmod --reference="$(dirname "$1")" "$1" 2>/dev/null || true; fi; }
bad=0
same() { if [ "$(hash "$1")" != "$2" ]; then echo "cambio $1"; bad=1; fi; }
tmps=
clean() { for n in $tmps; do rm -f "$S/$n"; done; rmdir "$S" 2>/dev/null || true; }
`;

/**
 * Sube los archivos, todos o ninguno. Antes comprueba que nadie los ha cambiado desde que se compararon y guarda
 * una copia de lo que había. Devuelve la carpeta de la copia, o las rutas que han cambiado mientras tanto.
 */
export async function push(run: Runner, t: Target, files: Upload[], stamp: string): Promise<{ backup: string } | { changed: string[] }> {
  files.forEach((f) => check(f.path));
  if (!/^\d{8}-\d{6}$/.test(stamp)) throw new RemoteError("Fecha no válida.");
  const p = files.map((f) => quote(f.path)), dir = files.map((f) => quote(f.path.slice(0, f.path.lastIndexOf("/"))));
  const out = await lines(run, `cd ${quote(t.plugins)}${COMMON}
${files.map((f, i) => `same ${p[i]} ${quote(f.was)}`).join("\n")}
if [ $bad = 0 ]; then
B=${where(t)}/${stamp}
S="$PWD/.rpgroll-subida-$$"
if [ -e "$B" ]; then echo "error Ya hay una copia con esa fecha: espera un segundo y prueba otra vez."; else
mkdir -p "$B"; mkdir "$S"; trap clean EXIT
${files.map((f, i) => (f.was === "-" ? `printf 'nuevo %s %s\\n' ${f.now} ${p[i]} >> "$B/.rpgroll"` : `mkdir -p "$B"/${dir[i]}; cp -p ${p[i]} "$B"/${p[i]}; [ "$(hash "$B"/${p[i]})" = ${f.was} ]; printf 'cambia %s %s\\n' ${f.now} ${p[i]} >> "$B/.rpgroll"`)).join("\n")}
${files.map((f, i) => `tmps="$tmps ${i}"
${f.was === "-" ? "" : `cp -p ${p[i]} "$S/${i}"`}
base64 -d > "$S/${i}" <<'${MARK}'
${f.content.toString("base64").replace(/.{76}/g, "$&\n")}
${MARK}
[ "$(hash "$S/${i}")" = ${f.now} ]`).join("\n")}
${files.map((f, i) => (f.was === "-" ? `folder ${dir[i]}; chown "$(owner ${dir[i]})" "$S/${i}" 2>/dev/null || true; chmod 644 "$S/${i}"` : ":")).join("\n")}
${p.map((q, i) => `mv -f "$S/${i}" ${q}`).join("\n")}
echo "copia $B"
fi
fi`);
  return answer(out);
}
function answer(out: string[]): { backup: string } | { changed: string[] } {
  const error = out.find((l) => l.startsWith("error "));
  if (error) throw new RemoteError(error.slice(6));
  const changed = out.filter((l) => l.startsWith("cambio ")).map((l) => l.slice(7));
  if (changed.length) return { changed };
  const ok = out.find((l) => l.startsWith("copia "));
  if (!ok) throw new RemoteError("El servidor no ha confirmado la subida.");
  return { backup: ok.slice(6) };
}

export interface Backup { stamp: string; files: { path: string; isNew: boolean; now: string }[] }
/** La última subida que se puede deshacer. */
export async function lastBackup(run: Runner, t: Target): Promise<Backup | null> {
  const out = await lines(run, `B=${where(t)}
n=$(ls -1 "$B" 2>/dev/null | grep -E '^[0-9]{8}-[0-9]{6}$' | sort | tail -n 1 || true)
if [ -n "$n" ] && [ -f "$B/$n/.rpgroll" ]; then echo "$n"; cat "$B/$n/.rpgroll"; fi`);
  if (!out.length) return null;
  const files = out.slice(1).flatMap((l) => { const m = l.match(/^(nuevo|cambia) ([0-9a-f]{64}) (.+)$/); return m && safePath(m[3]) ? [{ path: m[3], isNew: m[1] === "nuevo", now: m[2] }] : []; });
  return { stamp: out[0], files };
}
/** Devuelve lo que había antes de esa subida. Lo que se quita no se borra: se aparta dentro de la copia. */
export async function undo(run: Runner, t: Target, b: Backup): Promise<{ backup: string } | { changed: string[] }> {
  if (!/^\d{8}-\d{6}$/.test(b.stamp)) throw new RemoteError("Fecha no válida.");
  b.files.forEach((f) => check(f.path));
  const p = b.files.map((f) => quote(f.path)), dir = b.files.map((f) => quote(f.path.slice(0, f.path.lastIndexOf("/"))));
  return answer(await lines(run, `cd ${quote(t.plugins)}${COMMON}
${b.files.map((f, i) => `same ${p[i]} ${f.now}`).join("\n")}
if [ $bad = 0 ]; then
B=${where(t)}/${b.stamp}
S="$PWD/.rpgroll-subida-$$"
mkdir "$S"; trap clean EXIT
${b.files.map((f, i) => (f.isNew ? ":" : `tmps="$tmps ${i}"; cp -p "$B"/${p[i]} "$S/${i}"`)).join("\n")}
${b.files.map((f, i) => `mkdir -p "$B/.deshecho"/${dir[i]}; cp -p ${p[i]} "$B/.deshecho"/${p[i]}`).join("\n")}
${b.files.map((f, i) => (f.isNew ? `rm -f ${p[i]}` : `mv -f "$S/${i}" ${p[i]}`)).join("\n")}
mv "$B" "$B-deshecha"
echo "copia $B-deshecha"
fi`));
}

/** Un comando en la consola del servidor, y lo que sale en su registro hasta que se calla. */
export async function command(run: Runner, t: Target, cmd: string): Promise<string[]> {
  if (/[\r\n\0]/.test(cmd) || !t.console.includes("{command}")) throw new RemoteError("El ajuste rpgroll.server.console tiene que llevar {command}.");
  const out = await lines(run, `L=${quote(t.plugins)}/../logs/latest.log
size() { wc -l < "$L"; }
if [ -r "$L" ]; then
a=$(size); r=0
o=$( ( ${t.console.replaceAll("{command}", quote(cmd))} ) </dev/null 2>&1 ) || r=$?
if [ $r != 0 ]; then echo "La consola ha fallado con el código $r. $o"; else
n=$(size); i=0; quiet=0
while [ $i -lt 40 ] && { [ "$n" = "$a" ] || [ $quiet -lt 4 ]; }; do sleep 0.25; m=$(size); if [ "$m" = "$n" ]; then quiet=$((quiet+1)); else quiet=0; n=$m; fi; i=$((i+1)); done
tail -n +$((a+1)) "$L" | head -n 200
fi
else ( ${t.console.replaceAll("{command}", quote(cmd))} ) </dev/null 2>&1 || echo "La consola ha fallado con el código $?."; fi`);
  return out.map((l) => l.replace(/\x1b\[[0-9;]*m/g, "").trimEnd()).filter(Boolean);
}

/** Dónde está RPGRoll en el servidor, y qué hay para hablar con la consola. */
export async function discover(run: Runner): Promise<{ plugins: string[]; tools: string[] }> {
  const out = await lines(run, `echo carpetas
{ timeout 25 find / \\( -path /proc -o -path /sys -o -path /dev -o -path /run -o -iname '*backup*' -o -iname '*copia*' -o -name overlay2 \\) -prune -o -type d -path '*/plugins/RPGRoll*' -prune -print 2>/dev/null || true; } | sed 's#/RPGRoll[^/]*$##' | sort -u | head -n 20
echo programas
for x in mccmd rcon-cli mcrcon; do command -v "$x" >/dev/null 2>&1 && echo "$x" || true; done`);
  const at = out.indexOf("programas");
  return { plugins: out.slice(1, at).filter((d) => !badFolder(d)), tools: out.slice(at + 1) };
}
