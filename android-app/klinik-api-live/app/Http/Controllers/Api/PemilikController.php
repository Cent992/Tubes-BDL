<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

/**
 * Strictly Read-Only Executive Reports for Clinic Owner (role: pemilik).
 */
class PemilikController extends Controller
{
    /**
     * GET /api/owner/reports/finance
     */
    public function financeReport(Request $request): JsonResponse
    {
        $query = DB::table('v_laporan_keuangan');

        if ($request->filled('from')) {
            $query->where('tanggal', '>=', $request->query('from'));
        }
        if ($request->filled('to')) {
            $query->where('tanggal', '<=', $request->query('to'));
        }

        $rows = $query->get();

        return response()->json([
            'summary' => [
                'total_transactions' => $rows->count(),
                'total_biaya_jasa'   => (float) $rows->sum('biaya_jasa'),
                'total_obat'         => (float) $rows->sum('total_obat'),
                'grand_total'        => (float) $rows->sum('total_bayar'),
            ],
            'data' => $rows,
        ]);
    }

    /**
     * GET /api/owner/reports/stock
     */
    public function stockReport(): JsonResponse
    {
        $summary = DB::table('v_stok_obat_fefo')->orderBy('nama_obat', 'asc')->get();

        $expiringSoon = DB::table('batch_obat as b')
            ->join('obat as o', 'o.id_obat', '=', 'b.id_obat')
            ->select('b.id_batch', 'o.nama_obat', 'b.no_batch', 'b.tgl_expired', 'b.stok_tersedia')
            ->where('b.stok_tersedia', '>', 0)
            ->orderBy('b.tgl_expired', 'asc')
            ->get();

        return response()->json([
            'data' => [
                'stock_summary' => $summary,
                'batches'       => $expiringSoon,
            ],
        ]);
    }

    /**
     * GET /api/owner/reports/audit-rm
     */
    public function auditRmReport(): JsonResponse
    {
        $rows = DB::table('v_laporan_audit_rm')->limit(200)->get();
        return response()->json(['data' => $rows]);
    }
}
