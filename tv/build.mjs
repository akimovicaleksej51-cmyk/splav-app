// Сборка Сплава для телевизора: то же ядро, что на Маке и iPhone (src/main.js с подменами из mobile/core),
// и свой интерфейс под пульт (tv/app) → tv/www
import * as esbuild from 'esbuild';
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';
const root = path.dirname(new URL(import.meta.url).pathname);
const out = path.join(root, 'www');
const require = createRequire(import.meta.url);
fs.rmSync(out, { recursive: true, force: true });
fs.mkdirSync(path.join(out, 'fonts'), { recursive: true });
const shim = f => path.join(root, '..', 'mobile', 'core', f);
// пакеты берём из tv/node_modules, даже когда их импортирует код из mobile/core
const pkgDir = name => path.dirname(require.resolve(name + '/package.json'));
await esbuild.build({
  entryPoints: [path.join(root, 'app', 'main.js')],
  bundle: true, format: 'iife', platform: 'browser', target: ['chrome80'],
  outfile: path.join(out, 'app.js'), minify: process.argv.includes('--min'), sourcemap: false, legalComments: 'none',
  alias: {
    electron: shim('electron.js'), fs: shim('fs.js'), crypto: shim('crypto.js'), stream: shim('empty.js'), child_process: shim('empty.js'), net: shim('empty.js'), path: 'path-browserify',
    '@capacitor/core': pkgDir('@capacitor/core'), '@capacitor/preferences': pkgDir('@capacitor/preferences'), 'js-md5': pkgDir('js-md5'), 'js-sha256': pkgDir('js-sha256'),
  },
  nodePaths: [path.join(root, 'node_modules')],
  external: ['music-metadata'],
  define: { 'process.platform': '"android"', 'process.pid': '1', '__dirname': '"/app"', 'process.env': '{}' },
  logLevel: 'warning',
});
fs.copyFileSync(path.join(root, 'app', 'index.html'), path.join(out, 'index.html'));
// Оформление переписываем на правила, которые понимает и старый встроенный браузер Android
// (проекторы и старые телевизоры): без inset, color-mix и aspect-ratio — иначе фоны и окна
// становились прозрачными и накладывались на экран.
const sides = v => { const p = v.trim().split(/\s+/); const [t, r = t, b = t, l = r] = p; return `top: ${t}; right: ${r}; bottom: ${b}; left: ${l}`; };
let css = fs.readFileSync(path.join(root, 'app', 'styles.css'), 'utf8')
  .replace(/(^|[;{\s])inset:\s*([^;}]+)/g, (_, pre, v) => pre + sides(v))
  .replace(/color-mix\(in srgb,\s*var\(--accent\)\s*(\d+)%,\s*transparent\)/g, (_, n) => `rgba(var(--accent-rgb), ${(+n / 100).toFixed(2)})`);
if (/color-mix|\binset:/.test(css)) throw new Error('В оформлении остались правила, которых нет в старых браузерах');
css += `\n/* старые браузеры без aspect-ratio */\n@supports not (aspect-ratio: 1) { .pl-grid .tc-cv { height: 0; padding-top: 100%; } }\n`;
fs.writeFileSync(path.join(out, 'styles.css'), css);
const fonts = path.join(root, '..', 'src', 'renderer', 'fonts');
for (const f of fs.readdirSync(fonts)) fs.copyFileSync(path.join(fonts, f), path.join(out, 'fonts', f));
console.log('www готов');
