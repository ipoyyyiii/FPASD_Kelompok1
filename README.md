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

Proyek masih dalam pengembangan. Alur console dan algoritma utama sudah tersedia untuk pengujian dengan data sintetis. Integrasi data pemain asli, kelengkapan metrik, dan izin penggunaan sumber masih perlu diselesaikan.

## Fitur

- Memilih formasi 4-3-3 atau 4-2-3-1.
- Menampilkan kandidat sesuai posisi dan batas menit bermain yang digunakan aplikasi.
- Mengurutkan kandidat dengan Role Score (RS), lalu membiarkan pengguna memilih pemain.
- Mencegah pemain yang sama dipilih untuk lebih dari satu slot.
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

Target data adalah Manchester United musim Premier League 2026/27. Dataset pemain asli belum disertakan dalam repositori. PL Catalogue menyatakan penggunaan nonkomersial dengan atribusi, tetapi hak penyedia data asal tetap berlaku; izin penggunaan untuk proyek ini masih perlu diverifikasi.

## Teknologi

| Komponen | Penggunaan |
|---|---|
| Java | Bahasa pemrograman aplikasi. |
| Scanner | Input melalui console. |
| CSV | Format data pemain lokal. |

## Menjalankan Aplikasi

Pastikan JDK tersedia, lalu jalankan perintah berikut dari folder proyek:

```bash
mkdir -p build
javac -d build src/*.java
```

Untuk mencoba aplikasi dengan data uji sintetis:

```bash
java -cp build Main tests/fixtures/demo-players-synthetic.csv
```

Untuk memakai CSV lokal dalam format PL Catalogue:

```bash
java -cp build Main --catalogue /path/ke/players.csv
```

Aplikasi tidak memverifikasi asal, musim, tanggal pengambilan, atau izin penggunaan file secara otomatis. Tidak semua metrik yang dibutuhkan Role Score tersedia melalui adapter katalog.

Untuk menjalankan demo sintetis yang sudah disiapkan:

```bash
java -cp build Main tests/fixtures/demo-players-synthetic.csv < tests/fixtures/formation-433-input.txt
java -cp build Main tests/fixtures/demo-players-synthetic.csv < tests/fixtures/formation-4231-input.txt
```

## Pengujian

```bash
javac -d build src/*.java tests/*Test.java
for file in tests/*Test.java; do
    test_name=$(basename "$file" .java)
    java -ea -cp build "$test_name" || break
done
```

Jalankan juga `./init.sh` untuk memeriksa lingkungan dan kompilasi. Pemeriksaan tersebut tidak menggantikan pengujian perilaku aplikasi.

## Batasan Model

- Batas minimum 270 menit, pemetaan posisi, bobot Role Score, serta hubungan antarposisi adalah asumsi kerja dan bukan aturan atau rating resmi.
- Kandidat dengan RS tersedia diurutkan berdasarkan RS; kandidat tanpa RS ditampilkan setelahnya tanpa diberi skor palsu.
- Estimasi kompatibilitas Graph dihitung dari rata-rata Role Score kedua pemain. Nilai ini **bukan chemistry yang diamati**, bukan data umpan, dan tidak digunakan untuk menentukan ranking pemain.
- Kelengkapan data, batas menit, dan posisi yang tersedia dapat membuat beberapa slot tidak memiliki kandidat.
