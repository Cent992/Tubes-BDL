<?php

namespace App\Services;

use App\Models\DetailResep;
use App\Models\Obat;
use App\Models\Pasien;
use App\Models\Resep;
use Illuminate\Support\Facades\DB;
use InvalidArgumentException;

/**
 * Coordinates MySQL Stored Procedures (FEFO allocation, Stock Opname, Unified Payment)
 * and allergy validation inside atomic database transactions.
 */
class FefoService
{
    /**
     * Checks whether any prescribed medicine name conflicts with the patient's allergy record.
     *
     * @param  Pasien  $pasien
     * @param  array<int, array{id_obat:int}>  $items
     * @return array<int, string> List of conflicting medicine names
     */
    public function detectAllergyConflicts(Pasien $pasien, array $items): array
    {
        $allergyRaw = trim((string) ($pasien->alergi_obat ?? ''));
        if ($allergyRaw === '' || strtolower($allergyRaw) === 'tidak ada') {
            return [];
        }

        $allergyTokens = array_filter(
            array_map(fn ($t) => strtolower(trim($t)), preg_split('/[,;\n]+/', $allergyRaw) ?: [])
        );

        $obatIds = array_map(fn ($i) => (int) $i['id_obat'], $items);
        $obatMap = Obat::whereIn('id_obat', $obatIds)->pluck('nama_obat', 'id_obat');

        $conflicts = [];
        foreach ($items as $item) {
            $namaObat = (string) ($obatMap[(int) $item['id_obat']] ?? '');
            $namaLower = strtolower($namaObat);
            $firstWord = explode(' ', $namaLower)[0] ?? '';

            foreach ($allergyTokens as $token) {
                if ($token !== '' && (str_contains($namaLower, $token) || ($firstWord !== '' && str_contains($token, $firstWord)))) {
                    $conflicts[] = $namaObat;
                    break;
                }
            }
        }

        return array_values(array_unique($conflicts));
    }

    /**
     * Executes FEFO allocation via MySQL stored procedure sp_potong_stok_fefo.
     * Supports full redemption (Tebus Penuh), partial redemption (Tebus Sebagian),
     * and outside redemption (Tebus Luar / jumlah_tebus = 0).
     *
     * @param  Resep  $resep
     * @param  string $mode  'penuh' | 'sebagian' | 'luar'
     * @param  array<int, array{id_obat:int, jumlah_resep:int, jumlah_tebus:int, aturan_pakai:string}>  $items
     * @return Resep
     */
    public function allocatePrescription(Resep $resep, string $mode, array $items): Resep
    {
        return DB::transaction(function () use ($resep, $mode, $items) {
            if (!in_array($mode, ['penuh', 'sebagian', 'luar'], true)) {
                throw new InvalidArgumentException('Invalid redemption mode. Must be penuh, sebagian, or luar.');
            }

            // Replace unallocated draft details issued by Doctor before running FEFO batch allocation
            DetailResep::where('id_resep', $resep->id_resep)
                ->whereNull('id_batch')
                ->delete();

            $hasClinicRedemption = false;

            foreach ($items as $item) {
                $idObat      = (int) $item['id_obat'];
                $jumlahResep = (int) $item['jumlah_resep'];
                $aturanPakai = (string) $item['aturan_pakai'];

                $jumlahTebus = match ($mode) {
                    'luar'     => 0,
                    'penuh'    => $jumlahResep,
                    'sebagian' => (int) ($item['jumlah_tebus'] ?? 0),
                };

                if ($jumlahTebus > 0) {
                    $hasClinicRedemption = true;
                }

                // Delegates strict tgl_expired > CURDATE() filtering & batch locking to MySQL SP
                DB::statement('CALL sp_potong_stok_fefo(?, ?, ?, ?, ?)', [
                    $resep->id_resep,
                    $idObat,
                    $jumlahResep,
                    $jumlahTebus,
                    $aturanPakai,
                ]);
            }

            // Tebus Luar completes prescription immediately (total_obat = 0 at Cashier);
            // Tebus Penuh/Sebagian stays 'diproses' (siap bayar) until Cashier marks lunas & Pharmacist hands over.
            $resep->status_tebus = $hasClinicRedemption ? 'diproses' : 'selesai';
            $resep->save();

            return $resep->fresh(['kunjungan.pasien', 'kunjungan.dokter', 'details.obat', 'details.batch']);
        });
    }

    /**
     * Executes Stock Opname adjustment via sp_stock_opname.
     */
    public function performStockOpname(int $idBatch, int $jumlahKurang, string $alasan): void
    {
        DB::transaction(function () use ($idBatch, $jumlahKurang, $alasan) {
            DB::statement('CALL sp_stock_opname(?, ?, ?)', [
                $idBatch,
                $jumlahKurang,
                $alasan,
            ]);
        });
    }

    /**
     * Processes unified billing via sp_proses_pembayaran (blocks double lunas payment).
     */
    public function processUnifiedPayment(int $idKunjungan, int $idCashier, float $biayaJasa, string $metodeBayar): void
    {
        DB::transaction(function () use ($idKunjungan, $idCashier, $biayaJasa, $metodeBayar) {
            DB::statement('CALL sp_proses_pembayaran(?, ?, ?, ?)', [
                $idKunjungan,
                $idCashier,
                $biayaJasa,
                $metodeBayar,
            ]);
        });
    }
}
