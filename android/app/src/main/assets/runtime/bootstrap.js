// Bootstrap Node.js di dalam aplikasi Nayze Studio.
// Endpoint:
//   /health                          status Node
//   /install?pkg=a,b&dir=/abs/path   pasang paket npm ke folder project
//   /vite/start?dir=/abs/path        jalankan Vite dev server in-process
const http = require('http');
const path = require('path');
const fs = require('fs');
const Module = require('module');

const PORT = 4317;
const VITE_PORT = 5173;
const FILES = process.env.NAYZE_FILES || process.cwd();
const NPM_DIR = path.join(FILES, 'runtime', 'npm');
const SPIKE_DIR = path.join(FILES, 'projects', 'spike');
const CACHE_DIR = path.join(FILES, 'npm-cache');

let viteServer = null;
let esbuildMain = null;
let esbuildReady = null;
let shimInstalled = false;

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
  const started = Date.now();
  const arb = new Arborist({
    path: dir,
    cache: CACHE_DIR,
    progress: false,
    audit: false,
    fund: false,
    ignoreScripts: true,
  });
  const modulesDir = path.join(dir, 'node_modules');
  // Install sebelumnya gagal di tengah jalan jika lock file tersembunyi belum ada.
  if (fs.existsSync(modulesDir) && !fs.existsSync(path.join(modulesDir, '.package-lock.json'))) {
    fs.rmSync(modulesDir, { recursive: true, force: true });
  }
  // Skrip install (postinstall) butuh shell 'sh', yang tidak tersedia di Android.
  await arb.reify({ add: specs, ignoreScripts: true });
  const installed = fs.existsSync(modulesDir) ? fs.readdirSync(modulesDir).length : 0;
  return { ok: true, specs, ms: Date.now() - started, installed };
}

// esbuild normal memakai binary native lewat child_process, yang tidak didukung.
// Semua require('esbuild') dialihkan ke esbuild-wasm yang berjalan di dalam proses.
function installEsbuildShim() {
  if (shimInstalled) return;
  const original = Module._resolveFilename;
  Module._resolveFilename = function (request, parent, ...rest) {
    if (request === 'esbuild' && esbuildMain) return esbuildMain;
    return original.call(this, request, parent, ...rest);
  };
  shimInstalled = true;
}

async function getEsbuild() {
  if (!esbuildReady) {
    const esb = require(esbuildMain);
    esbuildReady = esb.initialize({ worker: false }).then(() => esb);
  }
  return esbuildReady;
}

async function startVite(dir) {
  const viteMain = path.join(dir, 'node_modules', 'vite');
  if (!fs.existsSync(path.join(viteMain, 'package.json'))) {
    throw new Error('vite belum terpasang di folder project ini.');
  }
  esbuildMain = path.join(dir, 'node_modules', 'esbuild-wasm', 'lib', 'main.js');
  if (!fs.existsSync(esbuildMain)) {
    throw new Error('esbuild-wasm belum terpasang di folder project ini.');
  }
  installEsbuildShim();
  await getEsbuild();

  if (viteServer) {
    await viteServer.close();
    viteServer = null;
  }
  const vite = require(viteMain);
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

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://127.0.0.1');
  const dirParam = url.searchParams.get('dir') || SPIKE_DIR;
  try {
    if (url.pathname === '/health') {
      return send(res, 200, {
        ok: true,
        node: process.version,
        platform: process.platform,
        arch: process.arch,
        pid: process.pid,
      });
    }
    if (url.pathname === '/install') {
      const specs = (url.searchParams.get('pkg') || '').split(',').map(s => s.trim()).filter(Boolean);
      if (specs.length === 0) return send(res, 400, { ok: false, error: 'parameter pkg wajib diisi' });
      return send(res, 200, await install(specs, dirParam));
    }
    if (url.pathname === '/vite/start') {
      return send(res, 200, await startVite(dirParam));
    }
    return send(res, 404, { ok: false, error: 'tidak ditemukan' });
  } catch (e) {
    return send(res, 500, {
      ok: false,
      error: String((e && e.message) || e),
      code: e && e.code ? String(e.code) : undefined,
      cmd: e && e.cmd ? String(e.cmd) : undefined,
      path: e && e.path ? String(e.path) : undefined,
      stack: String((e && e.stack) || '').split('\n').slice(0, 10).join('\n'),
    });
  }
});

server.listen(PORT, '127.0.0.1', () => {
  console.log('Nayze runtime siap di 127.0.0.1:' + PORT);
});
