# NetPulse — Monitor Lalu Lintas WiFi & Data (Android)

Aplikasi Android modern dan sederhana untuk memantau lalu lintas **WiFi** dan **Data Seluler** secara **real-time** serta menyajikan statistik pemakaian **per Jam**, **Harian**, dan **Mingguan**.

Dibangun secara native menggunakan **Kotlin**, **Jetpack Compose**, dan **Material 3** sehingga ringan, cepat, dan hemat baterai.

---

## Unduh APK

[![Download APK](https://img.shields.io/badge/Download-NetPulse%20APK-06B6D4?style=for-the-badge&logo=android&logoColor=white)](https://github.com/ibnushaq-sudo/netpulse-android/releases/latest)

1. Buka halaman **[Releases](https://github.com/ibnushaq-sudo/netpulse-android/releases/latest)**
2. Unduh file **`NetPulse-v1.0.0-release.apk`**
3. Buka file APK di HP Android Anda (izinkan *Pasang aplikasi dari sumber tidak dikenal* jika diminta)
4. Selesai! Bisa langsung digunakan untuk Android **8.0 (Oreo)** ke atas

> **Catatan keamanan:** APK rilis langsung ini ditandatangani dengan *debug/sideload signing key* Android agar dapat langsung dipasang tanpa error *unsigned package*. Jika ingin didistribusikan ke Google Play Store, ganti konfigurasi signing dengan keystore rilis pribadi Anda.

---

## Fitur Utama

- **Beranda (Live Monitor)**
  - Kecepatan **Download & Upload real-time** (`B/s`, `KB/s`, `MB/s`) menggunakan `TrafficStats`
  - Grafik **sparkline** halus untuk 30 detik terakhir
  - Indikator status koneksi aktif (**WiFi**, **Data Seluler**, **Offline**) beserta estimasi bandwidth
  - Ringkasan pemakaian **Hari Ini** dengan diagram *donut* perbandingan WiFi vs Data & tren dibanding kemarin
  - Penghitung **Sesi Aktif** yang langsung berjalan bahkan sebelum izin tambahan diberikan

- **Statistik (Jam / Harian / Mingguan)**
  - **Per Jam** — 24 jam terakhir
  - **Harian** — 7 hari terakhir
  - **Mingguan** — 8 minggu terakhir
  - Filter cepat: **Semua** | **WiFi** | **Data**
  - Grafik batang bertumpuk interaktif — **ketuk batang mana saja** untuk melihat rincian *Download*, *Upload*, *WiFi*, dan *Data*
  - Ringkasan **Total**, **Rata-rata**, **Puncak**, dan **Rincian Waktu** lengkap

- **Aplikasi & Pengaturan**
  - Daftar **aplikasi dengan pemakaian data terbesar** (Hari Ini, 7 Hari, 30 Hari) lengkap dengan ikon dan rasio WiFi vs Data
  - Pilihan tema tampilan: **Gelap**, **Terang**, dan **Ikuti Sistem**
  - Status izin **Akses Penggunaan** dan informasi versi aplikasi

---

## Izin yang Dibutuhkan

- `ACCESS_NETWORK_STATE` & `ACCESS_WIFI_STATE`: mendeteksi jenis jaringan aktif (WiFi / Data Seluler).
- `PACKAGE_USAGE_STATS` (**Akses Penggunaan**): diperlukan oleh Android untuk membaca statistik riwayat lalu lintas per jam, harian, mingguan, dan per aplikasi melalui `NetworkStatsManager`.
  - Anda cukup menekan tombol **"Buka Pengaturan Izin"** di dalam aplikasi dan mengaktifkan **NetPulse**.
- `QUERY_ALL_PACKAGES`: menampilkan nama dan ikon aplikasi pada daftar konsumsi data per aplikasi.

*NetPulse tidak mengirim data pribadi Anda ke server mana pun — seluruh statistik diproses langsung secara lokal di perangkat Anda.*

---

## Build dari Source

### Prasyarat
- JDK 17+
- Android SDK Platform 35

### Perintah Build
```bash
# Jalankan unit test
./gradlew testReleaseUnitTest

# Build APK Release
./gradlew assembleRelease
```

Hasil APK akan tersedia di:
```
app/build/outputs/apk/release/NetPulse-v1.0.0-release.apk
```

---

## Struktur Proyek

```text
app/src/main/java/com/ibnushaq/netpulse/
├── MainActivity.kt                  # Navigasi utama & launcher izin
├── NetPulseApp.kt                   # Inisialisasi store, monitor & repository
├── data/
│   ├── Models.kt                    # Data models & UI state
│   ├── FormatUtils.kt               # Format byte, kecepatan & tanggal (ID)
│   ├── BucketAggregator.kt          # Agregasi bucket jam/hari/minggu (unit-tested)
│   ├── LocalTrafficStore.kt         # Cache delta jam aktif & preferensi tema
│   ├── TrafficMonitor.kt            # Monitor real-time TrafficStats
│   └── NetworkStatsRepository.kt    # Query NetworkStatsManager (riwayat & per-app)
└── ui/
    ├── NetPulseViewModel.kt         # Pengelola StateFlow & refresh otomatis
    ├── theme/                       # Palet warna modern & tema Material 3
    ├── components/                  # Grafik Canvas interaktif & komponen reusable
    └── screens/                     # Beranda, Statistik, Aplikasi & Pengaturan
```
