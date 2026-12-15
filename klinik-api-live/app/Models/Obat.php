<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class Obat extends Model
{
    protected $table = 'obat';
    protected $primaryKey = 'id_obat';
    public $timestamps = false;

    protected $fillable = [
        'nama_obat',
        'satuan',
        'harga_jual',
        'stok_minimal',
    ];

    protected $casts = [
        'harga_jual' => 'float',
        'stok_minimal' => 'integer',
    ];

    public function batches()
    {
        return $this->hasMany(BatchObat::class, 'id_obat', 'id_obat');
    }

    public function detailResep()
    {
        return $this->hasMany(DetailResep::class, 'id_obat', 'id_obat');
    }

    public function logPeringatan()
    {
        return $this->hasMany(LogPeringatan::class, 'id_obat', 'id_obat');
    }
}
