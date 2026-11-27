# SEA MUSIC

SEA MUSIC adalah pemutar musik lokal untuk Android. Aplikasi membaca lagu dari penyimpanan perangkat, lalu menampilkannya dalam antarmuka modern dengan pemutaran latar belakang, lirik, daftar putar, dan pengaturan audio.

## Fitur Utama

### Pemutaran dan Antrean

- Pemutaran lagu lokal dengan kontrol putar/jeda, berikutnya/sebelumnya, cari posisi, dan volume.
- Antrean yang bisa dilihat dan diubah urutannya dengan drag-and-drop.
- Tambah lagu ke antrean, putar berikutnya, dan putar acak/ulang.
- Gapless playback untuk transisi antar lagu tanpa jeda.
- Notifikasi media dengan kontrol transport dan small icon aplikasi.
- Pemutaran tetap berjalan setelah aplikasi ditutup melalui `PlaybackService`.

### Pustaka Musik

- Daftar lagu, album, artis, dan daftar putar.
- Pencarian lagu dan album.
- Detail album dengan daftar lagu dan menu aksi per lagu.
- Detail artis dengan daftar album/lagu terkait.
- Lagu favorit dan lagu yang disembunyikan, dengan pengembalian dari Pengaturan.
- Sorting lagu A-Z dan tampilan berdasarkan album/artis.

### Daftar Putar

- Buat, ubah nama, dan hapus daftar putar.
- Tambah/hapus lagu dari daftar putar.
- Ekspor daftar putar ke JSON.
- Impor daftar putar dari JSON, dengan pencocokan lagu berdasarkan judul + artis.
- Header cover daftar putar dengan bayangan dan animasi scroll.

### Lirik

- Pemuatan lirik otomatis dari LRCLIB.
- Pencarian lirik manual dan pemilihan hasil.
- Impor file lirik `.lrc`/`.txt`.
- Tempel lirik manual.
- Sinkronisasi baris/kata untuk lirik yang didukung.
- Offset sinkronisasi per lagu.
- Guard `userEdited` agar lirik yang diedit pengguna tidak ditimpa otomatis.
- Cache lirik di database lokal untuk penggunaan offline.

### Unduhan Offline

- Unduh lirik, cover album, dan foto artis ke penyimpanan lokal.
- Penyimpanan cover/artis di `filesDir/artwork` dengan pengecilan ukuran.
- Retry/backoff otomatis dan notifikasi senyap untuk progres unduhan.
- Cache lokal dipakai terlebih dahulu sebelum mengambil dari jaringan.

### Audio dan Kualitas

- Equalizer dengan kontrol band dan preset.
- Simulator DAC dengan beberapa preset voicing.
- Output audio: pemilihan perangkat keluaran, filter perangkat musik, dan fallback ke pengaturan Bluetooth.
- Sleep timer dengan countdown.
- Informasi audio: format, codec, bitrate estimasi, sample rate, bit depth, saluran, ukuran file, dan kualitas (Hi-Res/Lossless/Lossy).
- Layar "Output audio" (signal path) dengan timeline format audio dan status resample/bit-reduction.
- Mode output float PCM untuk jalur hi-res.

### Simulator DAC

Simulator DAC adalah efek DSP yang meniru "voicing" converter/DAC analog, bukan pengganti DAC fisik. Cara kerjanya:

- Efek hanya aktif jika sakelar simulator dinyalakan **dan** ada DAC USB yang terhubung.
- Jika DAC dicabut saat simulator aktif, sakelar otomatis dimatikan. Menyambungkan DAC lagi tidak otomatis menyalakan simulator.
- Saat aktif, preset dipilih (R2R Warm, Tube Glow, Analog Tape, Warm V, Headphone, Flagship, Overclock, atau Off).
- Preset menerapkan DSP: band EQ, pre-gain/soft clipping untuk harmonik genap, crossfeed antar kanal, pelebaran stereo, limiter, dan gain output.
- Mode `Off` menjadi bypass, sehingga audio tetap melewati jalur normal.
- Simulator bekerja di jalur float PCM ExoPlayer dan tidak mengubah pengaturan output rate pengguna.
- Pengaturan output rate tetap independen dan hanya diterapkan jika perangkat mendukungnya.

### Tampilan dan Pengalaman Pengguna

- Tema gelap/terang dan Material You.
- Bahasa Indonesia/Inggris.
- Navigasi berbasis Compose dengan transisi antar layar.
- Layar Now Playing dengan carousel cover, badge kualitas audio, dan menu aksi.
- Detail album dan daftar putar dengan header yang mengikuti scroll.
- Splash screen dengan logo aplikasi.

### Statistik dan Recap

- Pelacakan sesi mendengarkan.
- Recap durasi, jumlah putaran, lagu, dan hari.
- Tampilan statistik di halaman terkait.

## Build Release

APK release yang sudah ditandatangani tersedia di:

`release/SEA-MUSIC-1.0.0.apk`

Build ulang:

```bash
./gradlew assembleRelease --no-daemon
```

## Informasi Teknis

- Application ID: `com.seamusic`
- Versi release: `1.0.0`
- Min SDK: 26
- Target/Compile SDK: 37
- Database: Room (versi 9)
- Audio engine: Media3/ExoPlayer
- Dependency injection: Koin
- Serialisasi: kotlinx.serialization
- Image loading: Coil
