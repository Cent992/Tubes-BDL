<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\BatchObat;
use App\Models\Resep;
use App\Models\Transaksi;
use App\Services\FefoService;
use Carbon\Carbon;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

class ApotekerController extends Controller
{
    public function __construct(private readonly FefoService $fefoService) {}

    /**
     * GET /api/pharmacy/prescriptions
     * Lists incoming and processed E-Prescriptions with patient allergy info & payment status.
     */
    public function indexPrescriptions(Request $request): JsonResponse
    {
        $query = Resep::with([
            'kunjungan.pasien',
            'kunjungan.dokter:id_user,nama_lengkap,spesialisasi',
            'kunjungan.transaksi',
            'details.obat',
            'details.batch',
        ])->orderBy('tgl_resep', 'desc');

        if ($request->filled('status_tebus')) {
            $query->where('status_tebus', $request->query('status_tebus'));
        }

        return response()->json(['data' => $query->limit(100)->get()]);
    }

    /**
     * POST /api/pharmacy/prescriptions/{id}/validate-fefo
     * Supports 3 modes:
     *  - 'penuh'    (Tebus Penuh: full FEFO allocation -> status_tebus = 'diproses')
     *  - 'sebagian' (Tebus Sebagian: partial FEFO allocation -> status_tebus = 'diproses' + Salinan Resep)
     *  - 'luar'     (Tebus Luar: jumlah_tebus = 0, no deduction -> status_tebus = 'selesai' + Salinan Resep)
     */
    public function validateFefo(Request $request, int $id): JsonResponse
    {
        $resep = Resep::with(['kunjungan.pasien', 'details'])->findOrFail($id);

        if (!in_array($resep->status_tebus, ['baru', 'tertunda'], true)) {
            return response()->json([
                'message' => 'Prescription has already been processed (status: ' . $resep->status_tebus . ').',
            ], 422);
        }

        $data = $request->validate([
            'mode'                  => ['required', 'in:penuh,sebagian,luar'],
            'items'                 => ['required', 'array', 'min:1'],
            'items.*.id_obat'       => ['required', 'integer', 'exists:obat,id_obat'],
            'items.*.jumlah_resep'  => ['required', 'integer', 'min:1'],
            'items.*.jumlah_tebus'  => ['required', 'integer', 'min:0'],
            'items.*.aturan_pakai'  => ['required', 'string', 'max:100'],
        ]);

        // Re-check patient allergies before allocating
        $conflicts = $this->fefoService->detectAllergyConflicts($resep->kunjungan->pasien, $data['items']);
        if (!empty($conflicts)) {
            return response()->json([
                'message'    => 'Unsafe prescription: matches patient allergy record (' . implode(', ', $conflicts) . '). Defer to Doctor instead.',
                'error_code' => 'ALLERGY_CONFLICT',
                'conflicts'  => $conflicts,
            ], 422);
        }

        $updated = $this->fefoService->allocatePrescription($resep, $data['mode'], $data['items']);

        return response()->json([
            'message' => match ($data['mode']) {
                'luar'     => 'Outside redemption recorded (total_obat = 0). Salinan Resep is ready to print.',
                'sebagian' => 'Partial FEFO allocation completed. Ready for Cashier payment & Salinan Resep printing.',
                default    => 'Full FEFO allocation completed. Ready for Cashier payment (siap bayar).',
            },
            'needs_copy_recipe' => in_array($data['mode'], ['sebagian', 'luar'], true),
            'data'              => $updated,
        ]);
    }

    /**
     * POST /api/pharmacy/prescriptions/{id}/defer
     * Sets status_tebus = 'tertunda' (never 'batal') with revision note for the Doctor.
     */
    public function defer(Request $request, int $id): JsonResponse
    {
        $resep = Resep::findOrFail($id);

        $data = $request->validate([
            'catatan_revisi' => ['required', 'string', 'min:3', 'max:255'],
        ]);

        if ($resep->status_tebus === 'selesai') {
            return response()->json(['message' => 'Completed prescription cannot be deferred.'], 422);
        }

        $resep->status_tebus = 'tertunda';
        $resep->save();

        return response()->json([
            'message'        => 'Prescription status updated to tertunda and revision note sent to Doctor.',
            'catatan_revisi' => $data['catatan_revisi'],
            'data'           => $resep->fresh(),
        ]);
    }

    /**
     * POST /api/pharmacy/prescriptions/{id}/handover
     * Strictly verifies transaksi.status_bayar === 'lunas' before handing over medicine & closing status_tebus = 'selesai'.
     */
    public function handover(int $id): JsonResponse
    {
        $resep = Resep::with('details')->findOrFail($id);

        if ($resep->status_tebus !== 'diproses') {
            return response()->json([
                'message' => 'Only prescriptions with status "diproses" can be handed over.',
            ], 422);
        }

        $hasPhysicalItems = $resep->details->sum('jumlah_tebus') > 0;
        if ($hasPhysicalItems) {
            $paid = Transaksi::where('id_kunjungan', $resep->id_kunjungan)
                ->where('status_bayar', 'lunas')
                ->exists();

            if (!$paid) {
                return response()->json([
                    'message' => 'Payment at Cashier is not yet lunas. Patient must pay before medicine handover.',
                ], 422);
            }
        }

        $resep->status_tebus = 'selesai';
        $resep->save(); // Also protected by MySQL trigger trg_before_update_resep_cek_lunas

        return response()->json([
            'message' => 'Physical medicine handed over and prescription marked selesai.',
            'data'    => $resep->fresh(['details.obat', 'details.batch']),
        ]);
    }

    /**
     * GET /api/pharmacy/prescriptions/{id}/copy-recipe
     * Generates printable Salinan Resep payload for partial or outside redemption.
     */
    public function copyRecipe(int $id): JsonResponse
    {
        $resep = Resep::with([
            'kunjungan.pasien',
            'kunjungan.dokter:id_user,nama_lengkap,spesialisasi',
            'details.obat',
        ])->findOrFail($id);

        // Group multi-batch allocations by medicine to calculate total redeemed & remaining unredeemed qty
        $grouped = $resep->details->groupBy('id_obat')->map(function ($rows) {
            $first = $rows->first();
            $jumlahResep = (int) $first->jumlah_resep;
            $jumlahTebus = (int) $rows->sum('jumlah_tebus');
            $sisaBelumTebus = max(0, $jumlahResep - $jumlahTebus);

            return [
                'id_obat'          => $first->id_obat,
                'nama_obat'        => $first->obat->nama_obat,
                'satuan'           => $first->obat->satuan,
                'aturan_pakai'     => $first->aturan_pakai,
                'jumlah_resep'     => $jumlahResep,
                'jumlah_tebus'     => $jumlahTebus,
                'sisa_belum_tebus' => $sisaBelumTebus,
                'keterangan'       => $jumlahTebus === 0 ? 'nedet (tebus luar)' : ($sisaBelumTebus === 0 ? 'det' : "det {$jumlahTebus}, sisa {$sisaBelumTebus}"),
            ];
        })->values();

        return response()->json([
            'data' => [
                'clinic_name'   => 'Klinik Pratama Sehat Bersama',
                'document_type' => 'Salinan Resep (Copy Prescription)',
                'id_resep'      => $resep->id_resep,
                'tgl_resep'     => $resep->tgl_resep,
                'printed_at'    => now()->toDateTimeString(),
                'pasien'        => $resep->kunjungan->pasien,
                'dokter'        => $resep->kunjungan->dokter,
                'items'         => $grouped,
            ],
        ]);
    }

    // =========================================================================
    // BATCH STOCK MANAGEMENT & STOCK OPNAME (Admin & Apoteker)
    // =========================================================================

    public function indexBatches(Request $request): JsonResponse
    {
        $query = BatchObat::with('obat:id_obat,nama_obat,satuan,stok_minimal')
            ->orderBy('tgl_expired', 'asc');

        if ($request->filled('id_obat')) {
            $query->where('id_obat', (int) $request->query('id_obat'));
        }
        if ($request->boolean('only_unexpired')) {
            $query->whereDate('tgl_expired', '>', Carbon::today()->toDateString())
                ->where('stok_tersedia', '>', 0);
        }

        return response()->json(['data' => $query->get()]);
    }

    /**
     * POST /api/batches
     * Validates: tgl_expired > today, stok_tersedia > 0, and unique (id_obat, no_batch).
     */
    public function storeBatch(Request $request): JsonResponse
    {
        $data = $request->validate([
            'id_obat'       => ['required', 'integer', 'exists:obat,id_obat'],
            'no_batch'      => ['required', 'string', 'max:50'],
            'tgl_expired'   => ['required', 'date', 'after:today'],
            'stok_tersedia' => ['required', 'integer', 'min:1'],
        ]);

        $exists = BatchObat::where('id_obat', $data['id_obat'])
            ->where('no_batch', $data['no_batch'])
            ->exists();

        if ($exists) {
            return response()->json([
                'message' => 'Combination of medicine and batch number (id_obat + no_batch) already exists.',
            ], 422);
        }

        $batch = BatchObat::create($data);

        return response()->json([
            'message' => 'Medicine batch recorded successfully.',
            'data'    => $batch->load('obat'),
        ], 201);
    }

    /**
     * POST /api/batches/{id}/opname
     * Executes Stock Opname via sp_stock_opname (qty > 0 && qty <= stok_tersedia, reason required).
     */
    public function stockOpname(Request $request, int $id): JsonResponse
    {
        $batch = BatchObat::findOrFail($id);

        $data = $request->validate([
            'jumlah_kurang' => ['required', 'integer', 'min:1', 'max:' . $batch->stok_tersedia],
            'alasan'        => ['required', 'string', 'max:100'],
        ]);

        $this->fefoService->performStockOpname(
            $batch->id_batch,
            (int) $data['jumlah_kurang'],
            $data['alasan']
        );

        return response()->json([
            'message' => 'Stock opname adjustment saved successfully.',
            'data'    => $batch->fresh('obat'),
        ]);
    }
}
