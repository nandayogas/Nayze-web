# Nayze Studio (Android)

Kerangka aplikasi Android untuk Nayze Studio, versi 0.1.0.

## Status saat ini

Sudah berfungsi nyata:
- Navigasi lima tab: Beranda, Project, Editor, Preview, Tools.
- Tema gelap dari design-tokens.json dan ikon dari asset pack.
- Project dari template (Vite React, Vite Vue, Express, Blank) dalam penyimpanan memori.
- Editor dengan simpan otomatis.
- Console dengan redaksi secret untuk *_KEY, *_SECRET, *_TOKEN, *_PASSWORD.
- Env manager: nilai disamarkan dan perlu konfirmasi sebelum ditampilkan.
- Preview WebView, yang akan menampilkan halaman begitu URL server tersedia.

Belum berfungsi (menunggu spike nodejs-mobile):
- Install paket npm dan dev server. Saat ini `NodeRuntimeStub` mengembalikan error yang jelas.
- Test E2E dan build production.
- Penyimpanan terenkripsi (Android Keystore) dan database Room. Saat ini data hanya di memori dan hilang saat aplikasi ditutup.

## Cara build APK

Tidak perlu install Android Studio. Setelah folder ini ada di repo GitHub, workflow `.github/workflows/android.yml` akan build APK debug otomatis saat push ke `main`. Hasilnya ada di tab Actions → run terakhir → Artifacts → `nayze-studio-debug-apk`.

Untuk build lokal dengan Android Studio: buka folder `android/`, lalu jalankan Build → Build APK.

## Langkah berikutnya

1. Spike: buktikan `npm install` berjalan di dalam nodejs-mobile tanpa child_process.
2. Ganti `NodeRuntimeStub` dengan implementasi nyata di package `runtime`.
3. Pindahkan penyimpanan project ke `files/projects/` dan metadata ke Room.
