<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\Kunjungan;
use App\Models\Transaksi;
use App\Services\FefoService;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

class KasirController extends Controller
{
    public function __construct(private readonly FefoService $fefoService) {}

    /**
     * GET /api/cashier/bills
     * Lists completed visits ready for unified billing alongside calculated medicine subtotal.
     */
    public function pendingBills(): JsonResponse
    {
        $visits = Kunjungan::with([
            'pasien',
            'dokter:id_user,nama_lengkap,spesialisasi',
            'resep.details.obat',
            'transaksi',
        ])
            ->where('status', 'selesai')
            ->orderBy('tgl_kunjung', 'desc')
            ->limit(100)
            ->get()
            ->map(function (Kunjungan $visit) {
                $totalObat = 0.0;
                if ($visit->resep && $visit->resep->status_tebus !== 'tertunda') {
                    $totalObat = (float) $visit->resep->details
                        ->filter(fn ($d) => $d->id_batch !== null && $d->jumlah_tebus > 0)
                        ->sum(fn ($d) => $d->jumlah_tebus * $d->harga_satuan);
                }

                return [
                    'id_kunjungan'  => $visit->id_kunjungan,
                    'tgl_kunjung'   => $visit->tgl_kunjung,
                    'pasien'        => $visit->pasien,
                    'dokter'        => $visit->dokter,
                    'status_resep'  => $visit->resep?->status_tebus ?? 'tanpa_resep',
                    'total_obat'    => $totalObat,
                    'status_bayar'  => $visit->transaksi?->status_bayar ?? 'belum_lunas',
                    'id_transaksi'  => $visit->transaksi?->id_transaksi,
                    'transaksi'     => $visit->transaksi,
                ];
            });

        return response()->json(['data' => $visits]);
    }

    /**
     * POST /api/cashier/transactions
     * Executes sp_proses_pembayaran: prevents double lunas payment, computes biaya_jasa + total_obat
     * (total_obat = 0 for outside redemption), and stores id_user (Cashier), metode_bayar, status_bayar = 'lunas'.
     */
    public function storeTransaction(Request $request): JsonResponse
    {
        $data = $request->validate([
            'id_kunjungan' => ['required', 'integer', 'exists:kunjungan,id_kunjungan'],
            'biaya_jasa'   => ['required', 'numeric', 'min:0'],
            'metode_bayar' => ['required', 'in:tunai,qris,debit,transfer'],
        ]);

        $visit = Kunjungan::with('resep')->findOrFail($data['id_kunjungan']);
        if ($visit->status !== 'selesai') {
            return response()->json([
                'message' => 'Cannot process payment: medical examination is not yet selesai.',
            ], 422);
        }

        if ($visit->resep && $visit->resep->status_tebus === 'baru') {
            return response()->json([
                'message' => 'Cannot process payment: E-Resep has not yet been validated by Pharmacist.',
            ], 422);
        }

        $this->fefoService->processUnifiedPayment(
            (int) $data['id_kunjungan'],
            (int) $request->user()->id_user,
            (float) $data['biaya_jasa'],
            (string) $data['metode_bayar']
        );

        $transaksi = Transaksi::with([
            'kunjungan.pasien',
            'kunjungan.dokter:id_user,nama_lengkap,spesialisasi',
            'kunjungan.resep.details.obat',
            'kasir:id_user,nama_lengkap',
        ])->where('id_kunjungan', $data['id_kunjungan'])->firstOrFail();

        return response()->json([
            'message' => 'Unified payment completed (status: lunas).',
            'data'    => $transaksi,
        ], 201);
    }

    /**
     * GET /api/cashier/transactions/{id}/receipt
     * Returns printable unified receipt (Struk Pembayaran).
     */
    public function receipt(int $id): JsonResponse
    {
        $transaksi = Transaksi::with([
            'kunjungan.pasien',
            'kunjungan.dokter:id_user,nama_lengkap,spesialisasi',
            'kunjungan.resep.details.obat',
            'kunjungan.resep.details.batch',
            'kasir:id_user,nama_lengkap',
        ])->findOrFail($id);

        $totalFn = DB::selectOne('SELECT fn_hitung_total_tagihan(?) AS total_verifikasi', [$transaksi->id_kunjungan]);

        return response()->json([
            'data' => [
                'clinic_name'      => 'Klinik Pratama Sehat Bersama',
                'document_type'    => 'Struk Pembayaran Terpadu',
                'transaksi'        => $transaksi,
                'total_verifikasi' => (float) ($totalFn->total_verifikasi ?? $transaksi->total_bayar),
            ],
        ]);
    }
}
