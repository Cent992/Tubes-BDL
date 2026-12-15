<?php

namespace App\Models;

use Illuminate\Foundation\Auth\User as Authenticatable;
use Laravel\Sanctum\HasApiTokens;

class User extends Authenticatable
{
    use HasApiTokens;

    protected $table = 'users';
    protected $primaryKey = 'id_user';
    public $timestamps = false;

    protected $fillable = [
        'username',
        'nama_lengkap',
        'role',
        'spesialisasi',
        'status_aktif',
        'password',
    ];

    protected $hidden = [
        'password',
    ];

    public function kunjunganDokter()
    {
        return $this->hasMany(Kunjungan::class, 'id_dokter', 'id_user');
    }

    public function transaksiKasir()
    {
        return $this->hasMany(Transaksi::class, 'id_user', 'id_user');
    }

    public function auditRm()
    {
        return $this->hasMany(LogAuditRm::class, 'id_user', 'id_user');
    }
}
