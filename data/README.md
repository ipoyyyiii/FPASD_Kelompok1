# Data Pemain Manchester United 2026/27

`man-utd-pl-catalogue-2026-27-2026-12-12.csv` adalah subset baris dengan `team=Man Utd` dari file `players.csv` PL Catalogue. File berisi 34 baris dan mempertahankan seluruh 159 kolom sumber; nilai kosong tetap kosong.

| Keterangan | Nilai |
|---|---|
| Sumber kompilasi | [pl-catalogue](https://github.com/oladeeayo/pl-catalogue) |
| Commit sumber | [`7427e6b18b800db8bca75b1ba0e2c3d2241f357e`](https://github.com/oladeeayo/pl-catalogue/tree/7427e6b18b800db8bca75b1ba0e2c3d2241f357e/data/2026-27) |
| File sumber | [`players.csv`](https://raw.githubusercontent.com/oladeeayo/pl-catalogue/7427e6b18b800db8bca75b1ba0e2c3d2241f357e/data/2026-27/players.csv) |
| Manifest sumber | [`manifest.json`](https://raw.githubusercontent.com/oladeeayo/pl-catalogue/7427e6b18b800db8bca75b1ba0e2c3d2241f357e/data/2026-27/manifest.json) |
| Musim / cakupan manifest | 2026/27, GW1–14 |
| Waktu ekspor pada manifest | 2026-12-12T03:00:46 |
| SHA-256 file sumber | `4427f1783183fc8d06edd458cdc6dd4f468f30d489b091d148813ddbbb78e315` |
| SHA-256 subset | `935e437313b551cbf1bf8b1d16e20048f20c0fbe8fb0784f4fee8eb25c89fe94` |

File sumber diperiksa pada 3 Desember 2026 dan subset pertama ditempatkan di folder proyek pada 4 Desember 2026; snapshot diperbarui ke refresh 12 Desember 2026 pada 15 Desember 2026. Waktu ekspor manifest bukan bukti kapan setiap penyedia mengamati atau memperbarui statistik, dan bukan snapshot 29 November yang diusulkan di PPT. Data merupakan kompilasi multi-sumber, bukan ekspor resmi Premier League. FPL live pada 15 Desember sudah mencakup GW15, sedangkan refresh katalog ini mencakup GW1–14.

## Skuad aktif dan posisi

Pengecekan 15 Desember 2026: 34 ID snapshot masih cocok dengan pemain MU di [FPL](https://fantasy.premierleague.com/api/bootstrap-static/), tetapi FPL kini punya satu tambahan, Daniel Armer (`683`, 0 menit). [Daftar Men's Team MU](https://www.manutd.com/en/teams/mens-team) tetap menampilkan 32 profil, termasuk pemain pinjaman. Di situs klub saja: Dermot Mee dan André Onana (ditandai dipinjamkan). Di CSV saja: Bendito Mantato, Chido Obi, Toby Collyer, dan Tyler Fredricson. Perbandingan ini memakai daftar situs saat diperiksa, bukan arsip daftar resmi per 12 Desember.

Aplikasi memakai [`man-utd-pl-catalogue-2026-27-2026-12-12.roster.csv`](man-utd-pl-catalogue-2026-27-2026-12-12.roster.csv) untuk menentukan keanggotaan dan posisi saat menjalankan CSV statistik di atas. Daftar aktif berisi **30 profil tim utama** per 5 Desember 2026, diperiksa ulang 15 Desember 2026 tanpa perubahan, setelah mengeluarkan Bayındır dan Onana yang ditandai dipinjamkan. Empat nama yang hanya ada di snapshot tidak masuk daftar aktif; ketidakhadiran dari daftar tim utama tidak dengan sendirinya membuktikan mereka sudah meninggalkan klub.

Sebanyak 29 profil dicocokkan ke `catalogue_id`. Dermot Mee ada di daftar klub, tetapi tidak punya baris statistik di snapshot. `900045` adalah ID lokal aplikasi untuk profilnya; menit dan metrik tampil tidak tersedia, sehingga dia tidak masuk kandidat XI yang mensyaratkan menit.

Urutan tag `positions` adalah posisi utama lalu alternatif. Posisi dasar diambil dari label rinci katalog. Untuk Tyler Fletcher dan Shea Lacey, tag `CM` dan `RW` berasal dari label rinci alternatif katalog (`position_tm`); situs klub mengonfirmasi kategori lebih luas, [midfielder](https://www.manutd.com/en/teams/mens-team/tyler-fletcher) dan [winger](https://www.manutd.com/en/teams/mens-team/shea-lacey), bukan sisi atau peran rinci. Posisi tambahan di bawah adalah kemampuan yang pernah dicatat, bukan klaim bahwa semua dimainkan di Premier League 2026/27.

| Pemain | Posisi aplikasi | Bukti posisi tambahan |
|---|---|---|
| Andrey Santos | `CM/DM` | [FotMob](https://www.fotmob.com/players/1372921/andrey-santos) mencatat CM dan DM, termasuk penampilan DM untuk MU. |
| Patrick Dorgu | `LB/LW/RB/RW` | [Profil klub](https://www.manutd.com/en/teams/mens-team/patrick-dorgu) menyebut debut sebagai RB; [BBC](https://www.bbc.com/sport/football/articles/c1wezw7311zo) mencatat kedua sisi di bek sayap dan winger. |
| Diogo Dalot | `RB/LB` | [Profil klub](https://www.manutd.com/en/teams/mens-team/diogo-dalot) menyebut mampu bermain di kedua sisi. |
| Noussair Mazraoui | `RB/LB/CB/CAM` | [Profil klub](https://www.manutd.com/en/teams/mens-team/noussair-mazraoui) menyebut LB, CB, dan nomor 10. |

Untuk demo 4-2-3-1, pilih Santos (`162`) langsung di DM1, lalu gunakan `L` → `232` di DM2 untuk memilih Baleba (`131`). Posisi terdaftar langsung berlaku, dan pemain tetap hanya boleh dipilih sekali.

PL Catalogue menyatakan penggunaan nonkomersial dengan atribusi, tetapi hak penyedia asal tetap berlaku. Izin penggunaan ulang dan distribusi data penyedia asal **belum diverifikasi**; jangan menganggap atribusi saja sebagai bukti izin. Periksa ketentuan sebelum membagikan atau melakukan push file data.

Jalankan dengan:

```bash
java -cp build Main --catalogue data/man-utd-pl-catalogue-2026-27-2026-12-12.csv
```

Metrik dan bobot Role Score bersifat usulan, bukan rating resmi. Label opsional dari `position_tm` hanya diperiksa secara manual saat file katalog lain dibuka tanpa daftar skuad pendamping. Estimasi Graph bukan chemistry atau data umpan yang terukur.
