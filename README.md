# JefzYT

Aplikasi Android ringan untuk menonton YouTube **tanpa iklan**, berbasis WebView (m.youtube.com).

## Fitur
- Blokir iklan: domain iklan diblokir di level jaringan, iklan video otomatis di-skip, banner/iklan feed disembunyikan
- Putar di latar: video tetap jalan saat aplikasi diminimize (tombol Back tidak menutup aplikasi)
- Fullscreen landscape + Picture-in-Picture (saat fullscreen lalu tekan Home)
- **Tema**: Putih, Gelap, Hitam, dan *Glasses Blur Water* (kaca transparan + blur nuansa air)
- **Pengaturan**: tombol ⚙ melayang di tepi layar (bisa digeser) untuk on/off tiap fitur: blokir iklan jaringan, skip iklan video, sembunyikan banner, bersihkan data iklan, putar di latar, Picture-in-Picture, Back = minimize
- Login akun Google (riwayat, langganan, playlist tetap ada)
- Buka link YouTube / youtu.be dan "Bagikan" dari aplikasi lain langsung ke JefzYT

## Build otomatis (GitHub Actions)
1. Buat repo baru di GitHub, upload semua isi folder ini (termasuk folder `.github`).
2. Setiap push ke branch `main`, workflow **Build & Release APK** jalan otomatis.
3. Setelah ±5 menit, APK muncul di tab **Releases** (`JefzYT-v1.0.N.apk`).
4. Bisa juga dijalankan manual: tab **Actions → Build & Release APK → Run workflow**.

Pastikan di **Settings → Actions → General → Workflow permissions** dipilih **Read and write permissions**.

## Keystore (tanda tangan APK)
Repo ini menyertakan `keystore/jefzyt.jks` (password `jefzyt123`) supaya semua versi punya tanda tangan sama dan bisa di-update tanpa uninstall.

Kalau repo publik dan ingin lebih aman, buat keystore sendiri lalu isi secrets di **Settings → Secrets → Actions**:
`KEYSTORE_BASE64` (hasil `base64 -w0 file.jks`), `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Workflow otomatis memakai secrets jika ada.

## Catatan
Workflow tidak lagi memakai `android-actions/setup-android` (gagal: *Failed to find package 'tools'*); SDK bawaan runner ubuntu-latest dipakai langsung.

YouTube sering mengubah situsnya; kalau ada iklan baru yang lolos, update selector di `app/src/main/assets/adblock.js` atau daftar di `AdBlocker.java`, lalu push — APK baru otomatis dirilis.
