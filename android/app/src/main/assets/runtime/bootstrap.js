// Bootstrap Node.js di dalam aplikasi Nayze Studio (CommonJS).
// Endpoint:
//   /health                          status Node
//   /install?pkg=a,b&dir=/abs/path   pasang paket npm ke folder project (tanpa skrip install)
//   /vite/start?dir=/abs/path        jalankan Vite dev server in-process
const http = require('http');
const net = require('net');
const path = require('path');
const fs = require('fs');
const { pathToFileURL } = require('url');

const PORT = 4317;
const VITE_PORT = 5173;
const FILES = process.env.NAYZE_FILES || process.cwd();
const NPM_DIR = path.join(FILES, 'runtime', 'npm');
const SPIKE_DIR = path.join(FILES, 'projects', 'spike');
const CACHE_DIR = path.join(FILES, 'npm-cache');

let viteServer = null;
let esbuildReady = null;

function send(res, code, body) {
  res.writeHead(code, { 'Content-Type': 'application/json' });
  res.end(JSON.stringify(body));
}

function ensureProjectDir(dir) {
  fs.mkdirSync(dir, { recursive: true });
  const pkgJson = path.join(dir, 'package.json');
  if (!fs.existsSync(pkgJson)) {
    fs.writeFileSync(pkgJson, JSON.stringify({
      name: path.basename(dir),
      version: '0.0.0',
      private: true,
    }, null, 2));
  }
}

async function install(specs, dir) {
  if (!fs.existsSync(path.join(NPM_DIR, 'package.json'))) {
    throw new Error('npm belum ikut dikemas di aplikasi.');
  }
  const Arborist = require(path.join(NPM_DIR, 'node_modules', '@npmcli', 'arborist'));
  ensureProjectDir(dir);
  const modulesDir = path.join(dir, 'node_modules');
  // Install sebelumnya gagal di tengah jalan jika lock file tersembunyi belum ada.
  if (fs.existsSync(modulesDir) && !fs.existsSync(path.join(modulesDir, '.package-lock.json'))) {
    fs.rmSync(modulesDir, { recursive: true, force: true });
  }
  const started = Date.now();
  // Skrip install (postinstall) butuh shell 'sh' yang tidak ada di Android, jadi dimatikan.
  const arb = new Arborist({
    path: dir,
    cache: CACHE_DIR,
    progress: false,
    audit: false,
    fund: false,
    ignoreScripts: true,
  });
  await arb.reify({ add: specs, save: true, ignoreScripts: true });
  const installed = fs.existsSync(modulesDir) ? fs.readdirSync(modulesDir).length : 0;
  return { ok: true, specs, ms: Date.now() - started, installed };
}

const IDENT = /^[A-Za-z_$][A-Za-z0-9_$]*$/;

// Mengganti package 'esbuild' (binary native, butuh child_process) dengan esbuild-wasm.
// Penggantian dilakukan di field "exports" package, sehingga berlaku untuk require maupun import ESM.
function redirectEsbuild(projectDir, esb) {
  const esbuildDir = path.join(projectDir, 'node_modules', 'esbuild');
  const pjPath = path.join(esbuildDir, 'package.json');
  if (!fs.existsSync(pjPath)) {
    throw new Error('esbuild belum terpasang di folder project ini.');
  }
  const wasmMain = path.join(projectDir, 'node_modules', 'esbuild-wasm', 'lib', 'main.js');
  const shimDir = path.join(esbuildDir, 'nayze-shim');
  fs.mkdirSync(shimDir, { recursive: true });

  const target = JSON.stringify(wasmMain);
  fs.writeFileSync(
    path.join(shimDir, 'index.cjs'),
    'module.exports = require(' + target + ');\n',
  );

  // Ekspor ESM harus dideklarasikan satu per satu, jadi dibuat dari daftar ekspor esbuild-wasm.
  const names = Object.keys(esb).filter(n => IDENT.test(n) && n !== 'default');
  const lines = [
    "import { createRequire } from 'module';",
    'const esb = createRequire(import.meta.url)(' + target + ');',
    ...names.map(n => 'export const ' + n + ' = esb.' + n + ';'),
    'export default esb;',
  ];
  fs.writeFileSync(path.join(shimDir, 'index.mjs'), lines.join('\n') + '\n');

  const pj = JSON.parse(fs.readFileSync(pjPath, 'utf8'));
  pj.main = './nayze-shim/index.cjs';
  pj.exports = {
    '.': {
      import: './nayze-shim/index.mjs',
      require: './nayze-shim/index.cjs',
    },
  };
  fs.writeFileSync(pjPath, JSON.stringify(pj, null, 2));
  return names.length;
}

// Regex yang ditolak mesin JavaScript (V8 10.2) di runtime ini, dengan padanan yang setara.
// \p{Surrogate} adalah alias General_Category untuk Cs, jadi hasilnya identik.
const REGEX_FIXES = [[/(\\+)p\{Surrogate\}/g, '$1p{Cs}']];

function patchUnsupportedRegex(root) {
  let patched = 0;
  const walk = (dir) => {
    for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
      if (entry.name === '.bin') continue;
      const full = path.join(dir, entry.name);
      if (entry.isDirectory()) {
        walk(full);
      } else if (/\.(c|m)?js$/.test(entry.name)) {
        const src = fs.readFileSync(full, 'utf8');
        if (!src.includes('Surrogate}')) continue;
        let out = src;
        for (const [re, rep] of REGEX_FIXES) out = out.replace(re, rep);
        if (out !== src) {
          fs.writeFileSync(full, out);
          patched++;
        }
      }
    }
  };
  if (fs.existsSync(root)) walk(root);
  return patched;
}

async function startVite(dir) {
  const viteEntry = path.join(dir, 'node_modules', 'vite', 'dist', 'node', 'index.js');
  if (!fs.existsSync(viteEntry)) {
    throw new Error('vite belum terpasang di folder project ini.');
  }
  const wasmMain = path.join(dir, 'node_modules', 'esbuild-wasm', 'lib', 'main.js');
  if (!fs.existsSync(wasmMain)) {
    throw new Error('esbuild-wasm belum terpasang di folder project ini.');
  }

  const esb = require(wasmMain);
  if (!esbuildReady) esbuildReady = esb.initialize({ worker: false });
  await esbuildReady;

  const exported = redirectEsbuild(dir, esb);
  console.log('esbuild diganti esbuild-wasm (' + exported + ' ekspor).');
  const fixed = patchUnsupportedRegex(path.join(dir, 'node_modules'));
  console.log('Kompatibilitas regex: ' + fixed + ' file diperbaiki.');

  if (viteServer) {
    await viteServer.close();
    viteServer = null;
  }
  // Vite 5 hanya ESM, sehingga harus dimuat dengan import() dinamis.
  const vite = await import(pathToFileURL(viteEntry).href);
  viteServer = await vite.createServer({
    root: dir,
    configFile: false,
    clearScreen: false,
    logLevel: 'info',
    server: {
      host: '127.0.0.1',
      port: VITE_PORT,
      strictPort: true,
    },
  });
  await viteServer.listen();
  return { ok: true, url: 'http://127.0.0.1:' + VITE_PORT };
}

// Preview MVP: server statis untuk project HTML, CSS, dan JavaScript (tanpa Vite).
const PREVIEW_PORT = 5173;
let previewServer = null;
const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.htm': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
  '.gif': 'image/gif',
  '.ico': 'image/x-icon',
  '.txt': 'text/plain; charset=utf-8',
};

function startPreview(dir) {
  return new Promise((resolve, reject) => {
    if (!fs.existsSync(path.join(dir, 'index.html'))) {
      return reject(new Error('index.html tidak ditemukan di folder project.'));
    }
    if (previewServer) {
      previewServer.close();
      previewServer = null;
    }
    const root = path.resolve(dir);
    const srv = http.createServer((req, res) => {
      let rel;
      try {
        rel = decodeURIComponent(new URL(req.url, 'http://127.0.0.1').pathname);
      } catch (e) {
        res.writeHead(400);
        return res.end();
      }
      if (rel.endsWith('/')) rel += 'index.html';
      const file = path.resolve(root, '.' + rel);
      // Cegah akses ke luar folder project.
      if (file !== root && !file.startsWith(root + path.sep)) {
        res.writeHead(403);
        return res.end();
      }
      fs.readFile(file, (err, data) => {
        if (err) {
          res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
          return res.end('Tidak ditemukan: ' + rel);
        }
        res.writeHead(200, {
          'Content-Type': MIME[path.extname(file).toLowerCase()] || 'application/octet-stream',
          'Cache-Control': 'no-store',
        });
        res.end(data);
      });
    });
    srv.on('error', reject);
    srv.listen(PREVIEW_PORT, '127.0.0.1', () => {
      previewServer = srv;
      resolve({ ok: true, url: 'http://127.0.0.1:' + PREVIEW_PORT });
    });
  });
}

// Build production statis. Persiapan sama dengan dev server, tanpa membuka port.
// Minify dimatikan dulu, karena minify memakai esbuild dan belum diuji di runtime ini.
async function buildVite(dir) {
  const viteEntry = path.join(dir, 'node_modules', 'vite', 'dist', 'node', 'index.js');
  if (!fs.existsSync(viteEntry)) {
    throw new Error('vite belum terpasang di folder project ini.');
  }
  const wasmMain = path.join(dir, 'node_modules', 'esbuild-wasm', 'lib', 'main.js');
  if (!fs.existsSync(wasmMain)) {
    throw new Error('esbuild-wasm belum terpasang di folder project ini.');
  }
  const esb = require(wasmMain);
  if (!esbuildReady) esbuildReady = esb.initialize({ worker: false });
  await esbuildReady;
  redirectEsbuild(dir, esb);
  patchUnsupportedRegex(path.join(dir, 'node_modules'));

  const vite = await import(pathToFileURL(viteEntry).href);
  await vite.build({
    root: dir,
    configFile: false,
    logLevel: 'warn',
    build: { outDir: 'dist', emptyOutDir: true, minify: false },
  });

  const distDir = path.join(dir, 'dist');
  const files = [];
  const walk = d => {
    for (const e of fs.readdirSync(d, { withFileTypes: true })) {
      const full = path.join(d, e.name);
      if (e.isDirectory()) walk(full);
      else files.push(path.relative(distDir, full));
    }
  };
  walk(distDir);
  return { ok: true, outDir: distDir, files };
}

// Spike CDP: WebView membuka socket DevTools abstrak bernama webview_devtools_remote_<pid>.
// Permintaan HTTP biasa ke socket itu mengembalikan daftar target (/json/list).
function cdpGet(reqPath) {
  const sockPath = '\0webview_devtools_remote_' + process.pid;
  return new Promise((resolve, reject) => {
    const sock = net.connect({ path: sockPath });
    const chunks = [];
    let done = false;
    const finish = () => {
      if (done) return;
      done = true;
      const raw = Buffer.concat(chunks).toString('utf8');
      const i = raw.indexOf('\r\n\r\n');
      resolve({
        ok: true,
        socket: sockPath.replace('\0', '@'),
        status: raw.split('\r\n')[0] || '(tanpa respons)',
        body: i >= 0 ? raw.slice(i + 4) : raw,
      });
    };
    sock.setTimeout(5000);
    sock.on('connect', () => {
      sock.write('GET ' + reqPath + ' HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n');
    });
    sock.on('data', d => chunks.push(d));
    sock.on('end', finish);
    sock.on('close', finish);
    sock.on('timeout', () => { sock.destroy(); if (!done) { done = true; reject(new Error('timeout ke socket DevTools')); } });
    sock.on('error', e => { if (!done) { done = true; reject(e); } });
  });
}

// Folder project hanya boleh berada di dalam FILES/projects. Permintaan dari
// aplikasi lain di HP ke 127.0.0.1 tidak boleh menjangkau path lain.
const PROJECTS_ROOT = path.resolve(FILES, 'projects');

function projectDirOrThrow(raw) {
  if (!raw) {
    const err = new Error('parameter dir wajib diisi');
    err.statusCode = 400;
    throw err;
  }
  const resolved = path.resolve(raw);
  if (!resolved.startsWith(PROJECTS_ROOT + path.sep)) {
    const err = new Error('dir di luar folder project');
    err.statusCode = 403;
    throw err;
  }
  return resolved;
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://127.0.0.1');
  try {
    const needsDir = url.pathname === '/install' || url.pathname === '/preview/start' || url.pathname === '/vite/start' || url.pathname === '/vite/build';
    const dirParam = needsDir ? projectDirOrThrow(url.searchParams.get('dir')) : null;
    if (url.pathname === '/health') {
      return send(res, 200, {
        ok: true,
        node: process.version,
        platform: process.platform,
        arch: process.arch,
        pid: process.pid,
      });
    }
    if (url.pathname === '/vite/build') {
      return send(res, 200, await buildVite(dirParam));
    }
    if (url.pathname === '/cdp/targets') {
      return send(res, 200, await cdpGet('/json/list'));
    }
    if (url.pathname === '/install') {
      const specs = (url.searchParams.get('pkg') || '').split(',').map(s => s.trim()).filter(Boolean);
      if (specs.length === 0) return send(res, 400, { ok: false, error: 'parameter pkg wajib diisi' });
      return send(res, 200, await install(specs, dirParam));
    }
    if (url.pathname === '/preview/start') {
      return send(res, 200, await startPreview(dirParam));
    }
    if (url.pathname === '/vite/start') {
      return send(res, 200, await startVite(dirParam));
    }
    return send(res, 404, { ok: false, error: 'tidak ditemukan' });
  } catch (e) {
    return send(res, (e && e.statusCode) || 500, {
      ok: false,
      error: String((e && e.message) || e),
      code: e && e.code ? String(e.code) : undefined,
      cmd: e && e.cmd ? String(e.cmd) : undefined,
      path: e && e.path ? String(e.path) : undefined,
      stack: String((e && e.stack) || '').split('\n').slice(0, 10).join('\n'),
    });
  }
});

// Laporan kemampuan runtime: konfigurasi build Node dan dukungan Intl serta regex Unicode.
function runtimeReport() {
  const vars = (process.config && process.config.variables) || {};
  const keys = ['v8_enable_i18n_support', 'node_use_icu', 'icu_small', 'icu_data_in'];
  const cfg = keys.filter(k => k in vars).map(k => k + '=' + vars[k]).join(' ') || '(tidak tersedia)';
  let intl = 'tidak ada';
  try { intl = new Intl.DateTimeFormat('en').resolvedOptions().locale; } catch (e) { intl = 'gagal: ' + e.message; }
  let regex = 'ok';
  try { new RegExp('\\p{L}', 'u'); } catch (e) { regex = 'gagal: ' + e.message; }
  console.log('Runtime ' + process.version + ' | ' + cfg + ' | Intl=' + intl + ' | regex \\p{L}=' + regex);
}

server.listen(PORT, '127.0.0.1', () => {
  console.log('Nayze runtime siap di 127.0.0.1:' + PORT);
  runtimeReport();
});
