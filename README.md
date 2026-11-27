# ADIMBA — POS Retail Offline (Android)

Aplikasi Point of Sale (POS) native untuk UMKM retail yang bekerja **100% offline-first** di Android menggunakan **Kotlin**, **Jetpack Compose (Material Design 3)**, dan **Room SQLite**.

## Fitur Utama

- **Autentikasi & Role-Based Access Control (RBAC)**
  - **Admin** (`admin` / PIN `1234`): Akses penuh ke seluruh modul, pengaturan toko, kategori & warna unik (12 palet), daftar multi-kasir, kotak masuk notifikasi admin, transaksi lampau, dan laporan laba rugi.
  - **Kasir** (`kasir` / PIN `1234`): Akses Kasir, Pelanggan & Kasbon, Pengeluaran, Riwayat (batal transaksi atau edit Kasbon belum lunas), serta katalog produk baca-saja.
  - **SO / Gudang** (`so` / PIN `1234`): Manajemen Produk, penyesuaian stok cepat, import/export Excel `.xlsx` melalui Android Storage Access Framework (SAF), dan Pembelian / Restock.
- **Kasir Cepat & Multi-Satuan**
  - Pencarian produk/SKU, filter kategori berwarna, filter abjad A–Z, konversi stok multi-satuan (termasuk satuan pecahan via GCD/LCM), keranjang & pembayaran 2 langkah (adaptif ponsel & tablet/foldable).
  - Diskon nominal manual atau **Tanpa Persenan (9%)** yang dibulatkan ke bawah (kelipatan Rp 5.000 untuk belanja ≤ Rp 1.000.000 atau Rp 10.000 di atasnya).
  - Metode bayar: **Tunai** (nominal cepat & hitung kembalian), **QRIS**, **e-Wallet**, **Transfer Bank**, dan **Kasbon (Hutang)** untuk pelanggan terdaftar.
- **Struk Digital & Cetak PDF A6 / A5**
  - Tabel struk 4 kolom (`Nama Barang | Qty | Harga | Total`), watermark diagonal **BELUM BAYAR / KASBON** atau **DIBATALKAN**, cetak/simpan PDF A6 dan A5 melalui `PrintManager` + `PdfDocument`, salin/bagikan teks struk, dan salin item nota ke keranjang.
- **Manajemen Produk, Excel `.xlsx`, Pelanggan, Pembelian & Laporan**
  - Import/export katalog produk `.xlsx` dengan dukungan multi-satuan dan stok desimal.
  - Buku pelanggan & pelunasan kasbon, catatan pengeluaran operasional, restock pembelian dengan foto faktur via Android Photo Picker, serta analitik omzet, HPP, laba kotor, laba bersih, metode bayar, dan 5 produk terlaris.

## Build Android

```bash
gradle assembleDebug
```
