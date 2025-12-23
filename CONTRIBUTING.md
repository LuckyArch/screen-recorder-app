# Panduan Kontribusi OREC

Terima kasih telah tertarik untuk berkontribusi pada project OREC! 🎉

## Cara Berkontribusi

### Melaporkan Bug

1. Cek apakah bug sudah dilaporkan di [Issues](https://github.com/LuckyArch/screen-recorder-app/issues)
2. Jika belum, buat issue baru dengan template berikut:
   - **Deskripsi Bug:** Jelaskan bug yang terjadi
   - **Langkah Reproduksi:** Langkah untuk mereproduksi bug
   - **Expected Behavior:** Apa yang seharusnya terjadi
   - **Actual Behavior:** Apa yang sebenarnya terjadi
   - **Device Info:** Model HP, versi Android, versi app
   - **Screenshot/Video:** Jika memungkinkan

### Mengusulkan Fitur

1. Buat issue baru dengan label `enhancement`
2. Jelaskan fitur yang diusulkan
3. Jelaskan mengapa fitur tersebut berguna
4. Berikan contoh penggunaan jika ada

### Mengirim Pull Request

1. **Fork** repository ini
2. **Clone** fork Anda:
   ```bash
   git clone https://github.com/USERNAME/screen-recorder-app.git
   ```
3. **Buat branch** untuk fitur/fix Anda:
   ```bash
   git checkout -b fitur/nama-fitur
   ```
4. **Lakukan perubahan** dan commit:
   ```bash
   git commit -m "Menambahkan fitur X"
   ```
5. **Push** ke fork Anda:
   ```bash
   git push origin fitur/nama-fitur
   ```
6. Buat **Pull Request** ke repository utama

## Standar Kode

### Kotlin Style Guide

- Gunakan **4 spasi** untuk indentasi (bukan tab)
- Nama class menggunakan **PascalCase**
- Nama variable dan function menggunakan **camelCase**
- Nama konstanta menggunakan **SCREAMING_SNAKE_CASE**
- Maksimal **120 karakter** per baris

### Struktur Commit Message

```
<type>: <subject>

<body>
```

**Type:**
- `feat` - Fitur baru
- `fix` - Perbaikan bug
- `docs` - Perubahan dokumentasi
- `style` - Formatting, tanpa perubahan logic
- `refactor` - Refactoring kode
- `test` - Menambah atau memperbaiki test
- `chore` - Maintenance

**Contoh:**
```
feat: Menambahkan opsi resolusi 4K

Menambahkan opsi resolusi 3840x2160 di settings
untuk device yang mendukung.
```

## Struktur Project

```
app/src/main/
├── java/com/orec/recorder/
│   ├── engine/       # Logic rekaman
│   ├── service/      # Background service
│   └── ui/           # Activities
└── res/
    ├── layout/       # XML layouts
    ├── drawable/     # Drawables & icons
    └── values/       # Strings, colors, themes
```

## Testing

Sebelum submit PR, pastikan:

1. ✅ App bisa di-build tanpa error
2. ✅ Fitur baru berfungsi dengan baik
3. ✅ Tidak ada regresi pada fitur yang ada
4. ✅ Sudah ditest di minimal 2 versi Android berbeda

## Pertanyaan?

Jika ada pertanyaan, silakan buat issue dengan label `question`.

---

Sekali lagi, terima kasih atas kontribusinya! 🙏
