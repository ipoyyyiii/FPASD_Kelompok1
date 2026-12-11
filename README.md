# Red Devil Tactical Lab

Red Devil Tactical Lab adalah aplikasi berbasis console untuk membantu pengguna menyusun starting eleven Manchester United menggunakan formasi, statistik pemain, dan estimasi kompatibilitas antarposisi. Proyek ini dibuat untuk Final Project Algoritma dan Struktur Data.

Pengguna memilih pemain secara manual. Aplikasi tidak memprediksi hasil pertandingan atau menentukan starting eleven secara otomatis.

## Anggota Kelompok

| Nama | NRP |
|---|---|
| Arrivo Arsa Mevano | 5026231072 |
| Widy Pajud Paulang | 5026251044 |
| Zaki Rizal Ramadhan | 5026231070 |
| Alfan Ghofari P F | 5026231028 |

## Status Proyek

Proyek masih dalam pengembangan. Alur console dan algoritma utama sudah diuji menggunakan data sintetis dan snapshot pemain asli. Kelengkapan metrik dan izin penggunaan sumber masih perlu diperiksa.

## Fitur

- Memilih formasi 4-3-3 atau 4-2-3-1.
- Menampilkan kandidat sesuai posisi dan batas menit bermain yang digunakan aplikasi.
- Mengurutkan kandidat dengan Role Score (RS), lalu membiarkan pengguna memilih pemain.
- Mencegah pemain yang sama dipilih untuk lebih dari satu slot.
- Membatasi pilihan ke skuad aktif dan menampilkan posisi utama serta alternatif yang didukung.
- Menampilkan estimasi kompatibilitas antarposisi dan analisis Graph untuk starting eleven.
- Membaca data pemain dari CSV lokal.

Jika metrik yang diperlukan tidak tersedia, aplikasi menampilkan **RS unavailable**. Pemain tetap dapat dipilih secara manual; nilai yang hilang tidak dianggap nol.

## Algoritma dan Struktur Data

| Algoritma / struktur data | Penggunaan |
|---|---|
| Binary Search Tree | Mengindeks pemain berdasarkan menit bermain dan ID. |
| Merge Sort | Mengurutkan kandidat berdasarkan Role Score. |
| Graph | Merepresentasikan hubungan antarposisi dalam formasi. |
| Breadth-First Search | Memeriksa keterjangkauan dari posisi kiper. |
| Dijkstra | Mencari rute dengan biaya minimum dari kiper ke striker. |


## Sumber Data

| Sumber | Keterangan |
|---|---|
| [Premier League Player Statistics](https://www.premierleague.com/en/stats/top/players) | Referensi statistik resmi yang telah diteliti. |
| [Fantasy Premier League](https://fantasy.premierleague.com/) | Referensi data pemain dan statistik FPL. |
| [PL Catalogue — 2026/27](https://github.com/oladeeayo/pl-catalogue/tree/main/data/2026-27) | Kandidat CSV multi-sumber yang dapat dibaca melalui adapter lokal. |

File statistik lokal berisi 34 entri Manchester United dari snapshot PL Catalogue. Aplikasi membacanya bersama daftar pendamping berisi 30 profil skuad aktif per 5 Desember 2026, berikut posisi yang bisa diisi. Rincian sumber dan tanggal tercantum di [`data/README.md`](data/README.md). PL Catalogue menyatakan penggunaan nonkomersial dengan atribusi, tetapi hak penyedia data asal tetap berlaku; izin penggunaan dan distribusi untuk proyek ini masih perlu diverifikasi sebelum data dibagikan.

## Teknologi

| Komponen | Penggunaan |
|---|---|
| Java | Bahasa pemrograman aplikasi. |
| Scanner | Input melalui console. |
| CSV | Format data pemain lokal. |

## Menjalankan Aplikasi

Cara tercepat, dari folder proyek:

```bash
./run.sh
```

Script memakai snapshot pemain asli di `data/` secara otomatis. Untuk file lain:

```bash
./run.sh --catalogue path/ke/players.csv
```

Script meng-compile `src/` ke `build/` terlebih dahulu, sehingga berjalan di Java 17 ke atas. Perintah `java src/Main.java` tidak dipakai karena menjalankan program multi-file langsung dari source baru didukung di Java 22.

Alternatif tanpa script:

```bash
mkdir -p build
javac -d build src/*.java
java -cp build Main --catalogue data/man-utd-pl-catalogue-2026-27-2026-12-02.csv
```

Pastikan JDK tersedia (`java -version` dan `javac -version`). Aplikasi tidak memverifikasi asal, musim, tanggal pengambilan, atau izin penggunaan file secara otomatis. Tidak semua metrik yang dibutuhkan Role Score tersedia melalui adapter katalog.

Di menu utama, pilih `1` untuk menyusun Starting XI, `2` untuk membuka tabel pemain, `3` lalu masukkan ID untuk melihat detail statistik per pemain, `4` untuk penjelasan data dan skor, atau `0` untuk keluar. Setelah tabel, statistik, atau info tampil, tekan Enter untuk kembali ke menu. Opsi `5` hanya muncul pada katalog tanpa daftar skuad pendamping, untuk meninjau posisi tambahan per pemain.

Saat menyusun XI, aplikasi menggambar lapangan sesuai formasi sebelum setiap pilihan: slot yang sedang diisi ditandai `>LB<`, slot yang sudah terisi menampilkan nama pemain. Pada daftar kandidat, ketik ID seperti `412` atau `#412`. Perintah yang tersedia:

| Perintah | Fungsi |
|---|---|
| `A` | Menampilkan semua kandidat (muncul jika kandidat lebih dari 3). |
| `L` | Menurunkan batas menit untuk slot ini (muncul jika kandidat kurang dari 3). |
| `B` | Membatalkan pilihan slot sebelumnya dan memilih ulang. |
| `M` | Kembali ke menu utama; draf yang belum lengkap dibuang. |

Jika ID yang diketik tidak bisa dipilih, aplikasi menjelaskan alasannya, misalnya posisi pemain tidak cocok dengan slot atau menit bermainnya di bawah batas.

Kandidat dan Starting XI ditampilkan sebagai tabel dengan bar Role Score. Laporan akhir menampilkan rata-rata RS, jumlah pemain yang terhubung dari GK, dan rute biaya minimum GK → ST per baris.

Saat dijalankan lewat `./run.sh` di terminal, aplikasi memakai warna (RS hijau ≥ 70, kuning ≥ 40, merah < 40) dan membersihkan layar di setiap pilihan sehingga lapangan tetap di posisi yang sama. Jika input atau output dialihkan (misalnya demo dengan `< tests/fixtures/...`), tampilan otomatis polos tanpa kode warna. Set `NO_COLOR=1` untuk mematikan warna saja; jalankan `java -cp build Main ...` langsung untuk tampilan polos.

Untuk data uji sintetis:

```bash
./run.sh tests/fixtures/demo-players-synthetic.csv
```

Demo sintetis otomatis:

```bash
./run.sh tests/fixtures/demo-players-synthetic.csv < tests/fixtures/formation-433-input.txt
./run.sh tests/fixtures/demo-players-synthetic.csv < tests/fixtures/formation-4231-input.txt
```

## Pengujian

```bash
javac -d build src/*.java tests/*Test.java
(
    for file in tests/*Test.java; do
        test_name=$(basename "$file" .java)
        java -ea -cp build "$test_name" || exit 1
    done
)
```

`./init.sh` opsional untuk memeriksa Java dan kompilasi `src/`. Pemeriksaan tersebut tidak menggantikan pengujian perilaku aplikasi.

## Batasan Model

- Batas minimum 270 menit, pemetaan posisi, bobot Role Score, serta hubungan antarposisi adalah asumsi kerja dan bukan aturan atau rating resmi.
- Kandidat dengan RS tersedia diurutkan berdasarkan RS; kandidat tanpa RS ditampilkan setelahnya tanpa diberi skor palsu.
- Estimasi kompatibilitas Graph dihitung dari rata-rata Role Score kedua pemain. Nilai ini **bukan chemistry yang diamati**, bukan data umpan, dan tidak digunakan untuk menentukan ranking pemain.
- Kelengkapan data, batas menit, dan posisi yang tersedia dapat membuat beberapa slot tidak memiliki kandidat.
