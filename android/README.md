# Nayze Studio (Android)

Aplikasi Android untuk membuat, mengedit, menjalankan, dan menguji website langsung dari HP. Versi saat ini: **0.5.3** (versionCode 8).

## Status saat ini

Sudah berfungsi dan diuji di HP:
- Project dari template Blank dan Vite Vanilla, disimpan permanen di folder aplikasi (`projects/<nama>/` dan `projects.json`).
- Editor dengan simpan otomatis.
- Install paket npm per project. Daftar paket dibaca dari `package.json` di folder project.
- Preview di `127.0.0.1:5173`, dengan Muat ulang.
- Vite Vanilla dengan HMR: perubahan muncul tanpa Muat ulang.
- Console dengan redaksi secret untuk `*_KEY`, `*_SECRET`, `*_TOKEN`, `*_PASSWORD`.
- Env manager: tambah, ubah, dan hapus variabel. Nilai tersembunyi dan butuh konfirmasi sebelum ditampilkan.
- E2E sebagai uji awal: buka URL, klik `button.btn`, cek `#app h1` terlihat. Dijalankan lewat injeksi JavaScript di WebView Preview.
- Runtime Node.js 18.20.4 berjalan di dalam aplikasi. Server runtime hanya menerima `dir` di dalam folder project.

Belum berfungsi atau ditunda:
- **Vite React**: gagal dijalankan, ditunda.
- **CDP ke WebView**: socket DevTools tidak terbentuk saat diuji. Penyebabnya belum diketahui. Kode spike ada di `bootstrap.js` (endpoint `/cdp/targets`) tapi tidak dipakai.
- **E2E**: hanya memeriksa keberadaan dan klik, belum memeriksa efek klik atau teks elemen. Selektor masih tetap, belum bisa diatur dari UI.
- **Build production**: tombol masih dinonaktifkan.
- **Penyimpanan env**: masih plaintext di `env.json`. Enkripsi dengan Android Keystore dijadwalkan di v0.3.

## Cara build APK

Tidak perlu Android Studio. Saat folder `android/` di-push ke `main`, workflow `.github/workflows/android.yml` membangun APK debug otomatis. Hasilnya ada di tab Actions, run terakhir, Artifacts, `nayze-studio-debug-apk`.

Untuk build lokal dengan Android Studio: buka folder `android/`, lalu jalankan Build, Build APK.

## Catatan teknis

- `libnode.so` (arm64) ada di `app/src/main/jniLibs/`. Hanya arm64 yang didukung.
- npm 10.8.3 diunduh saat CI, karena Node 18 tidak mendukung npm 11.
- Build debug membuka WebView untuk debugging. Build rilis tidak.
- `NodeRuntimeStub` masih ada di `NodeRuntime.kt` sebagai cadangan, dan tidak dipakai saat aplikasi berjalan normal.

## Langkah berikutnya

1. Menentukan penyebab CDP gagal, atau memutuskan untuk menghapusnya.
2. Vite React: uji ulang setelah runtime dan dependency-nya dipahami.
3. v0.3: build production, export ZIP, dan enkripsi env dengan Keystore.
