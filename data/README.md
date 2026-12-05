# Data Pemain Manchester United 2026/27

`man-utd-pl-catalogue-2026-27-2026-12-02.csv` adalah subset baris dengan `team=Man Utd` dari file `players.csv` PL Catalogue. File berisi 34 baris dan mempertahankan seluruh 159 kolom sumber; nilai kosong tetap kosong.

| Keterangan | Nilai |
|---|---|
| Sumber kompilasi | [pl-catalogue](https://github.com/oladeeayo/pl-catalogue) |
| Commit sumber | [`44e4ef4a61f9528d5c0a36c799506d5c0db5b5f1`](https://github.com/oladeeayo/pl-catalogue/tree/44e4ef4a61f9528d5c0a36c799506d5c0db5b5f1/data/2026-27) |
| File sumber | [`players.csv`](https://raw.githubusercontent.com/oladeeayo/pl-catalogue/44e4ef4a61f9528d5c0a36c799506d5c0db5b5f1/data/2026-27/players.csv) |
| Manifest sumber | [`manifest.json`](https://raw.githubusercontent.com/oladeeayo/pl-catalogue/44e4ef4a61f9528d5c0a36c799506d5c0db5b5f1/data/2026-27/manifest.json) |
| Musim / cakupan manifest | 2026/27, GW1–13 |
| Waktu ekspor pada manifest | 2026-12-02T07:35:38 |
| SHA-256 file sumber | `a1515aca2d4fb9bfeafdbccba141631b731c0ee768cef93cb90341998ea5afc8` |
| SHA-256 subset | `8f901fb247acecbcb8fed2352b73ce46cc1115fbadbc1d969efcdda23bf56c3b` |

File sumber diperiksa pada 3 Desember 2026 dan subset ditempatkan di folder proyek pada 4 Desember 2026. Waktu ekspor manifest bukan bukti kapan setiap penyedia mengamati atau memperbarui statistik, dan bukan snapshot 29 November yang diusulkan di PPT. Data merupakan kompilasi multi-sumber, bukan ekspor resmi Premier League.

## Skuad aktif dan posisi

Pengecekan 5 Desember 2026: 34 ID snapshot cocok dengan 34 entri MU pada [FPL](https://fantasy.premierleague.com/api/bootstrap-static/), tetapi berbeda dari [daftar Men's Team MU](https://www.manutd.com/en/teams/mens-team) yang menampilkan 32 profil, termasuk pemain pinjaman. Ada 30 nama yang cocok. Di situs klub saja: Dermot Mee dan André Onana (ditandai dipinjamkan). Di CSV saja: Bendito Mantato, Chido Obi, Toby Collyer, dan Tyler Fredricson. Perbandingan ini memakai daftar situs saat diperiksa, bukan arsip daftar resmi per 2 Desember.

Aplikasi memakai [`man-utd-pl-catalogue-2026-27-2026-12-02.roster.csv`](man-utd-pl-catalogue-2026-27-2026-12-02.roster.csv) untuk menentukan keanggotaan dan posisi saat menjalankan CSV statistik di atas. Daftar aktif berisi **30 profil tim utama** per 5 Desember 2026, setelah mengeluarkan Bayındır dan Onana yang ditandai dipinjamkan. Empat nama yang hanya ada di snapshot tidak masuk daftar aktif; ketidakhadiran dari daftar tim utama tidak dengan sendirinya membuktikan mereka sudah meninggalkan klub.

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
java -cp build Main --catalogue data/man-utd-pl-catalogue-2026-27-2026-12-02.csv
```

Metrik dan bobot Role Score bersifat usulan, bukan rating resmi. Label opsional dari `position_tm` hanya diperiksa secara manual saat file katalog lain dibuka tanpa daftar skuad pendamping. Estimasi Graph bukan chemistry atau data umpan yang terukur.
