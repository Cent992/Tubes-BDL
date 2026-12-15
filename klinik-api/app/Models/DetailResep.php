<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class DetailResep extends Model
{
    protected $table = 'detail_resep';
    protected $primaryKey = 'id_detail';
    public $timestamps = false;

    protected $fillable = [
        'id_resep',
        'id_obat',
        'id_batch',
        'jumlah_resep',
        'jumlah_tebus',
        'harga_satuan',
        'aturan_pakai',
    ];

    protected $casts = [
        'jumlah_resep' => 'integer',
        'jumlah_tebus' => 'integer',
        'harga_satuan' => 'float',
    ];

    public function resep()
    {
        return $this->belongsTo(Resep::class, 'id_resep', 'id_resep');
    }

    public function obat()
    {
        return $this->belongsTo(Obat::class, 'id_obat', 'id_obat');
    }

    public function batch()
    {
        return $this->belongsTo(BatchObat::class, 'id_batch', 'id_batch');
    }
}
