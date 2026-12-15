# Klinik Pratama Sehat Bersama — Kotlin Android App (Jetpack Compose)

## Setup Instructions
1. Open this `klinik-android` folder in **Android Studio** (Ladybug / Koala or newer, JDK 17).
2. Make sure the Laravel API (`../klinik-api`) is running on port `8000`:
   - **Android Emulator:** Default `API_BASE_URL` in `app/build.gradle.kts` is already set to `http://10.0.2.2:8000/api/`.
   - **Physical Device:** Update `API_BASE_URL` to `http://<YOUR_PC_LAN_IP>:8000/api/`.
3. Sync Gradle and run the `app` configuration.

## Role-Based Routing (`1 Account = 1 Role`)
- `admin` → `AdminDashboardScreen`
- `pendaftaran` → `RegistrationScreen`
- `dokter` → `DoctorDashboardScreen`
- `apoteker` → `PharmacistDashboardScreen`
- `kasir` → `CashierScreen`
- `pemilik` → `OwnerReportScreen`
