# PRD: Nayze Studio Android

Versi 1.3 · Target: MVP v0.1 selesai, v0.2 ditutup sebagian · Min Android 10 (API 29)

## Perubahan dari v1.2

- v0.1 dinyatakan selesai berdasarkan uji di HP. Checklist acceptance ditandai sesuai hasil uji.
- v0.2 ditutup sebagian. Vite Vanilla dengan HMR sudah berhasil. E2E berjalan lewat injeksi JavaScript, bukan CDP.
- Vite React dan CDP ditunda ke tahap berikutnya.
- Paket npm sekarang per project, dibaca dari `package.json`.

## Perubahan dari v1.1

- Vite dan HMR dipindah ke v0.2. Runtime Node di HP belum terbukti mendukung Vite (regex Unicode dan dependency native belum lolos).
- Preview MVP memakai server statis sederhana untuk project HTML, CSS, dan JavaScript.
- Linux (proot) dipertimbangkan setelah MVP, untuk Vite, React, dan Next.js.

## 1. Ringkasan

Nayze Studio adalah aplikasi Android untuk membuat, mengedit, menjalankan, dan menguji website langsung dari HP, tanpa Termux, laptop, VPS, atau cloud.

## 2. Target pengguna

- Solo developer dan freelancer yang ingin coding dari HP.
- Pelajar web development.
- Power user yang butuh package manager dan preview di mobile.

## 3. Ruang lingkup per versi

| Versi | Isi |
|---|---|
| v0.1 (MVP) | Project dari template Blank dan HTML/JS, editor dengan simpan otomatis, npm install lewat UI, preview statis, console dengan redaksi secret, env manager |
| v0.2 | Vite dev server dengan HMR (Vanilla selesai, React ditunda), E2E testing (injeksi JavaScript selesai sebagai uji awal, CDP ditunda) |
| v0.3 | Build production statis, export ZIP, penyimpanan terenkripsi (Keystore) |
| v0.4 | Test recorder, git, import ZIP |
| v1.0 | Deploy, database lokal SQLite |
| Setelah v1.0 | Linux di dalam proot untuk React dan Next.js yang butuh Node lengkap |

## 4. Status saat ini

Sudah terbukti di HP:
- Node.js 18.20.4 berjalan di dalam aplikasi (nodejs-mobile).
- npm install berjalan di dalam Node tanpa child_process. Paket tersimpan per project.
- Project ditulis ke penyimpanan aplikasi.
- Vite Vanilla berjalan dengan HMR di HP.
- E2E awal lulus: buka URL, klik `button.btn`, cek `#app h1` terlihat.

Belum terbukti di HP:
- Vite React. Gagal dijalankan, ditunda.
- CDP ke WebView. Socket DevTools tidak terbentuk. Ditunda.
- Preview project React atau Next.js.

## 5. Acceptance criteria v0.1

- [x] Membuat project Blank dari template. (Template HTML/JS tidak ada di daftar; yang dipakai Blank dan Vite Vanilla.)
- [x] Membuka, mengedit, dan menyimpan file. Perubahan tersimpan otomatis.
- [x] Install paket npm dari Tools, dengan status yang benar.
- [x] Tombol Jalankan menyajikan project di Preview lewat `127.0.0.1:5173`.
- [x] Console menampilkan log runtime dan error, dengan secret tersamarkan.
- [x] Env manager: nilai tersembunyi dan butuh konfirmasi sebelum ditampilkan. Tambah, ubah, dan hapus variabel.
- [x] APK bisa dibangun di CI dan dipasang tanpa Termux.

## 6. Keputusan arsitektur

- Dependency Vite (esbuild) diganti esbuild-wasm di level package, karena esbuild native butuh child_process.
- Skrip install paket dimatikan (`ignoreScripts`), karena butuh shell `sh`.
- Regex Unicode yang ditolak runtime diganti dengan padanan setara sebelum dimuat.
- Versi Node 18 sudah EOL. Versi runtime final dievaluasi ulang sebelum v0.2.

## 7. Risiko

| Risiko | Mitigasi |
|---|---|
| Runtime tidak mendukung fitur JavaScript modern | Preview statis di MVP, evaluasi runtime sebelum v0.2 |
| Paket npm tertentu butuh skrip install | Skrip dimatikan, paket diuji satu per satu |
| Service dimatikan Android | Foreground service dan pemulihan di tahap berikutnya |
| Ukuran APK | Asset npm dikemas oleh CI, target di bawah 150 MB |

## 8. Aturan development

1. Jangan membuat UI sebagai pengganti fitur yang belum berfungsi.
2. Jangan memakai mock data untuk mengklaim fitur selesai.
3. Setiap fitur wajib punya implementasi dan uji di perangkat nyata.
4. Framework dianggap kompatibel hanya setelah diuji di HP.
