<?php

namespace App\Http\Middleware;

use Closure;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

/**
 * Enforces strict 1 Account = 1 Single Role policy and active account status.
 */
class EnsureRole
{
    public function handle(Request $request, Closure $next, string ...$roles): Response
    {
        $user = $request->user();

        if (!$user) {
            return response()->json(['message' => 'Unauthenticated.'], 401);
        }

        if ($user->status_aktif !== 'aktif') {
            return response()->json(['message' => 'Your staff account is inactive.'], 403);
        }

        if (!in_array($user->role, $roles, true)) {
            return response()->json([
                'message' => 'Forbidden: role "' . $user->role . '" cannot access this resource.',
            ], 403);
        }

        return $next($request);
    }
}
