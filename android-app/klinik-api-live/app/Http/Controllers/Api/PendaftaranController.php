<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Kunjungan;
use App\Models\Pasien;
use App\Models\User;
use Carbon\Carbon;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\Rule;

class PendaftaranController extends Controller
{
    public function indexPatients(Request $request): JsonResponse
    {
        $query = Pasien::query()->orderBy('nama', 'asc');

        if ($request->filled('q')) {
            $term = '%' . trim((string) $request->query('q')) . '%';
            $query->where(function ($sub) use ($term) {
                $sub->where('nik', 'like', $term)
                    ->orWhere('nama', 'like', $term)
                    ->orWhere('no_telp', 'like', $term);
            });
        }

        return response()->json(['data' => $query->limit(100)->get()]);
    }

    /**
     * POST /api/patients
     * Validates 16-digit numeric unique NIK and tgl_lahir <= today.
     */
    public function storePatient(Request $request): JsonResponse
    {
        $data = $request->validate([
            'nik'         => ['required', 'digits:16', 'unique:pasien,nik'],
            'nama'        => ['required', 'string', 'max:100'],
            'tgl_lahir'   => ['required', 'date', 'before_or_equal:today'],
            'alamat'      => ['required', 'string'],
            'no_telp'     => ['required', 'regex:/^\+62[0-9]{9,13}$/'],
            'alergi_obat' => ['nullable', 'string'],
        ]);

        $pasien = Pasien::create($data);

        return response()->json([
            'message' => 'Patient registered successfully.',
            'data'    => $pasien,
        ], 201);
    }

    public function updatePatient(Request $request, int $id): JsonResponse
    {
        $pasien = Pasien::findOrFail($id);

        $data = $request->validate([
            'nik'         => ['sometimes', 'digits:16', Rule::unique('pasien', 'nik')->ignore($pasien->id_pasien, 'id_pasien')],
            'nama'        => ['sometimes', 'string', 'max:100'],
            'tgl_lahir'   => ['sometimes', 'date', 'before_or_equal:today'],
            'alamat'      => ['sometimes', 'string'],
            'no_telp'     => ['sometimes', 'regex:/^\+62[0-9]{9,13}$/'],
            'alergi_obat' => ['nullable', 'string'],
        ]);

        $pasien->update($data);

        return response()->json([
            'message' => 'Patient profile updated successfully.',
            'data'    => $pasien->fresh(),
        ]);
    }

    public function indexVisits(Request $request): JsonResponse
    {
        $query = DB::table('v_antrean_pasien');

        if ($request->filled('tanggal')) {
            $query->where('tanggal_kunjungan', $request->query('tanggal'));
        }
        if ($request->filled('status')) {
            $query->where('status_kunjungan', $request->query('status'));
        }

        $doctors = User::where('role', 'dokter')
            ->where('status_aktif', 'aktif')
            ->select('id_user', 'nama_lengkap', 'spesialisasi')
            ->orderBy('nama_lengkap')
            ->get();

        return response()->json([
            'data'    => $query->get(),
            'doctors' => $doctors,
        ]);
    }

    /**
     * POST /api/visits
     * Enforces active doctor check & duplicate active queue guard (also backed by MySQL trigger).
     */
    public function storeVisit(Request $request): JsonResponse
    {
        $data = $request->validate([
            'id_pasien' => ['required', 'integer', 'exists:pasien,id_pasien'],
            'id_dokter' => ['required', 'integer', 'exists:users,id_user'],
            'keluhan'   => ['nullable', 'string'],
        ]);

        $doctor = User::where('id_user', $data['id_dokter'])
            ->where('role', 'dokter')
            ->where('status_aktif', 'aktif')
            ->first();

        if (!$doctor) {
            return response()->json([
                'message' => 'Selected doctor is invalid or inactive.',
            ], 422);
        }

        $today = Carbon::today()->toDateString();
        $duplicate = Kunjungan::where('id_pasien', $data['id_pasien'])
            ->where('id_dokter', $data['id_dokter'])
            ->whereDate('tgl_kunjung', $today)
            ->whereIn('status', ['menunggu', 'diperiksa'])
            ->exists();

        if ($duplicate) {
            return response()->json([
                'message' => 'Patient already has an active queue (menunggu/diperiksa) for this doctor today.',
            ], 422);
        }

        $visit = Kunjungan::create([
            'id_pasien'   => $data['id_pasien'],
            'id_dokter'   => $data['id_dokter'],
            'tgl_kunjung' => now(),
            'status'      => 'menunggu',
            'keluhan'     => $data['keluhan'] ?? null,
        ]);

        return response()->json([
            'message' => 'Visit queue created successfully.',
            'data'    => $visit->load(['pasien', 'dokter:id_user,nama_lengkap,spesialisasi']),
        ], 201);
    }

    /**
     * PATCH /api/visits/{id}/cancel
     */
    public function cancelVisit(int $id): JsonResponse
    {
        $visit = Kunjungan::findOrFail($id);

        if ($visit->status !== 'menunggu') {
            return response()->json([
                'message' => 'Only visits with status "menunggu" can be cancelled.',
            ], 422);
        }

        $visit->status = 'batal';
        $visit->save();

        return response()->json([
            'message' => 'Visit cancelled successfully.',
            'data'    => $visit,
        ]);
    }

    /**
     * GET /api/visits/{id}/medical-letter
     * Accessible by Dokter and Pendaftaran ONLY when kunjungan.status === 'selesai'.
     */
    public function medicalLetter(Request $request, int $id): JsonResponse
    {
        $letter = DB::table('v_surat_medis')->where('id_kunjungan', $id)->first();

        if (!$letter) {
            return response()->json([
                'message' => 'Medical certificate/referral is only available after the medical examination is completed (status: selesai).',
            ], 422);
        }

        $type = $request->query('type', 'surat_sakit');

        return response()->json([
            'data' => [
                'clinic_name'   => 'Klinik Pratama Sehat Bersama',
                'document_type' => $type === 'rujukan' ? 'Surat Rujukan Medis' : 'Surat Keterangan Sakit',
                'issued_at'     => now()->toDateTimeString(),
                'visit'         => $letter,
            ],
        ]);
    }
}
