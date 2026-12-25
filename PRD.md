# PRD: Nayze Studio Android

Versi 1.1 (rapi) · Target: MVP v0.1 · Min Android 10 (API 29)

## 1. Ringkasan

Nayze Studio adalah aplikasi Android untuk membuat, mengedit, menjalankan, dan menguji website langsung dari HP. Semua berjalan lokal di perangkat: tanpa Termux, laptop, VPS, atau cloud.

## 2. Target pengguna

- Solo developer dan freelancer yang ingin coding dari HP.
- Pelajar web development.
- Power user yang butuh dev server dan package manager di mobile.

## 3. Ruang lingkup per versi

| Versi | Isi |
|---|---|
| v0.1 | Fondasi Node embedded, project dari template (Blank, Vite Vanilla/React/Vue, Express), package manager, dev server in-process, preview WebView, editor dasar |
| v0.2 | Console dan network inspector, redaksi secret, E2E testing (CDP) dengan report |
| v0.3 | Environment manager (Keystore), production build, export ZIP |
| v0.4 | Test recorder, git, import ZIP, adapter framework tambahan |
| v1.0 | Deploy (Vercel, Netlify), database lokal SQLite, optimasi APK, audit keamanan |

Next.js dan Astro masuk kategori eksperimental dan tidak termasuk acceptance criteria v0.1.

## 4. Spike wajib sebelum fase 2

Sebelum fitur dibangun, tiga hal harus dibuktikan di perangkat Android fisik:

1. npm install berjalan di dalam nodejs-mobile tanpa child_process. Jika gagal, pilih installer in-process alternatif dan catat keputusannya di TECHNICAL_DECISIONS.md.
2. Vite createServer() berjalan in-process dan HMR bekerja di WebView.
3. CDP terhubung ke WebView Android (dibutuhkan untuk v0.2).

Hasil spike menentukan apakah rencana lanjut.

## 5. Fitur per modul

### 5.1 Project
- Buat dari template, rename, hapus, duplikasi, dan buka.
- Import dan export ZIP.
- Disimpan di files/projects/<nama>/.

### 5.2 Runtime dan package manager
- Node.js embedded. Komunikasi native dan Node lewat bridge.
- Cari paket di npm registry, lalu install, uninstall, dan update.
- Progress real-time, log error, retry, dan cache paket.
- Input hanya lewat UI, tanpa terminal.

### 5.3 Dev server dan preview
- Server berjalan in-process (Vite createServer; Express in-process).
- Port dipilih otomatis, preview di http://127.0.0.1:PORT.
- HMR, serta start, stop, dan restart dari aplikasi dan notifikasi.
- Foreground service dan WakeLock agar server tetap hidup di background.

### 5.4 Editor
- CodeMirror 6 di WebView untuk HTML, CSS, JS, TS, JSX, TSX, JSON, dan Markdown.
- Multi-file tab, file explorer, cari dan ganti, auto-save, format dengan Prettier.

### 5.5 Console dan network (v0.2)
- Tangkap console.log, warn, error, uncaught error, fetch, dan XHR.
- Tampilkan log server: startup, HMR, build, dan install.
- Redaksi otomatis untuk *_KEY, *_SECRET, *_TOKEN, dan *_PASSWORD di layar dan report.

### 5.6 E2E testing (v0.2)
- Engine: CDP ke WebView, dengan JS injection sebagai cadangan.
- Langkah: buka URL, klik, isi form, tunggu elemen atau URL, assert visible, text, attribute, console, dan network, serta jalankan JS.
- Hasil per langkah: PASS, FAIL, atau SKIPPED, beserta durasi, screenshot saat gagal, dan riwayat run.
- Playwright penuh bukan syarat MVP.

### 5.7 Environment dan secret (v0.3)
- CRUD env per project, dienkripsi AES-256 dengan Android Keystore.
- Nilai disamarkan. Menampilkan nilai perlu konfirmasi.
- Injeksi lewat process.env sebelum entry module dijalankan.

### 5.8 Build production (v0.3)
- npm run build lewat Node API in-process, preview hasil build, dan export ZIP.
- Prioritas framework: Vite, React via Vite, Vue via Vite.

## 6. Arsitektur

| Lapisan | Teknologi |
|---|---|
| UI | Kotlin, Jetpack Compose |
| Runtime | nodejs-mobile, versi Node ditentukan setelah spike |
| Editor dan preview | CodeMirror 6, Android WebView |
| Testing | CDP dan JS injection |
| Storage | App-private storage, metadata di Room (SQLite) |
| Secret | Android Keystore dan EncryptedSharedPreferences |
| Background | Foreground Service |

Batasan runtime: tidak memakai child_process (spawn dan fork), stdin, atau cluster.

Versi Node: Node 18 sudah end-of-life. Versi final dipilih berdasarkan dukungan nodejs-mobile dan keamanan dependensi, lalu dicatat di TECHNICAL_DECISIONS.md.

## 7. Non-functional

| Kategori | Requirement |
|---|---|
| Min SDK | API 29 (Android 10) |
| Target SDK | API 35 |
| Arsitektur | ARM64 dulu |
| Ukuran APK | Di bawah 150 MB |
| Performa | Preview di bawah 3 detik. Install template Vite di bawah 2 menit (target uji, bukan jaminan untuk semua perangkat) |
| Offline | Coding, preview, dan testing offline. npm install butuh internet |
| Distribusi | APK langsung, GitHub Releases, atau F-Droid |

## 8. Risiko

| Risiko | Mitigasi |
|---|---|
| npm tidak berjalan di nodejs-mobile | Spike di fase 1, siapkan installer alternatif |
| Dukungan framework | Vite dan Express dulu, Next.js eksperimental |
| Service dimatikan Android | Foreground service, recovery, panduan battery optimization |
| CDP ke WebView sulit | Validasi koneksi debugging sejak awal |
| APK terlalu besar | Filter ABI dan optimasi runtime |
| RAM terbatas | Single process dan pemantauan memori |
| Secret bocor ke log | Redaksi di semua jalur output |

## 9. Acceptance criteria

### v0.1
- Membuat project Vite dari template, lalu membuka, mengedit, dan menyimpan file.
- Node embedded berjalan dan bridge berfungsi.
- Dependensi terpasang dengan progress yang terlihat.
- Server Vite in-process bisa start, stop, dan restart, dengan port otomatis.
- WebView menampilkan localhost, HMR dan refresh bekerja.
- APK dibangun, diinstal, dan berjalan tanpa Termux.

### v0.2
- console.log dan console.error tertangkap, dan log server tampil.
- Test runner bisa membuka URL, klik, dan assert visible, dengan hasil PASS atau FAIL.

### v0.3
- Env tersimpan terenkripsi dan tidak bocor ke log.
- Build production berhasil, bisa dipreview dan di-export.

## 10. Aturan development

1. Jangan membuat UI sebagai pengganti fitur yang belum berfungsi.
2. Jangan memakai mock data untuk mengklaim fitur sudah selesai.
3. Jangan memakai child_process sebagai fondasi runtime.
4. Framework dianggap kompatibel hanya setelah diuji.
5. Setiap fitur wajib punya implementasi dan pengujian.
6. Fitur fase sebelumnya tidak boleh rusak.
7. APK harus bisa dibangun dan diuji secara berkala.

Dokumen wajib di repo: PROJECT_STATE.md, DEVELOPMENT_LOG.md, ARCHITECTURE.md, TECHNICAL_DECISIONS.md, NEXT_TASK.md, dan TEST_REPORT.md.

## 11. Keputusan terbuka

- Versi Node final, setelah spike.
- Apakah Next.js masuk roadmap v0.x atau tetap eksperimental.
- Kebijakan distribusi: APK langsung atau F-Droid.
