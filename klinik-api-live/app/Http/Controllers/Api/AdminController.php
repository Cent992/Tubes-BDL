<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\BatchObat;
use App\Models\DetailResep;
use App\Models\LogAuditRm;
use App\Models\LogPeringatan;
use App\Models\Obat;
use App\Models\User;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;
use Illuminate\Validation\Rule;

class AdminController extends Controller
{
    private const VALID_ROLES = ['admin', 'pendaftaran', 'dokter', 'apoteker', 'kasir', 'pemilik'];

    // =========================================================================
    // STAFF ACCOUNT MANAGEMENT (Strict 1 Account = 1 Role)
    // =========================================================================

    public function indexUsers(Request $request): JsonResponse
    {
        $query = User::query()->orderBy('id_user', 'asc');

        if ($request->filled('role')) {
            $query->where('role', $request->string('role'));
        }
        if ($request->filled('status_aktif')) {
            $query->where('status_aktif', $request->string('status_aktif'));
        }

        return response()->json(['data' => $query->get()]);
    }

    public function storeUser(Request $request): JsonResponse
    {
        $data = $request->validate([
            'username'     => ['required', 'string', 'max:100', 'unique:users,username'],
            'nama_lengkap' => ['required', 'string', 'max:100'],
            'role'         => ['required', Rule::in(self::VALID_ROLES)],
            'spesialisasi' => ['nullable', 'string', 'max:100'],
            'password'     => ['required', 'string', 'min:6'],
        ]);

        if ($data['role'] !== 'dokter') {
            $data['spesialisasi'] = null;
        }

        $user = User::create([
            'username'     => $data['username'],
            'nama_lengkap' => $data['nama_lengkap'],
            'role'         => $data['role'],
            'spesialisasi' => $data['spesialisasi'] ?? null,
            'status_aktif' => 'aktif',
            'password'     => Hash::make($data['password']),
        ]);

        return response()->json([
            'message' => 'Staff account created successfully.',
            'data'    => $user,
        ], 201);
    }

    public function updateUser(Request $request, int $id): JsonResponse
    {
        $user = User::findOrFail($id);

        $data = $request->validate([
            'username'     => ['sometimes', 'string', 'max:100', Rule::unique('users', 'username')->ignore($user->id_user, 'id_user')],
            'nama_lengkap' => ['sometimes', 'string', 'max:100'],
            'role'         => ['sometimes', Rule::in(self::VALID_ROLES)],
            'spesialisasi' => ['nullable', 'string', 'max:100'],
            'status_aktif' => ['sometimes', Rule::in(['aktif', 'nonaktif'])],
            'password'     => ['nullable', 'string', 'min:6'],
        ]);

        // Prevent self-deactivation or deactivating the last active admin via update endpoint too
        if (($data['status_aktif'] ?? null) === 'nonaktif') {
            if ($request->user()->id_user === $user->id_user) {
                return response()->json(['message' => 'You cannot deactivate your currently logged-in account.'], 422);
            }
            if ($user->role === 'admin' && User::where('role', 'admin')->where('status_aktif', 'aktif')->where('id_user', '!=', $user->id_user)->count() === 0) {
                return response()->json(['message' => 'Cannot deactivate the last remaining active admin account.'], 422);
            }
        }

        if (isset($data['password']) && $data['password'] !== '') {
            $data['password'] = Hash::make($data['password']);
        } else {
            unset($data['password']);
        }

        $targetRole = $data['role'] ?? $user->role;
        if ($targetRole !== 'dokter') {
            $data['spesialisasi'] = null;
        }

        $user->update($data);

        return response()->json([
            'message' => 'Staff account updated successfully.',
            'data'    => $user->fresh(),
        ]);
    }

    /**
     * PATCH /api/admin/users/{id}/deactivate
     * Enforces guard: cannot deactivate own active session OR last remaining active admin.
     */
    public function deactivateUser(Request $request, int $id): JsonResponse
    {
        $target = User::findOrFail($id);

        if ($request->user()->id_user === $target->id_user) {
            return response()->json([
                'message' => 'Cannot deactivate your own currently logged-in account.',
            ], 422);
        }

        if ($target->role === 'admin' && $target->status_aktif === 'aktif') {
            $otherActiveAdmins = User::where('role', 'admin')
                ->where('status_aktif', 'aktif')
                ->where('id_user', '!=', $target->id_user)
                ->count();

            if ($otherActiveAdmins === 0) {
                return response()->json([
                    'message' => 'Cannot deactivate the last remaining active admin account.',
                ], 422);
            }
        }

        $target->status_aktif = 'nonaktif';
        $target->save(); // Also guarded at MySQL layer by trg_before_update_users_last_admin
        $target->tokens()->delete();

        return response()->json([
            'message' => 'Staff account deactivated successfully.',
            'data'    => $target,
        ]);
    }

    // =========================================================================
    // MEDICINE MASTER CATALOG CRUD
    // =========================================================================

    public function indexObat(): JsonResponse
    {
        $rows = DB::table('v_stok_obat_fefo')->orderBy('nama_obat', 'asc')->get();
        return response()->json(['data' => $rows]);
    }

    public function storeObat(Request $request): JsonResponse
    {
        $data = $request->validate([
            'nama_obat'    => ['required', 'string', 'max:100'],
            'satuan'       => ['required', 'string', 'max:30'],
            'harga_jual'   => ['required', 'numeric', 'min:0'],
            'stok_minimal' => ['required', 'integer', 'min:0'],
        ]);

        $obat = Obat::create($data);

        return response()->json([
            'message' => 'Medicine master record created successfully.',
            'data'    => $obat,
        ], 201);
    }

    public function updateObat(Request $request, int $id): JsonResponse
    {
        $obat = Obat::findOrFail($id);

        $data = $request->validate([
            'nama_obat'    => ['sometimes', 'string', 'max:100'],
            'satuan'       => ['sometimes', 'string', 'max:30'],
            'harga_jual'   => ['sometimes', 'numeric', 'min:0'],
            'stok_minimal' => ['sometimes', 'integer', 'min:0'],
        ]);

        $obat->update($data);

        return response()->json([
            'message' => 'Medicine master record updated successfully.',
            'data'    => $obat->fresh(),
        ]);
    }

    /**
     * DELETE /api/admin/obat/{id}
     * Guard: cannot delete if referenced by batch_obat or detail_resep.
     */
    public function destroyObat(int $id): JsonResponse
    {
        $obat = Obat::findOrFail($id);

        $hasBatches = BatchObat::where('id_obat', $obat->id_obat)->exists();
        $hasPrescriptionDetails = DetailResep::where('id_obat', $obat->id_obat)->exists();

        if ($hasBatches || $hasPrescriptionDetails) {
            return response()->json([
                'message' => 'Cannot delete medicine because it is already linked to batch_obat or detail_resep.',
            ], 422);
        }

        $obat->delete();

        return response()->json([
            'message' => 'Medicine master record deleted successfully.',
        ]);
    }

    // =========================================================================
    // SYSTEM LOGS (Low Stock Alerts + Medical Record Audit Trail)
    // =========================================================================

    public function systemLogs(): JsonResponse
    {
        $stockAlerts = LogPeringatan::with('obat:id_obat,nama_obat,satuan')
            ->orderBy('tgl_log', 'desc')
            ->limit(100)
            ->get();

        $auditRm = DB::table('v_laporan_audit_rm')->limit(100)->get();

        return response()->json([
            'data' => [
                'log_peringatan' => $stockAlerts,
                'log_audit_rm'   => $auditRm,
            ],
        ]);
    }
}
