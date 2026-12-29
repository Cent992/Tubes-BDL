<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Model;

class LogAuditRm extends Model
{
    protected $table = 'log_audit_rm';
    protected $primaryKey = 'id_audit';
    public $timestamps = false;

    protected $fillable = [
        'id_kunjungan',
        'diagnosis_lama',
        'diagnosis_baru',
        'id_user',
        'tgl_ubah',
    ];

    public function kunjungan()
    {
        return $this->belongsTo(Kunjungan::class, 'id_kunjungan', 'id_kunjungan');
    }

    public function user()
    {
        return $this->belongsTo(User::class, 'id_user', 'id_user');
    }
}
