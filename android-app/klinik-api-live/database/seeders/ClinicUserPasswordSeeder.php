<?php

namespace Database\Seeders;

use App\Models\User;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\Hash;

/**
 * Sets valid bcrypt password ("password123") on all 6 initial staff accounts
 * after importing database_klinik_sehat_bersama.sql.
 */
class ClinicUserPasswordSeeder extends Seeder
{
    public function run(): void
    {
        $usernames = [
            'admin_klinik',
            'pendaftaran1',
            'dr_andi',
            'apoteker1',
            'kasir1',
            'pemilik_klinik',
        ];

        $hash = Hash::make('password123');
        User::whereIn('username', $usernames)->update(['password' => $hash]);
    }
}
