---
nama: AutoSync
ringkas: Sinkron dan mirror otomatis satu arah folder perangkat ke Google Drive.
urutan: 1
---

## Pasang dan Hubungkan Google Drive

1. Unduh berkas pemasangan dari halaman ini lalu buka untuk memasang.
2. Buka **AutoSync** dan ketuk **Hubungkan Google Drive**.
3. Pilih akun Google yang ingin digunakan melalui jendela sistem Android.
4. Setujui izin akses berkas yang dibuat atau dikelola aplikasi saja.
5. Setelah terhubung, email akun aktif akan tampil di bagian atas layar utama.

!!! info "Satu Akun Aktif"
    AutoSync menampilkan satu akun Google aktif pada satu waktu. Token akses disimpan terenkripsi secara lokal di perangkat.

## Izin Akses Semua File

Pada **Android 11 atau lebih baru**, AutoSync memerlukan izin **Akses semua file** agar dapat membaca isi folder `/storage/emulated/0/documents` secara menyeluruh.

1. Bila pemberitahuan izin muncul di layar utama, ketuk tombol **Buka Akses semua file**.
2. Aktifkan sakelar untuk **AutoSync**, lalu kembali ke aplikasi.
3. Daftar subfolder di dalam folder `documents` akan dimuat otomatis.

!!! warning "Jika Izin Dicabut"
    Bila izin ini dimatikan saat jadwal otomatis berjalan, AutoSync akan berhenti aman tanpa mengubah atau menghapus berkas di Google Drive.

## Cara Kerja Sinkron Satu Arah

AutoSync bekerja sebagai **cermin satu arah** dari **perangkat ke Google Drive** (bukan dua arah).

| Bagian | Lokasi | Keterangan |
| --- | --- | --- |
| Sumber lokal | `/storage/emulated/0/documents/<folder>` | Hanya subfolder yang ditampilkan |
| Tujuan Drive | Google Drive → `documents/<folder>` | Dibuat otomatis saat sinkron pertama |
| Arah sinkron | Perangkat → Google Drive | Tidak mengunduh balik dari Drive |
| Berkas tersembunyi | Awalan titik (`.`) | Dilewati otomatis dan dihitung di ringkasan |

!!! note "Tanpa Berkas Lepas"
    Berkas yang diletakkan langsung di luar subfolder dalam `documents/` tidak ditampilkan di daftar sinkron. Kelompokkan berkas ke dalam subfolder.

## Sinkron Manual dan Jadwal Mingguan

Setiap baris subfolder di layar utama memiliki dua tombol kontrol:

| Kontrol | Fungsi |
| --- | --- |
| **Sinkron sekarang** | Menjalankan pencerminan langsung disertai indikator persen (`%`) dan ringkasan hasil |
| **Jadwal mingguan (ikon kalender)** | Mengaktifkan pencerminan otomatis setiap **7 hari sekali** di latar belakang |

- Saat **jadwal mingguan** diaktifkan, satu sinkron awal langsung dijalankan sekali bila perangkat terhubung ke internet.
- Bila koneksi terputus sementara, proses latar mencoba ulang otomatis secara bertahap hingga 3 kali.
- Menjalankan sinkron manual tidak mematikan jadwal mingguan yang sedang aktif.

## Aturan Perubahan, Konflik, dan Sampah

| Kondisi | Tindakan AutoSync |
| --- | --- |
| Berkas lokal dan Drive identik | Dilewati otomatis agar hemat kuota |
| Berkas lokal baru atau isinya berubah | Berkas lama di Drive (bila ada) dipindah ke **Sampah**, lalu versi lokal diunggah |
| Berkas dihapus di dalam folder lokal | Berkas pasangan di Drive dipindah ke **Sampah Google Drive** |
| Subfolder lokal dihapus seluruhnya | Folder pasangan di Drive dipindah ke **Sampah**, namun jadwal tetap siap bila folder dibuat lagi |
| Folder induk `documents/` hilang atau izin dicabut | Sinkron berhenti dan jadwal dinonaktifkan tanpa menyentuh isi Drive |

!!! tip "Aman dari Salah Hapus"
    AutoSync memindahkan berkas yang dihapus ke **Sampah Google Drive**, bukan menghapusnya secara permanen, sehingga masih bisa dipulihkan dari Drive.

## Putuskan Akun dan Keamanan

- Ketuk tombol **Putuskan akun** di samping email lalu konfirmasi pada kotak dialog.
- Memutuskan akun hanya menghapus data akun dan token terenkripsi di perangkat; seluruh folder lokal dan berkas di Google Drive **tetap utuh**.
- AutoSync tidak menampilkan notifikasi latar yang mengganggu; hasil aksi ditampilkan lewat bilah pesan singkat di dalam aplikasi.

## Izin, Tema, dan Bahasa

| Izin / Setelan | Kegunaan | Status |
| --- | --- | --- |
| Internet & Status jaringan | Mengakses layanan Google Drive dan memeriksa koneksi | Otomatis |
| Akses semua file | Membaca subfolder `/storage/emulated/0/documents` | Otomatis |
| Tema terang / gelap | Mengikuti pengaturan sistem perangkat | Otomatis |
| Bahasa | Otomatis **Indonesia** atau **English** | Otomatis |

## Masalah Umum

- **Pesan tidak ada koneksi internet:** pastikan Wi-Fi atau data seluler aktif lalu ulangi sinkron.
- **Daftar folder kosong:** pastikan sudah membuat minimal satu subfolder (tanpa awalan titik) di dalam `/storage/emulated/0/documents`.
- **Otorisasi Google gagal atau dibatalkan:** ketuk ulang **Hubungkan Google Drive** dan selesaikan pilihan akun.
- **Sesi akun kedaluwarsa:** putuskan akun lalu hubungkan kembali agar token akses diperbarui.
- **Nama berkas tidak valid / ganda:** pastikan tidak ada nama berkas ganda di folder yang sama atau karakter kontrol yang tidak didukung.
