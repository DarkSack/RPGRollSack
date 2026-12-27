import { build } from "esbuild";
const common = { bundle: true, platform: "node", target: "node20", sourcemap: false, minify: true, logLevel: "warning" };
await Promise.all([
  build({ ...common, entryPoints: ["src/client/extension.ts"], outfile: "dist/extension.cjs", format: "cjs", external: ["vscode"] }),
  build({ ...common, entryPoints: ["src/server/main.ts"], outfile: "dist/server.cjs", format: "cjs" }),
  build({ ...common, platform: "browser", target: "es2022", entryPoints: { webview: "src/webview/main.ts", form: "src/webview/form.ts" }, outdir: "dist", format: "iife" }),
  // Lo mismo sin minificar, para las pruebas.
  build({ ...common, minify: false, entryPoints: ["src/server/core.ts"], outfile: "dist/core.mjs", format: "esm",
    banner: { js: "import{createRequire}from'node:module';const require=createRequire(import.meta.url);" } }),
]);
