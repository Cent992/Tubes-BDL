<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Models\User;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Hash;

class AuthController extends Controller
{
    /**
     * POST /api/auth/login
     * Enforces active status_aktif check and returns Sanctum token + single role.
     */
    public function login(Request $request): JsonResponse
    {
        $credentials = $request->validate([
            'username' => ['required', 'string'],
            'password' => ['required', 'string'],
        ]);

        $user = User::where('username', $credentials['username'])->first();

        if (!$user || !Hash::check($credentials['password'], $user->password)) {
            return response()->json([
                'message' => 'Invalid username or password.',
            ], 401);
        }

        if ($user->status_aktif !== 'aktif') {
            return response()->json([
                'message' => 'Account is deactivated. Contact clinic Admin.',
            ], 403);
        }

        $token = $user->createToken('klinik-mobile-' . $user->role)->plainTextToken;

        return response()->json([
            'token' => $token,
            'user' => [
                'id_user'      => $user->id_user,
                'username'     => $user->username,
                'nama_lengkap' => $user->nama_lengkap,
                'role'         => $user->role,
                'spesialisasi' => $user->spesialisasi,
                'status_aktif' => $user->status_aktif,
            ],
        ]);
    }

    /**
     * POST /api/auth/logout
     */
    public function logout(Request $request): JsonResponse
    {
        $request->user()?->currentAccessToken()?->delete();

        return response()->json([
            'message' => 'Logged out successfully.',
        ]);
    }

    /**
     * GET /api/auth/me
     */
    public function me(Request $request): JsonResponse
    {
        $user = $request->user();

        return response()->json([
            'user' => [
                'id_user'      => $user->id_user,
                'username'     => $user->username,
                'nama_lengkap' => $user->nama_lengkap,
                'role'         => $user->role,
                'spesialisasi' => $user->spesialisasi,
                'status_aktif' => $user->status_aktif,
            ],
        ]);
    }
}
