# RideCare AI (Tahap 1)

Asisten kendaraan offline: kalkulator BBM, data kendaraan, pengingat perawatan, riwayat pengeluaran, backup dan restore. Tanpa akun, tanpa API berbayar, data hanya di HP.

Belum ada di tahap 1: peta, GPS, rute otomatis, dan AI Mekanik (tahap 2 dan 3).

## Cara memasang lewat HP (tanpa komputer)

### 1. Buat repository
1. Buka github.com di browser HP, masuk ke akun Anda.
2. Ketuk **+** lalu **New repository**.
3. Nama: `RideCare-AI`. Pilih **Public** (build gratis tanpa batas). Centang **Add a README file**. Ketuk **Create repository**.

### 2. Masukkan source code
Buat tiap file satu per satu: **Add file > Create new file**. Ketik path lengkap di kolom nama (tanda `/` otomatis membuat folder), tempel isinya, lalu **Commit changes**.

Daftar file dan path-nya:

| Path | Isi |
|---|---|
| `settings.gradle.kts` | file dengan nama sama |
| `build.gradle.kts` | file dengan nama sama |
| `gradle.properties` | file dengan nama sama |
| `.gitignore` | file dengan nama sama |
| `app/build.gradle.kts` | file dengan nama sama |
| `app/src/main/AndroidManifest.xml` | file dengan nama sama |
| `app/src/main/res/values/themes.xml` | file dengan nama sama |
| `app/src/main/java/com/ridecare/ai/Data.kt` | file dengan nama sama |
| `app/src/main/java/com/ridecare/ai/MainActivity.kt` | file dengan nama sama |
| `README.md` | boleh diganti dengan file ini |

Kerjakan file workflow **terakhir**, karena begitu masuk ke branch `main` build langsung berjalan.

### 3. Masukkan workflow
Buat file baru dengan path `.github/workflows/android.yml`, tempel isi `android.yml`, lalu commit ke branch `main`.

### 4. Jalankan Actions
Build jalan otomatis setelah commit. Untuk menjalankan manual: tab **Actions > Build RideCare AI APK > Run workflow**.

### 5. Lihat status build
Tab **Actions**, ketuk run terbaru. Centang hijau berarti berhasil, silang merah berarti gagal. Jika gagal, buka langkah yang merah dan salin pesan errornya untuk diperbaiki.

### 6. Unduh APK
Buka run yang berhasil, gulir ke bagian **Artifacts**, ketuk **RideCare-AI**. Hasilnya berupa ZIP berisi `RideCare-AI.apk`. Ekstrak dengan aplikasi File di HP.

### 7. Pasang di Android
Ketuk `RideCare-AI.apk`. Jika diminta, izinkan **Install dari sumber ini** untuk aplikasi File atau browser Anda. Ini APK debug, jadi Play Protect mungkin menampilkan peringatan.

## Catatan
- Interval perawatan bawaan bersifat umum. Sesuaikan dengan buku manual kendaraan.
- Spesifikasi (tenaga, torsi, kecepatan maksimum) diisi pengguna. Jika kosong tampil "belum ada data".
- Kecepatan maksimum bukan rekomendasi kecepatan berkendara di jalan umum.
