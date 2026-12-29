# Klinik Pratama Sehat Bersama — Laravel 11 API

## Setup Instructions
1. Import `../database_klinik_sehat_bersama.sql` into MySQL 8.0+.
2. Install Laravel dependencies:
   ```bash
   composer install
   cp .env.example .env
   php artisan key:generate
   ```
3. Run the Sanctum token table migration and set valid demo bcrypt passwords (`password123`):
   ```bash
   php artisan migrate
   php artisan db:seed --class=ClinicUserPasswordSeeder
   ```
4. Start the API server (accessible from Android Emulator via `http://10.0.2.2:8000/api/`):
   ```bash
   php artisan serve --host=0.0.0.0 --port=8000
   ```

## Demo Accounts (Password: `password123`)
- `admin_klinik` (`admin`)
- `pendaftaran1` (`pendaftaran`)
- `dr_andi` (`dokter`)
- `apoteker1` (`apoteker`)
- `kasir1` (`kasir`)
- `pemilik_klinik` (`pemilik`)
