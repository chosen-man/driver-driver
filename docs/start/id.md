# Driver Driver untuk Android

[English](en.md) · [Español](es.md) · [Português (Brasil)](pt-BR.md) · [Français](fr.md) · [Deutsch](de.md) · [Italiano](it.md) · [日本語](ja.md) · [简体中文](zh-Hans.md) · [한국어](ko.md) · **Bahasa Indonesia** · [Русский](ru.md)

Cari driver GPU untuk emulator, ikuti kreatornya di GitHub, dan catat versi yang cocok untuk tiap game. Kamu bisa pakai aplikasi ini di ponsel, tablet, konsol genggam, atau Android TV dengan emulator yang mendukung driver khusus.

**[Unduh APK terbaru](https://github.com/chosen-man/driver-driver/releases/latest)** · [GitHub](../../README.md) · [v0.9.5](https://github.com/chosen-man/driver-driver/releases/tag/v0.9.5)

> APK digunakan untuk menginstal Driver Driver. File ZIP atau ADPKG yang kamu pilih di emulator berisi driver.

## Perlu ganti driver?

Kalau tampilan game sudah bagus dan lancar, pakai saja driver sistem. Kalau tekstur hilang atau game sering tertutup sendiri, driver lain mungkin membantu. Pastikan emulator bisa mengimpor driver GPU. Turnip ditujukan untuk GPU Qualcomm Adreno tertentu. Jangan pakai paket Adreno di GPU Mali.

## Coba satu game dulu

1. Di bagian **Assets** di GitHub, unduh dan instal file **.apk**. Aplikasi ini butuh Android 8 atau lebih baru. Beberapa driver butuh versi Android yang lebih baru lagi. Kamu tidak perlu akses root atau akun GitHub.
2. Ketuk ikon bola dunia untuk memilih bahasa. Pilih <strong>Sederhana</strong> untuk mengikuti panduan atau <strong>Lanjutan</strong> untuk membandingkan versi dan mengikuti kreator. Kamu bisa ganti bahasa di <strong>Setelan → Tampilan → Bahasa</strong>.

<img src="images/id-mode.png" alt="Memilih mode di ponsel" width="210">

Dalam panduan mode <strong>Lanjutan</strong>, buka <strong>Kreator</strong>, pilih kreator yang ingin kamu ikuti, lalu ketuk <strong>Selesai</strong>.

3. Pilih folder yang bisa dibuka dari emulator. Di Android 10 ke atas, opsi <strong>Unduhan → Driver Driver</strong> akan memisahkan file berdasarkan kreator. Kalau pemilih folder tersedia, kamu juga bisa membuat folder di Dokumen.
4. Periksa GPU dan baca catatan kreator. Kalau ragu, tetap pakai driver sistem. Kalau cocok, unduh satu file ZIP atau ADPKG dan jangan diekstrak.

<img src="images/id-home.png" alt="Daftar rilis yang difilter menurut GPU di konsol genggam" width="710">

## Coba satu driver dan kembali ke versi sebelumnya jika perlu

Setelah selesai mengunduh, ketuk <strong>Lihat langkah pemasangan</strong>. Di mode lanjutan, buka <strong>Driver saya → Panduan pemasangan</strong>. Catat driver yang sedang dipakai. Buka pengaturan grafis game di emulator, lalu cari **Driver GPU** atau **Driver manager**. Impor dan pilih file tadi. Jalankan ulang game dan coba adegan yang sama.

Kalau game tidak punya menu driver, periksa pengaturan grafis utama emulator. Perubahan di sana bisa memengaruhi game lain.

<img src="images/id-install.png" alt="Cek folder dan nama file sebelum membuka emulator" width="710">

Kalau hasilnya lebih buruk, tutup game, pilih **Sistem**, **Default**, atau driver terakhir yang berfungsi, lalu buka lagi game-nya. Driver sistem Android tetap seperti semula.

<img src="images/id-recover.png" alt="Kembali ke driver terakhir yang berfungsi" width="710">

## Ikuti pembaruan dari kreator

Di mode <strong>Lanjutan</strong>, selesaikan panduan atau ketuk <strong>Lewati</strong>. Buka <strong>Driver → Kreator → Tambah</strong> dan ketuk <strong>Lanjutkan</strong> jika muncul. Tempel tautan repositori publik GitHub atau ketik `pemilik/repositori`, lalu ketuk <strong>Tambah sumber</strong>. Cari file driver di bagian **Releases**. Lewati arsip kode sumber yang dibuat otomatis oleh GitHub.

## [Eden Autopilot (beta)](../eden-preview.md)

<strong>Lanjutan → Game → Eden Autopilot (beta)</strong>

Fitur opsional ini memerlukan Android 11 atau yang lebih baru dan Eden 0.2.1 versi standar untuk Android. Dengan izin Anda, Driver Driver memeriksa dan menyalin berkas ZIP driver. Anda sendiri yang memilih driver untuk setiap game di Eden. Jika ada masalah, ketuk ikon serangga.

<img src="images/id-autopilot.png" alt="Eden Autopilot (beta) · Coba Autopilot · Nanti saja · Laporkan masalah" width="710">

**[Laporkan masalah](https://github.com/chosen-man/driver-driver/issues/new)** · Sertakan GPU, versi Android, emulator, game, dan nama file driver. Jangan sertakan kode masuk, data pribadi, atau file pribadi.
