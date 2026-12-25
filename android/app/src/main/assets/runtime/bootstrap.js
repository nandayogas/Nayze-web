// Bootstrap Node.js di dalam aplikasi Nayze Studio.
// Endpoint:
//   /health         status Node
//   /install?pkg=X  pasang paket npm X ke project uji, dijalankan in-process
const http = require('http');
const path = require('path');
const fs = require('fs');

const PORT = 4317;
const FILES = process.env.NAYZE_FILES || process.cwd();
const NPM_DIR = path.join(FILES, 'runtime', 'npm');
const PROJECT_DIR = path.join(FILES, 'projects', 'spike');
const CACHE_DIR = path.join(FILES, 'npm-cache');

function send(res, code, body) {
  res.writeHead(code, { 'Content-Type': 'application/json' });
  res.end(JSON.stringify(body));
}

async function install(pkgName) {
  if (!fs.existsSync(path.join(NPM_DIR, 'package.json'))) {
    throw new Error('npm belum ikut dikemas di aplikasi.');
  }
  const Arborist = require(path.join(NPM_DIR, 'node_modules', '@npmcli', 'arborist'));

  fs.mkdirSync(PROJECT_DIR, { recursive: true });
  const pkgJson = path.join(PROJECT_DIR, 'package.json');
  if (!fs.existsSync(pkgJson)) {
    fs.writeFileSync(pkgJson, JSON.stringify({ name: 'spike', version: '0.0.0', private: true }, null, 2));
  }

  const started = Date.now();
  const arb = new Arborist({
    path: PROJECT_DIR,
    cache: CACHE_DIR,
    progress: false,
    audit: false,
    fund: false,
  });
  await arb.reify({ add: [pkgName] });

  const modulesDir = path.join(PROJECT_DIR, 'node_modules');
  const installed = fs.existsSync(modulesDir) ? fs.readdirSync(modulesDir) : [];
  return { ok: true, pkg: pkgName, ms: Date.now() - started, installed: installed.length };
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://127.0.0.1');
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
      const pkg = url.searchParams.get('pkg');
      if (!pkg) return send(res, 400, { ok: false, error: 'parameter pkg wajib diisi' });
      return send(res, 200, await install(pkg));
    }
    return send(res, 404, { ok: false, error: 'tidak ditemukan' });
  } catch (e) {
    return send(res, 500, {
      ok: false,
      error: String((e && e.message) || e),
      stack: String((e && e.stack) || '').split('\n').slice(0, 6).join('\n'),
    });
  }
});

server.listen(PORT, '127.0.0.1', () => {
  console.log('Nayze runtime siap di 127.0.0.1:' + PORT);
});
