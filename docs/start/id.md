# Driver Driver untuk Android

[English](en.md) · [Español](es.md) · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · [Deutsch](de.md) · [Italiano](it.md) · [日本語](ja.md) · [简体中文](zh-Hans.md) · [한국어](ko.md) · **Bahasa Indonesia** · [Русский](ru.md)

Cari driver GPU untuk emulator, ikuti kreatornya di GitHub, dan catat versi yang cocok untuk tiap game.

**[Unduh APK terbaru](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.3](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.3)

> Menu versi 0.9.3 tersedia dalam bahasa Inggris. APK digunakan untuk menginstal Driver Driver. File ZIP atau ADPKG yang kamu pilih di emulator berisi driver.

## Perlu ganti driver?

Kalau tampilan game sudah bagus dan lancar, pakai saja driver sistem. Kalau tekstur hilang atau game sering tertutup sendiri, driver lain mungkin membantu. Pastikan emulator bisa mengimpor driver GPU. Turnip ditujukan untuk GPU Qualcomm Adreno tertentu. Jangan pakai paket Adreno di GPU Mali.

## Coba satu game dulu

1. Di bagian **Assets** di GitHub, unduh dan instal file **.apk**. Aplikasi ini butuh Android 8 atau lebih baru. Beberapa driver butuh versi Android yang lebih baru lagi. Kamu tidak perlu akses root atau akun GitHub.
2. Pilih **Simple** kalau baru pertama kali menggunakan driver atau **Advanced** untuk membandingkan versi. Panduan ini mengajakmu mencoba langsung tombol di aplikasi. Ketuk **Skip** kapan saja untuk melewatinya.

<img src="../screenshots/guide/modes.png" alt="Pilih mode Simple atau Advanced" width="640">

3. Ketuk **Choose a folder**. Di pemilih file Android, buat folder **Drivers** di dalam Dokumen. Buka folder itu, lalu ketuk **Gunakan folder ini** dan **Izinkan**.
4. Periksa GPU dan baca catatan kreator. Kalau ragu, tetap pakai driver sistem. Kalau cocok, unduh satu file ZIP atau ADPKG dan jangan diekstrak.

<img src="../screenshots/guide/simple-start.png" alt="Pilih folder untuk menyimpan driver" width="640">

## Coba satu driver dan kembali ke versi sebelumnya jika perlu

Setelah selesai mengunduh, ketuk **Show install steps**. Di mode lanjutan, buka **My drivers → Install guide**. Catat driver yang sedang dipakai. Buka pengaturan grafis game di emulator, lalu cari **Driver GPU** atau **Driver manager**. Impor dan pilih file tadi. Jalankan ulang game dan coba adegan yang sama.

<img src="../screenshots/guide/install.png" alt="Cek folder dan nama file sebelum membuka emulator" width="640">

Kalau hasilnya lebih buruk, tutup game, pilih **Sistem**, **Default**, atau driver terakhir yang berfungsi, lalu buka lagi game-nya. Driver sistem Android tetap seperti semula.

<img src="../screenshots/guide/switch-back.png" alt="Kembali ke driver terakhir yang berfungsi" width="640">

## Ikuti pembaruan dari kreator

Di mode **Advanced**, selesaikan panduan atau ketuk **Skip**. Buka **Drivers → Creators → Add own** dan ketuk **Continue** jika muncul. Tempel tautan repositori publik GitHub atau ketik `pemilik/repositori`, lalu ketuk **Add source**. Cari file driver di bagian **Releases**. Lewati arsip kode sumber yang dibuat otomatis oleh GitHub.

**[Laporkan masalah](https://github.com/chosen-man/driver-driver/issues/new)** · Sertakan GPU, versi Android, emulator, game, dan nama file driver. Jangan sertakan kode masuk, data pribadi, atau file pribadi.
