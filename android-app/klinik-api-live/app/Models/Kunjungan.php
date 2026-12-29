<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class Kunjungan extends Model
{
    protected $table = 'kunjungan';
    protected $primaryKey = 'id_kunjungan';
    public $timestamps = false;

    protected $fillable = [
        'id_pasien',
        'id_dokter',
        'tgl_kunjung',
        'status',
        'keluhan',
        'diagnosis',
        'tindakan',
    ];

    public function pasien()
    {
        return $this->belongsTo(Pasien::class, 'id_pasien', 'id_pasien');
    }

    public function dokter()
    {
        return $this->belongsTo(User::class, 'id_dokter', 'id_user');
    }

    public function resep()
    {
        return $this->hasOne(Resep::class, 'id_kunjungan', 'id_kunjungan');
    }

    public function transaksi()
    {
        return $this->hasOne(Transaksi::class, 'id_kunjungan', 'id_kunjungan');
    }

    public function auditLogs()
    {
        return $this->hasMany(LogAuditRm::class, 'id_kunjungan', 'id_kunjungan');
    }
}
