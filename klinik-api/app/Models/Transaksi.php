<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class Transaksi extends Model
{
    protected $table = 'transaksi';
    protected $primaryKey = 'id_transaksi';
    public $timestamps = false;

    protected $fillable = [
        'id_kunjungan',
        'id_user',
        'biaya_jasa',
        'total_obat',
        'total_bayar',
        'metode_bayar',
        'status_bayar',
        'tgl_transaksi',
    ];

    protected $casts = [
        'biaya_jasa' => 'float',
        'total_obat' => 'float',
        'total_bayar' => 'float',
    ];

    public function kunjungan()
    {
        return $this->belongsTo(Kunjungan::class, 'id_kunjungan', 'id_kunjungan');
    }

    public function kasir()
    {
        return $this->belongsTo(User::class, 'id_user', 'id_user');
    }
}
