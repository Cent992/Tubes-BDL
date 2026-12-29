<?php

use App\Http\Middleware\EnsureRole;
use Illuminate\Database\QueryException;
use Illuminate\Foundation\Application;
use Illuminate\Foundation\Configuration\Exceptions;
use Illuminate\Foundation\Configuration\Middleware;
use Illuminate\Http\Request;

return Application::configure(basePath: dirname(__DIR__))
    ->withRouting(
        api: __DIR__.'/../routes/api.php',
        health: '/up',
    )
    ->withMiddleware(function (Middleware $middleware) {
        $middleware->alias([
            'role' => EnsureRole::class,
        ]);
    })
    ->withExceptions(function (Exceptions $exceptions) {
        // Convert MySQL SIGNAL SQLSTATE '45000' trigger/procedure errors into clean 422 JSON responses
        $exceptions->render(function (QueryException $e, Request $request) {
            if ($request->is('api/*') && $e->getCode() === '45000') {
                $rawMessage = $e->errorInfo[2] ?? $e->getMessage();
                return response()->json([
                    'message' => $rawMessage,
                    'error_code' => 'DB_RULE_VIOLATION',
                ], 422);
            }
            return null;
        });
    })
    ->create();
