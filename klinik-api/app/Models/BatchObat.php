<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class BatchObat extends Model
{
    protected $table = 'batch_obat';
    protected $primaryKey = 'id_batch';
    public $timestamps = false;

    protected $fillable = [
        'id_obat',
        'no_batch',
        'tgl_expired',
        'stok_tersedia',
    ];

    protected $casts = [
        'stok_tersedia' => 'integer',
    ];

    public function obat()
    {
        return $this->belongsTo(Obat::class, 'id_obat', 'id_obat');
    }
}
