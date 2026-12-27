# NetPulse — Monitor Lalu Lintas WiFi & Data (Android)

Aplikasi Android modern, ringan, dan **aman** untuk memantau lalu lintas **WiFi** dan **Data Seluler** secara **real-time** serta menyajikan statistik pemakaian **per Jam**, **Harian**, dan **Mingguan** — **tanpa izin sensitif (*Akses Penggunaan*) dan bebas blokir *Restricted Setting* di Android 13/14/15/16!**

---

## Unduh APK

[![Download APK](https://img.shields.io/badge/Download-NetPulse%20v1.1.0-06B6D4?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ibnushaq-sudo/netpulse-android/releases/latest)

1. Buka halaman **[Releases](https://github.com/ibnushaq-sudo/netpulse-android/releases/latest)**
2. Unduh file **`NetPulse-v1.1.0-release.apk`** (atau **`NetPulse-latest.apk`**)
3. Buka file APK di HP Android Anda (izinkan *Pasang dari sumber tidak dikenal* jika diminta)
4. Langsung pakai — **tidak perlu membuka Akses Penggunaan atau izin berisiko lainnya!**

---

## Mengapa NetPulse v1.1.0 Lebih Aman?

Pada Android 13+, aplikasi yang dipasang lewat file APK diblokir dari izin sensitif seperti **`PACKAGE_USAGE_STATS` (*Apps with access to usage*)** dengan pesan *"Controlled by restricted setting / App was denied access"*.

Mulai **v1.1.0**, NetPulse **menghapus sepenuhnya** izin `PACKAGE_USAGE_STATS` dan `QUERY_ALL_PACKAGES`, lalu beralih ke metode yang **100% aman dan ramah privasi**:

- Menggunakan API resmi kernel Android **`TrafficStats`** (hanya membaca total byte perangkat — **tidak bisa** melihat aplikasi apa yang Anda buka, layar, atau info finansial).
- Menyimpan riwayat per jam, harian, dan mingguan ke **database SQLite lokal** di dalam HP Anda.
- Dilengkapi **layanan latar belakang hemat baterai (`TrafficMonitorService`)** yang merekam pemakaian 24/7 dan mendeteksi *reboot* HP secara otomatis agar data tidak hilang atau terhitung ganda.
- Bahkan saat aplikasi ditutup, selisih trafik sejak checkpoint terakhir tetap dihitung otomatis ketika aplikasi dibuka kembali.

---

## Fitur Utama

- **Beranda (Live Monitor)**
  - Kecepatan **Download & Upload real-time** (`B/s`, `KB/s`, `MB/s`) dengan grafik *sparkline* 30 detik terakhir
  - Indikator koneksi aktif (**WiFi**, **Data Seluler**, **Offline**) + badge **Mode Aman**
  - Diagram *donut* pemakaian **Tercatat Hari Ini** (WiFi vs Data) dan tren dibanding kemarin
  - **Total Sejak HP Nyala (Boot)** + uptime dan **Sesi Aplikasi Saat Ini**

- **Statistik (Jam / Harian / Mingguan)**
  - **Per Jam** — 24 jam terakhir
  - **Harian** — 7 hari terakhir
  - **Mingguan** — 8 minggu terakhir
  - Filter cepat: **Semua | WiFi | Data**
  - Grafik batang bertumpuk interaktif (ketuk batang untuk melihat rincian *Download*, *Upload*, *WiFi*, dan *Data*)

- **Pengaturan & Privasi**
  - Ringkasan pemakaian **30 hari terakhir**
  - Kontrol **Rekam Statistik 24/7** & **Aktif Saat HP Menyala**
  - Pilihan tema tampilan: **Gelap**, **Terang**, dan **Ikuti Sistem**
  - Tombol **Reset Riwayat Lokal**

---

## Izin Aplikasi (Semua Non-Sensitif)

| Izin | Fungsi |
| --- | --- |
| `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` | Mendeteksi status koneksi aktif (WiFi / Data Seluler). |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | Layanan perekam latar belakang hemat baterai (bisa dimatikan kapan saja). |
| `POST_NOTIFICATIONS` *(opsional)* | Menampilkan notifikasi kecepatan real-time di bilah notifikasi. |
| `RECEIVE_BOOT_COMPLETED` | Melanjutkan perekaman otomatis setelah HP restart jika fitur diaktifkan. |

---

## Build dari Source

```bash
# Jalankan unit test
./gradlew testReleaseUnitTest

# Build APK Release
./gradlew assembleRelease
```

File APK akan dihasilkan di `app/build/outputs/apk/release/NetPulse-v1.1.0-release.apk`.
