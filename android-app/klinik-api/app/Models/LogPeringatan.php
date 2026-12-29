<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class LogPeringatan extends Model
{
    protected $table = 'log_peringatan';
    protected $primaryKey = 'id_log';
    public $timestamps = false;

    protected $fillable = [
        'id_obat',
        'pesan_peringatan',
        'tgl_log',
    ];

    public function obat()
    {
        return $this->belongsTo(Obat::class, 'id_obat', 'id_obat');
    }
}
