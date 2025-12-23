# 📹 OREC - Screen Recorder

<p align="center">
  <img src="docs/images/logo.png" alt="OREC Logo" width="120"/>
</p>

<p align="center">
  <b>Aplikasi Screen Recorder Android Modern dengan UI Premium</b>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-green?style=flat-square" alt="Platform"/>
  <img src="https://img.shields.io/badge/Min%20SDK-24-blue?style=flat-square" alt="Min SDK"/>
  <img src="https://img.shields.io/badge/Target%20SDK-35-blue?style=flat-square" alt="Target SDK"/>
  <img src="https://img.shields.io/badge/Language-Kotlin-purple?style=flat-square" alt="Language"/>
  <img src="https://img.shields.io/badge/License-MIT-yellow?style=flat-square" alt="License"/>
</p>

---

## 📖 Deskripsi

**OREC** adalah aplikasi screen recorder untuk Android yang dibangun menggunakan Kotlin murni. Aplikasi ini menggunakan MediaProjection API untuk menangkap layar, MediaCodec untuk encoding hardware H.264, dan MediaMuxer untuk menghasilkan file MP4 berkualitas tinggi.

### ✨ Fitur Utama

- 🎬 **Rekam Layar HD** - Rekam layar dengan resolusi hingga 1080p
- ⚡ **Hardware Encoding** - Menggunakan encoder hardware untuk performa optimal
- 🎤 **Opsi Audio** - Pilihan tanpa audio, mikrofon, atau audio internal (Android 10+)
- ⚙️ **Pengaturan Fleksibel** - Atur resolusi, frame rate, dan bitrate sesuai kebutuhan
- 🌓 **Mode Gelap/Terang** - UI otomatis menyesuaikan tema sistem
- 💫 **Animasi Modern** - Pulse effect dan transisi yang halus
- 📱 **Android 15 Ready** - Mendukung Android versi terbaru

---

## 📸 Screenshot

| Main Screen | Recording | Settings |
|:-----------:|:---------:|:--------:|
| ![Main](docs/images/main_screen.png) | ![Recording](docs/images/recording.png) | ![Settings](docs/images/settings.png) |

---

## 🚀 Cara Instalasi

### Prasyarat

- Android Studio Hedgehog atau lebih baru
- JDK 17 atau lebih baru
- Android SDK dengan API Level 35
- Perangkat Android dengan minimum API 24 (Android 7.0)

### Clone Repository

```bash
git clone https://github.com/LuckyArch/screen-recorder-app.git
cd screen-recorder-app
```

### Build APK

**Via Android Studio:**
1. Buka project di Android Studio
2. Sync Gradle (File > Sync Project with Gradle Files)
3. Pilih Build > Build Bundle(s) / APK(s) > Build APK(s)
4. APK tersedia di `app/build/outputs/apk/debug/`

**Via Command Line:**
```bash
# Windows
.\gradlew.bat assembleDebug

# Linux/Mac
./gradlew assembleDebug
```

---

## 📁 Struktur Project

```
OREC/
├── app/
│   ├── src/main/
│   │   ├── java/com/orec/recorder/
│   │   │   ├── engine/              # Core recording logic
│   │   │   │   ├── RecordingConfiguration.kt
│   │   │   │   ├── AudioCaptureManager.kt
│   │   │   │   └── ScreenRecorderEngine.kt
│   │   │   ├── service/             # Background service
│   │   │   │   └── RecorderService.kt
│   │   │   └── ui/                  # User interface
│   │   │       ├── MainActivity.kt
│   │   │       └── SettingsActivity.kt
│   │   └── res/                     # Resources
│   │       ├── layout/              # XML layouts
│   │       ├── drawable/            # Icons & backgrounds
│   │       ├── values/              # Colors, strings, themes
│   │       └── values-night/        # Dark mode resources
│   └── build.gradle.kts             # App-level build config
├── docs/                            # Dokumentasi
├── build.gradle.kts                 # Project-level build config
├── settings.gradle.kts              # Gradle settings
└── README.md                        # File ini
```

---

## ⚙️ Konfigurasi

### Mengubah Pengaturan Default

Buka file `app/src/main/res/values/strings.xml` untuk mengubah nilai default:

```xml
<!-- Default Settings -->
<string name="default_resolution">1920x1080</string>
<string name="default_fps">30</string>
<string name="default_bitrate">8000000</string>
<string name="default_audio_source">none</string>
```

### Mengubah Warna Tema

**Mode Terang:** `app/src/main/res/values/colors.xml`
**Mode Gelap:** `app/src/main/res/values-night/colors.xml`

```xml
<!-- Primary Colors -->
<color name="primaryColor">#00C853</color>
<color name="primaryColorDark">#00A844</color>
<color name="accentColor">#00E676</color>

<!-- Background Gradient -->
<color name="gradientStart">#1A1A2E</color>
<color name="gradientMiddle">#16213E</color>
<color name="gradientEnd">#0F3460</color>
```

### Mengubah Nama Aplikasi

Edit `app/src/main/res/values/strings.xml`:

```xml
<string name="app_name">OREC</string>
```

---

## 🏗️ Arsitektur

Aplikasi menggunakan arsitektur yang sederhana namun terstruktur:

```
┌─────────────────┐
│   MainActivity  │  ← UI Layer
└────────┬────────┘
         │ binds
         ▼
┌─────────────────┐
│ RecorderService │  ← Foreground Service
└────────┬────────┘
         │ uses
         ▼
┌─────────────────┐
│ScreenRecorder  │  ← Recording Engine
│     Engine      │
└────────┬────────┘
         │ uses
         ▼
┌─────────────────┐
│ AudioCapture    │  ← Audio Handler
│    Manager      │
└─────────────────┘
```

### Komponen Utama

| Komponen | Fungsi |
|----------|--------|
| `MainActivity` | Menampilkan UI utama dengan tombol rekam dan timer |
| `SettingsActivity` | Halaman pengaturan resolusi, FPS, bitrate, audio |
| `RecorderService` | Foreground service untuk menjalankan rekaman |
| `ScreenRecorderEngine` | Core logic: MediaProjection, MediaCodec, MediaMuxer |
| `AudioCaptureManager` | Menangkap audio dari mikrofon atau internal |
| `RecordingConfiguration` | Data class untuk menyimpan konfigurasi |

---

## 📋 Permissions yang Digunakan

| Permission | Keterangan |
|------------|------------|
| `RECORD_AUDIO` | Untuk merekam audio dari mikrofon |
| `FOREGROUND_SERVICE` | Untuk menjalankan service di foreground |
| `FOREGROUND_SERVICE_MEDIA_PROJECTION` | Khusus Android 14+ untuk screen capture |
| `POST_NOTIFICATIONS` | Untuk menampilkan notifikasi saat merekam |

---

## 🛠️ Teknologi yang Digunakan

- **Kotlin** - Bahasa pemrograman utama
- **MediaProjection API** - Untuk menangkap tampilan layar
- **MediaCodec** - Hardware encoder untuk H.264 video
- **MediaMuxer** - Untuk menghasilkan file MP4
- **MediaStore API** - Untuk menyimpan video (Android 10+)
- **Material Design 3** - Komponen UI modern
- **ViewBinding** - Type-safe view access
- **AndroidX** - Library support terbaru

---

## 🤝 Kontribusi

Kontribusi sangat diterima! Silakan:

1. Fork repository ini
2. Buat branch fitur (`git checkout -b fitur/FiturBaru`)
3. Commit perubahan (`git commit -m 'Menambahkan fitur baru'`)
4. Push ke branch (`git push origin fitur/FiturBaru`)
5. Buat Pull Request

---

## 📄 Lisensi

Project ini dilisensikan di bawah **MIT License** - lihat file [LICENSE](LICENSE) untuk detail.

---

## 👨‍💻 Author

**LuckyArch**

---

## 📞 Support

Jika menemukan bug atau punya saran, silakan buat [Issue](https://github.com/LuckyArch/screen-recorder-app/issues) baru.

---

<p align="center">
  Made with ❤️ using Kotlin
</p>
