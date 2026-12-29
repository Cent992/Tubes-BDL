<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\DetailResep;
use App\Models\Kunjungan;
use App\Models\Obat;
use App\Models\Resep;
use App\Services\FefoService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

class DokterController extends Controller
{
    public function __construct(private readonly FefoService $fefoService) {}

    /**
     * GET /api/doctor/queue
     * Returns waiting/active visits AND today's completed visits assigned to the logged-in doctor,
     * including existing keluhan/diagnosis/tindakan so the EMR form pre-fills cleanly.
     */
    public function queue(Request $request): JsonResponse
    {
        $doctorId = $request->user()->id_user;

        $queue = DB::table('v_antrean_pasien as v')
            ->join('kunjungan as k', 'k.id_kunjungan', '=', 'v.id_kunjungan')
            ->where('v.id_dokter', $doctorId)
            ->whereIn('v.status_kunjungan', ['menunggu', 'diperiksa', 'selesai'])
            ->select(
                'v.*',
                'k.keluhan',
                'k.diagnosis',
                'k.tindakan'
            )
            ->orderByRaw("FIELD(v.status_kunjungan, 'diperiksa', 'menunggu', 'selesai')")
            ->orderBy('k.tgl_kunjung', 'desc')
            ->limit(150)
            ->get();

        return response()->json(['data' => $queue]);
    }

    /**
     * GET /api/doctor/patients/{id}/history
     */
    public function patientHistory(int $id): JsonResponse
    {
        $history = Kunjungan::with([
            'dokter:id_user,nama_lengkap,spesialisasi',
            'resep.details.obat:id_obat,nama_obat,satuan',
            'auditLogs.user:id_user,nama_lengkap',
        ])
            ->where('id_pasien', $id)
            ->orderBy('tgl_kunjung', 'desc')
            ->get();

        return response()->json(['data' => $history]);
    }

    /**
     * PUT /api/doctor/visits/{id}/examine
     * Records keluhan, diagnosis, tindakan and updates status ('diperiksa' or 'selesai').
     */
    public function examine(Request $request, int $id): JsonResponse
    {
        $visit = Kunjungan::findOrFail($id);

        if ($visit->id_dokter !== $request->user()->id_user) {
            return response()->json(['message' => 'Forbidden: visit is assigned to another doctor.'], 403);
        }

        if (in_array($visit->status, ['selesai', 'batal'], true)) {
            return response()->json(['message' => 'Visit is already finalized and cannot be modified.'], 422);
        }

        $data = $request->validate([
            'keluhan'   => ['required', 'string'],
            'diagnosis' => ['required', 'string'],
            'tindakan'  => ['required', 'string'],
            'status'    => ['required', 'in:diperiksa,selesai'],
        ]);

        DB::transaction(function () use ($visit, $data, $request) {
            DB::statement('SET @current_user_id = ?', [$request->user()->id_user]);
            $visit->update($data);
        });

        return response()->json([
            'message' => 'Medical examination saved successfully.',
            'data'    => $visit->fresh(['pasien', 'resep.details.obat']),
        ]);
    }

    /**
     * PATCH /api/doctor/visits/{id}/revise-diagnosis
     * Strictly allowed ONLY while status === 'diperiksa' and new diagnosis differs from old.
     * Fires trg_before_update_kunjungan_revisi & trg_after_update_kunjungan_diagnosis.
     */
    public function reviseDiagnosis(Request $request, int $id): JsonResponse
    {
        $visit = Kunjungan::findOrFail($id);

        if ($visit->id_dokter !== $request->user()->id_user) {
            return response()->json(['message' => 'Forbidden: visit is assigned to another doctor.'], 403);
        }

        $data = $request->validate([
            'diagnosis' => ['required', 'string', 'min:2'],
        ]);

        if ($visit->status !== 'diperiksa') {
            return response()->json([
                'message' => 'Diagnosis revision is only permitted while visit status is "diperiksa".',
            ], 422);
        }

        if (trim((string) $visit->diagnosis) === trim($data['diagnosis'])) {
            return response()->json([
                'message' => 'New diagnosis must differ from the existing diagnosis.',
            ], 422);
        }

        DB::transaction(function () use ($visit, $data, $request) {
            DB::statement('SET @current_user_id = ?', [$request->user()->id_user]);
            $visit->diagnosis = trim($data['diagnosis']);
            $visit->save();
        });

        return response()->json([
            'message' => 'Diagnosis revised and recorded in log_audit_rm.',
            'data'    => $visit->fresh(['auditLogs']),
        ]);
    }

    /**
     * POST /api/doctor/prescriptions
     * Paperless digital E-Resep creation with automatic patient allergy validation.
     */
    public function storePrescription(Request $request): JsonResponse
    {
        $data = $request->validate([
            'id_kunjungan'          => ['required', 'integer', 'exists:kunjungan,id_kunjungan'],
            'items'                 => ['required', 'array', 'min:1'],
            'items.*.id_obat'       => ['required', 'integer', 'exists:obat,id_obat'],
            'items.*.jumlah_resep'  => ['required', 'integer', 'min:1'],
            'items.*.aturan_pakai'  => ['required', 'string', 'max:100'],
        ]);

        $visit = Kunjungan::with('pasien')->findOrFail($data['id_kunjungan']);

        if ($visit->id_dokter !== $request->user()->id_user) {
            return response()->json(['message' => 'Forbidden: visit is assigned to another doctor.'], 403);
        }

        if ($visit->status === 'batal') {
            return response()->json(['message' => 'Cannot issue E-Resep for a cancelled visit.'], 422);
        }

        // Automatic allergy check before saving (also enforced at DB layer by trg_before_insert_detail_resep_alergi)
        $allergyConflicts = $this->fefoService->detectAllergyConflicts($visit->pasien, $data['items']);
        if (!empty($allergyConflicts)) {
            return response()->json([
                'message'    => 'Allergy warning! Prescribed medicine conflicts with patient allergy record: ' . implode(', ', $allergyConflicts),
                'error_code' => 'ALLERGY_CONFLICT',
                'conflicts'  => $allergyConflicts,
                'alergi_obat' => $visit->pasien->alergi_obat,
            ], 422);
        }

        $resep = DB::transaction(function () use ($visit, $data) {
            $resep = Resep::firstOrCreate(
                ['id_kunjungan' => $visit->id_kunjungan],
                ['tgl_resep' => now(), 'status_tebus' => 'baru']
            );

            // Reset draft items if doctor is revising a deferred ('tertunda') or 'baru' E-Resep
            if (in_array($resep->status_tebus, ['baru', 'tertunda'], true)) {
                DetailResep::where('id_resep', $resep->id_resep)->whereNull('id_batch')->delete();
                $resep->status_tebus = 'baru';
                $resep->tgl_resep = now();
                $resep->save();
            }

            $obatPrices = Obat::whereIn('id_obat', array_column($data['items'], 'id_obat'))
                ->pluck('harga_jual', 'id_obat');

            foreach ($data['items'] as $item) {
                DetailResep::create([
                    'id_resep'     => $resep->id_resep,
                    'id_obat'      => (int) $item['id_obat'],
                    'id_batch'     => null,
                    'jumlah_resep' => (int) $item['jumlah_resep'],
                    'jumlah_tebus' => 0,
                    'harga_satuan' => (float) ($obatPrices[(int) $item['id_obat']] ?? 0),
                    'aturan_pakai' => $item['aturan_pakai'],
                ]);
            }

            return $resep->fresh(['details.obat']);
        });

        return response()->json([
            'message' => 'Paperless E-Resep sent to Pharmacy queue successfully.',
            'data'    => $resep,
        ], 201);
    }

    /**
     * GET /api/alerts/low-stock
     * Real-time unexpired FEFO stock overview & minimum stock alert logs (Dokter & Apoteker).
     */
    public function lowStockAlerts(): JsonResponse
    {
        $lowStockItems = DB::table('v_stok_obat_fefo')
            ->where('status_stok', 'MENIPIS')
            ->orderBy('total_stok_aktif', 'asc')
            ->get();

        $recentLogs = DB::table('log_peringatan as lp')
            ->join('obat as o', 'o.id_obat', '=', 'lp.id_obat')
            ->select('lp.id_log', 'lp.id_obat', 'o.nama_obat', 'lp.pesan_peringatan', 'lp.tgl_log')
            ->orderBy('lp.tgl_log', 'desc')
            ->limit(50)
            ->get();

        return response()->json([
            'data' => [
                'low_stock_medicines' => $lowStockItems,
                'recent_alerts'       => $recentLogs,
            ],
        ]);
    }
}
