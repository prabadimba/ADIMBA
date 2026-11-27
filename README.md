# ADIMBA — POS Retail Offline (Web)

Aplikasi Point of Sale (POS) untuk UMKM retail yang bekerja **100% offline-first** di browser menggunakan React, TypeScript, Vite, dan Tailwind CSS dengan penyimpanan lokal (`localStorage`).

## Fitur Utama

- **Autentikasi & Role-Based Access Control (RBAC)**
  - **Admin** (`admin` / PIN `1234`): Akses penuh ke seluruh modul, pengaturan toko, kategori & warna unik, daftar kasir, kotak masuk notifikasi, transaksi lampau, dan laporan laba rugi.
  - **Kasir** (`kasir` / PIN `1234`): Akses Kasir, Pelanggan & Kasbon, Pengeluaran, Riwayat (batal transaksi atau edit/hapus Kasbon), serta melihat katalog produk.
  - **SO / Gudang** (`so` / PIN `1234`): Manajemen Produk, penyesuaian stok cepat, import/export Excel `.xlsx`, dan Pembelian / Restock.
- **Kasir Cepat & Multi-Satuan**
  - Pencarian produk/SKU, filter kategori berwarna, konversi stok multi-satuan (termasuk satuan pecahan), keranjang & pembayaran 2 langkah.
  - Diskon nominal manual atau **Tanpa Persenan (9%)** yang dibulatkan ke bawah (kelipatan Rp 5.000 untuk belanja ≤ Rp 1.000.000 atau Rp 10.000 di atasnya).
  - Metode bayar: **Tunai** (nominal cepat & hitung kembalian), **QRIS**, **e-Wallet**, **Transfer Bank**, dan **Kasbon (Hutang)** untuk pelanggan terdaftar.
- **Struk Digital & Cetak Nota A6 / A5**
  - Tabel struk 4 kolom (`Nama Barang | Qty | Harga | Total`), watermark diagonal **BELUM BAYAR / KASBON** atau **DIBATALKAN**, cetak A6/A5 via browser print stylesheet, salin/bagikan teks struk, dan salin item nota ke keranjang.
- **Manajemen Produk, Excel `.xlsx`, Pelanggan, Pembelian & Laporan**
  - Import/export katalog produk `.xlsx` dengan dukungan multi-satuan dan stok desimal.
  - Buku pelanggan & pelunasan kasbon, catatan pengeluaran operasional, restock pembelian dengan bukti foto faktur, serta analitik omzet, HPP, laba kotor, laba bersih, metode bayar, dan 5 produk terlaris.

## Menjalankan Secara Lokal

```bash
npm install
npm run dev
```

Build produksi & validasi:

```bash
npm run lint
npm run build
```
