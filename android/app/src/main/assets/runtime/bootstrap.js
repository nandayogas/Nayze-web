// Bootstrap Node.js yang dijalankan di dalam aplikasi Nayze Studio.
// Tahap spike: hanya membuktikan Node hidup dan bisa merespons.
const http = require('http');

const PORT = 4317;

const server = http.createServer((req, res) => {
  if (req.url === '/health') {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({
      ok: true,
      node: process.version,
      platform: process.platform,
      arch: process.arch,
      pid: process.pid,
    }));
    return;
  }
  res.writeHead(404);
  res.end();
});

server.listen(PORT, '127.0.0.1', () => {
  console.log('Nayze runtime siap di 127.0.0.1:' + PORT);
});
