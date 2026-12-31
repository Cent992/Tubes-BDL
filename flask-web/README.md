# Klinik Pratama Sehat Bersama — Flask MVC (BCE) Web App

## Struktur Proyek
- `app.py` — Entry point Flask (`template_folder='views'`) & routing
- `config.py` — Koneksi MySQL (`pymysql`) & error handling
- `database/klinik_db.sql` — Skema lengkap MySQL (termasuk `stock_opname` dengan `stok_lama` & `jadwal_dokter`)
- `models/` — 11 kelas `«entity»` (Users, JadwalDokter, Pasien, Kunjungan, Resep, DetailResep, Obat, BatchObat, StockOpname, Transaksi, LogSistem/LogAuditRM/LogPeringatan)
- `controllers/` — 5 kelas `«control»` (AuthController, KunjunganController, ResepController, FarmasiFEFOController, TransaksiController)
- `views/` — 6 kelas `«boundary»` (base, login_staf, pendaftaran, pemeriksaan, apotek_fefo, kasir_laporan)
- `static/` — `style.css` & logo kustom SVG

## Cara Menjalankan
1. Import `database/klinik_db.sql` ke MySQL (`klinik_sehat_bersama`).
2. Jalankan `start_flask.bat` lalu buka **http://127.0.0.1:5000**.
3. Akun demo (password `password123`): `admin_klinik`, `pendaftaran1`, `dr_andi`, `apoteker1`, `kasir1`, `pemilik_klinik`.
