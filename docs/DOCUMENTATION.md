# 📚 Dokumentasi Lengkap OREC Screen Recorder

Dokumen ini berisi penjelasan detail tentang cara kerja aplikasi OREC Screen Recorder, termasuk penjelasan setiap komponen, cara mengkustomisasi, dan panduan troubleshooting.

---

## 📑 Daftar Isi

1. [Pendahuluan](#pendahuluan)
2. [Persyaratan Sistem](#persyaratan-sistem)
3. [Panduan Instalasi](#panduan-instalasi)
4. [Penjelasan Komponen](#penjelasan-komponen)
5. [Konfigurasi dan Kustomisasi](#konfigurasi-dan-kustomisasi)
6. [Panduan Penggunaan](#panduan-penggunaan)
7. [Troubleshooting](#troubleshooting)
8. [FAQ](#faq)

---

## Pendahuluan

### Apa itu OREC?

OREC adalah aplikasi screen recorder (perekam layar) untuk perangkat Android. Aplikasi ini memungkinakan pengguna untuk merekam aktivitas layar mereka dan menyimpannya sebagai file video MP4.

### Mengapa OREC Dibuat?

OREC dikembangkan untuk menyediakan solusi screen recording yang:
- **Open Source** - Kode sumber terbuka dan dapat dimodifikasi
- **Ringan** - Tidak membutuhkan library pihak ketiga yang besar
- **Modern** - Menggunakan API terbaru dan mendukung Android 15
- **Kustomisasi** - Mudah diubah sesuai kebutuhan developer

### Teknologi yang Digunakan

| Teknologi | Versi | Kegunaan |
|-----------|-------|----------|
| Kotlin | 1.9.20 | Bahasa pemrograman utama |
| AndroidX | Latest | Library support modern |
| MediaProjection API | - | Menangkap tampilan layar |
| MediaCodec | - | Encoding video H.264 |
| MediaMuxer | - | Membuat file MP4 |
| Material Design 3 | - | Komponen UI |

---

## Persyaratan Sistem

### Untuk Development

| Komponen | Minimum | Direkomendasikan |
|----------|---------|------------------|
| Android Studio | Hedgehog (2023.1.1) | Ladybug (2024.2.1) |
| JDK | 17 | 21 |
| RAM | 8 GB | 16 GB |
| Disk Space | 10 GB | 20 GB |

### Untuk Pengguna

| Komponen | Minimum | Direkomendasikan |
|----------|---------|------------------|
| Android Version | 7.0 (API 24) | 13+ (API 33+) |
| RAM | 2 GB | 4 GB |
| Storage | 50 MB (app) | 500 MB+ (untuk rekaman) |

---

## Panduan Instalasi

### Langkah 1: Clone Repository

Buka terminal atau command prompt, lalu jalankan:

```bash
git clone https://github.com/LuckyArch/screen-recorder-app.git
```

Perintah ini akan mengunduh seluruh kode sumber ke folder `screen-recorder-app`.

### Langkah 2: Buka di Android Studio

1. Buka Android Studio
2. Pilih **File** > **Open**
3. Navigasi ke folder `screen-recorder-app`
4. Klik **OK**

### Langkah 3: Sync Gradle

Setelah project terbuka, Android Studio akan otomatis melakukan sync Gradle. Jika tidak:

1. Klik ikon **Sync Project with Gradle Files** di toolbar
2. Atau pilih **File** > **Sync Project with Gradle Files**

Tunggu hingga proses selesai. Ini mungkin memakan waktu beberapa menit tergantung kecepatan internet.

### Langkah 4: Build dan Run

1. Sambungkan perangkat Android via USB
2. Aktifkan **USB Debugging** di perangkat
3. Pilih perangkat di dropdown toolbar
4. Klik tombol **Run** (ikon play hijau)

---

## Penjelasan Komponen

### 1. RecordingConfiguration.kt

**Lokasi:** `app/src/main/java/com/orec/recorder/engine/RecordingConfiguration.kt`

**Fungsi:** Data class yang menyimpan konfigurasi rekaman.

**Properti:**

| Properti | Tipe | Default | Keterangan |
|----------|------|---------|------------|
| `videoWidth` | Int | 1920 | Lebar video dalam pixel |
| `videoHeight` | Int | 1080 | Tinggi video dalam pixel |
| `frameRate` | Int | 30 | Frame per second (FPS) |
| `videoBitrate` | Int | 8000000 | Bitrate video dalam bps |
| `audioSource` | AudioSourceType | NONE | Sumber audio |

**AudioSourceType:**
- `NONE` - Tanpa audio
- `MICROPHONE` - Rekam dari mikrofon
- `INTERNAL` - Rekam audio internal (Android 10+)

---

### 2. ScreenRecorderEngine.kt

**Lokasi:** `app/src/main/java/com/orec/recorder/engine/ScreenRecorderEngine.kt`

**Fungsi:** Komponen inti yang menangani proses rekaman layar.

**Alur Kerja:**

```
startRecording()
    │
    ├── setupOutputFile()      → Membuat file output
    │
    ├── setupVideoEncoder()    → Inisialisasi MediaCodec
    │
    ├── setupVirtualDisplay()  → Membuat virtual display
    │
    ├── setupAudioCapture()    → Inisialisasi audio (jika diaktifkan)
    │
    └── startEncoderLoop()     → Mulai encoding loop
```

**Method Utama:**

| Method | Parameter | Return | Keterangan |
|--------|-----------|--------|------------|
| `setConfiguration()` | RecordingConfiguration | void | Set konfigurasi rekaman |
| `startRecording()` | MediaProjection, Int | Boolean | Mulai rekaman |
| `stopRecording()` | - | void | Hentikan rekaman |
| `isRecording()` | - | Boolean | Cek status rekaman |

**Callback:**
- `onRecordingStarted` - Dipanggil saat rekaman dimulai
- `onRecordingStopped` - Dipanggil saat rekaman selesai (dengan path file)
- `onRecordingError` - Dipanggil saat terjadi error

---

### 3. AudioCaptureManager.kt

**Lokasi:** `app/src/main/java/com/orec/recorder/engine/AudioCaptureManager.kt`

**Fungsi:** Menangani capture audio dari mikrofon atau audio internal.

**Cara Kerja:**

1. Inisialisasi AudioRecord dengan parameter audio
2. Inisialisasi MediaCodec untuk encoding AAC
3. Jalankan thread untuk membaca audio
4. Encode data audio ke format AAC
5. Kirim data ke callback untuk di-mux ke file

**Method Utama:**

| Method | Return | Keterangan |
|--------|--------|------------|
| `startMicrophoneCapture()` | Boolean | Mulai capture dari mikrofon |
| `startInternalAudioCapture()` | Boolean | Mulai capture audio internal |
| `stopCapture()` | void | Hentikan capture |

---

### 4. RecorderService.kt

**Lokasi:** `app/src/main/java/com/orec/recorder/service/RecorderService.kt`

**Fungsi:** Foreground service yang menjalankan rekaman di background.

**Mengapa Foreground Service?**

Android mengharuskan penggunaan foreground service untuk operasi yang:
- Berjalan di background dalam waktu lama
- Memerlukan akses ke hardware (kamera, mikrofon)
- Tidak boleh di-kill oleh sistem

**Notification:**

Service menampilkan notifikasi persisten dengan:
- Judul: "OREC Recording"
- Deskripsi: "Recording in progress..."
- Action Button: "Stop" untuk menghentikan rekaman

**Konstanta Penting:**

```kotlin
ACTION_START_RECORDING  // Action untuk memulai rekaman
ACTION_STOP_RECORDING   // Action untuk menghentikan rekaman
NOTIFICATION_ID = 1001  // ID notifikasi
```

---

### 5. MainActivity.kt

**Lokasi:** `app/src/main/java/com/orec/recorder/ui/MainActivity.kt`

**Fungsi:** Activity utama yang menampilkan UI untuk kontrol rekaman.

**UI Elements:**

| Element | ID | Fungsi |
|---------|-----|--------|
| Record Button | `recordButton` | Tombol untuk mulai/stop rekaman |
| Timer Text | `recordingTimerText` | Menampilkan durasi rekaman |
| Status Text | `recordingStatusText` | Menampilkan status (Idle/Recording) |
| Settings Button | `settingsButton` | Navigasi ke halaman settings |
| Pulse Ring | `pulseRing` | Animasi pulse saat merekam |

**Lifecycle:**

```
onCreate()  → Inisialisasi UI, permission handler
onStart()   → Bind ke RecorderService
onResume()  → Update tampilan settings
onStop()    → Unbind dari service
onDestroy() → Cleanup timer dan animasi
```

---

### 6. SettingsActivity.kt

**Lokasi:** `app/src/main/java/com/orec/recorder/ui/SettingsActivity.kt`

**Fungsi:** Activity untuk mengatur konfigurasi rekaman.

**Settings yang Tersedia:**

| Setting | Opsi | Default |
|---------|------|---------|
| Resolution | 1920x1080, 1280x720, 854x480, 640x360 | 1920x1080 |
| Frame Rate | 60, 30, 24, 15 FPS | 30 |
| Bitrate | 12, 8, 5, 2 Mbps | 8 Mbps |
| Audio Source | None, Microphone, Internal | None |

**Penyimpanan:**

Settings disimpan menggunakan `SharedPreferences` dengan key:
- `resolution` - String (contoh: "1920x1080")
- `fps` - String (contoh: "30")
- `bitrate` - String (contoh: "8000000")
- `audio_source` - String (contoh: "microphone")

---

## Konfigurasi dan Kustomisasi

### Mengubah Warna Aplikasi

#### Warna Primer

Buka `app/src/main/res/values/colors.xml`:

```xml
<color name="primaryColor">#00C853</color>    <!-- Hijau -->
<color name="primaryColorDark">#00A844</color>
<color name="accentColor">#00E676</color>
```

Ubah nilai hex sesuai keinginan. Contoh untuk warna biru:

```xml
<color name="primaryColor">#2196F3</color>
<color name="primaryColorDark">#1976D2</color>
<color name="accentColor">#64B5F6</color>
```

#### Gradient Background

```xml
<color name="gradientStart">#1A1A2E</color>
<color name="gradientMiddle">#16213E</color>
<color name="gradientEnd">#0F3460</color>
```

#### Mode Gelap

Edit file terpisah di `app/src/main/res/values-night/colors.xml`.

---

### Mengubah Nama Aplikasi

Edit `app/src/main/res/values/strings.xml`:

```xml
<string name="app_name">OREC</string>
```

Ganti "OREC" dengan nama yang diinginkan.

---

### Mengubah Package Name

1. Buka `app/build.gradle.kts`
2. Ubah `applicationId`:
   ```kotlin
   applicationId = "com.orec.recorder"  // Ganti ini
   ```
3. Rename folder di `app/src/main/java/` sesuai package baru
4. Update semua import statement

---

### Mengubah Icon Aplikasi

1. Siapkan icon dalam format PNG (512x512 px direkomendasikan)
2. Gunakan Android Studio:
   - Klik kanan pada `res` > **New** > **Image Asset**
   - Pilih icon source
   - Sesuaikan padding dan background
   - Klik **Finish**

---

### Menambah Opsi Resolusi

Edit `app/src/main/res/values/strings.xml`:

```xml
<string-array name="resolution_options">
    <item>1920 x 1080 (Full HD)</item>
    <item>1280 x 720 (HD)</item>
    <item>854 x 480</item>
    <item>640 x 360</item>
    <!-- Tambahkan opsi baru di sini -->
    <item>2560 x 1440 (2K)</item>
</string-array>
```

Kemudian update array di `SettingsActivity.kt`:

```kotlin
private val resolutionValues = arrayOf(
    "1920x1080", 
    "1280x720", 
    "854x480", 
    "640x360",
    "2560x1440"  // Tambahkan ini
)
```

---

## Panduan Penggunaan

### Memulai Rekaman

1. Buka aplikasi OREC
2. Atur settings jika diperlukan (tap ikon gear)
3. Tap tombol hijau besar di tengah layar
4. Izinkan permission jika diminta:
   - **Record Audio** - Jika audio diaktifkan
   - **Start Recording** - Untuk screen capture
5. Rekaman akan dimulai dengan timer berjalan

### Menghentikan Rekaman

**Cara 1:** Tap tombol merah di aplikasi

**Cara 2:** Tap "Stop" di notifikasi

### Lokasi File Rekaman

File rekaman tersimpan di:
```
Internal Storage/Movies/OREC/
```

Format nama file: `OREC_YYYYMMDD_HHMMSS.mp4`

---

## Troubleshooting

### Rekaman Langsung Berhenti

**Penyebab:** 
- Resolusi terlalu tinggi untuk device
- RAM tidak cukup

**Solusi:**
1. Turunkan resolusi ke 720p atau 480p
2. Turunkan frame rate ke 24 atau 15 FPS
3. Tutup aplikasi lain yang berjalan

---

### Audio Tidak Terekam

**Penyebab:**
- Permission RECORD_AUDIO tidak diberikan
- Audio source disetel ke "None"

**Solusi:**
1. Cek Settings > Apps > OREC > Permissions
2. Aktifkan permission Microphone
3. Di settings OREC, pilih audio source "Microphone"

---

### Internal Audio Tidak Tersedia

**Penyebab:**
Internal audio capture hanya tersedia di Android 10 keatas.

**Solusi:**
Gunakan opsi "Microphone" sebagai alternatif.

---

### File Tidak Tersimpan

**Penyebab:**
- Storage penuh
- Permission storage tidak diberikan

**Solusi:**
1. Cek space storage yang tersedia
2. Untuk Android 9 kebawah, berikan permission Storage

---

## FAQ

### Q: Apakah aplikasi ini gratis?

A: Ya, OREC sepenuhnya gratis dan open source di bawah lisensi MIT.

### Q: Apakah ada watermark?

A: Tidak, rekaman tidak memiliki watermark.

### Q: Berapa lama bisa merekam?

A: Tidak ada batasan durasi. Hanya dibatasi oleh storage yang tersedia.

### Q: Apakah bisa merekam dengan suara game?

A: Ya, gunakan opsi "Internal Audio" (Android 10+) untuk merekam suara sistem/game.

### Q: Kenapa resolusi maksimal 720p?

A: Untuk kompatibilitas device yang lebih luas. Anda bisa mengubah kode untuk mengaktifkan resolusi lebih tinggi.

### Q: Apakah support Android 15?

A: Ya, aplikasi sudah di-update untuk mendukung Android 15 (API 35).

---

## Penutup

Terima kasih telah menggunakan OREC Screen Recorder. Jika menemukan bug atau memiliki saran, silakan buat Issue di GitHub repository.

**Happy Recording! 🎬**
