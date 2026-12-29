<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class Resep extends Model
{
    protected $table = 'resep';
    protected $primaryKey = 'id_resep';
    public $timestamps = false;

    protected $fillable = [
        'id_kunjungan',
        'tgl_resep',
        'status_tebus',
    ];

    public function kunjungan()
    {
        return $this->belongsTo(Kunjungan::class, 'id_kunjungan', 'id_kunjungan');
    }

    public function details()
    {
        return $this->hasMany(DetailResep::class, 'id_resep', 'id_resep');
    }
}
