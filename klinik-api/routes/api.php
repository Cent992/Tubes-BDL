<?php

use App\Http\Controllers\Api\AdminController;
use App\Http\Controllers\Api\ApotekerController;
use App\Http\Controllers\Api\AuthController;
use App\Http\Controllers\Api\DokterController;
use App\Http\Controllers\Api\KasirController;
use App\Http\Controllers\Api\PemilikController;
use App\Http\Controllers\Api\PendaftaranController;
use Illuminate\Support\Facades\Route;

// Public Authentication
Route::post('/auth/login', [AuthController::class, 'login']);

// Protected Routes (Sanctum Token + Strict Single-Role Middleware)
Route::middleware('auth:sanctum')->group(function () {
    Route::post('/auth/logout', [AuthController::class, 'logout']);
    Route::get('/auth/me', [AuthController::class, 'me']);

    // Admin Routes
    Route::middleware('role:admin')->prefix('admin')->group(function () {
        Route::get('/users', [AdminController::class, 'indexUsers']);
        Route::post('/users', [AdminController::class, 'storeUser']);
        Route::put('/users/{id}', [AdminController::class, 'updateUser']);
        Route::patch('/users/{id}/deactivate', [AdminController::class, 'deactivateUser']);

        Route::get('/obat', [AdminController::class, 'indexObat']);
        Route::post('/obat', [AdminController::class, 'storeObat']);
        Route::put('/obat/{id}', [AdminController::class, 'updateObat']);
        Route::delete('/obat/{id}', [AdminController::class, 'destroyObat']);

        Route::get('/logs', [AdminController::class, 'systemLogs']);
    });

    // Shared Read-Only Medicine Catalog (for Doctor E-Resep & Pharmacist)
    Route::middleware('role:admin,dokter,apoteker')->get('/obat', [AdminController::class, 'indexObat']);

    // Registration (Pendaftaran) Routes
    Route::middleware('role:pendaftaran')->group(function () {
        Route::get('/patients', [PendaftaranController::class, 'indexPatients']);
        Route::post('/patients', [PendaftaranController::class, 'storePatient']);
        Route::put('/patients/{id}', [PendaftaranController::class, 'updatePatient']);

        Route::get('/visits', [PendaftaranController::class, 'indexVisits']);
        Route::post('/visits', [PendaftaranController::class, 'storeVisit']);
        Route::patch('/visits/{id}/cancel', [PendaftaranController::class, 'cancelVisit']);
    });

    // Medical Certificate / Referral (Dokter & Pendaftaran)
    Route::middleware('role:dokter,pendaftaran')->get('/visits/{id}/medical-letter', [PendaftaranController::class, 'medicalLetter']);

    // Doctor (Dokter) Routes
    Route::middleware('role:dokter')->prefix('doctor')->group(function () {
        Route::get('/queue', [DokterController::class, 'queue']);
        Route::get('/patients/{id}/history', [DokterController::class, 'patientHistory']);
        Route::put('/visits/{id}/examine', [DokterController::class, 'examine']);
        Route::patch('/visits/{id}/revise-diagnosis', [DokterController::class, 'reviseDiagnosis']);
        Route::post('/prescriptions', [DokterController::class, 'storePrescription']);
    });

    // Real-time Low Stock Alerts (Dokter & Apoteker)
    Route::middleware('role:dokter,apoteker')->get('/alerts/low-stock', [DokterController::class, 'lowStockAlerts']);

    // Pharmacist (Apoteker) Routes
    Route::middleware('role:apoteker')->prefix('pharmacy')->group(function () {
        Route::get('/prescriptions', [ApotekerController::class, 'indexPrescriptions']);
        Route::post('/prescriptions/{id}/validate-fefo', [ApotekerController::class, 'validateFefo']);
        Route::post('/prescriptions/{id}/defer', [ApotekerController::class, 'defer']);
        Route::post('/prescriptions/{id}/handover', [ApotekerController::class, 'handover']);
        Route::get('/prescriptions/{id}/copy-recipe', [ApotekerController::class, 'copyRecipe']);
    });

    // Batch Management & Stock Opname (Admin & Apoteker)
    Route::middleware('role:admin,apoteker')->group(function () {
        Route::get('/batches', [ApotekerController::class, 'indexBatches']);
        Route::post('/batches', [ApotekerController::class, 'storeBatch']);
        Route::post('/batches/{id}/opname', [ApotekerController::class, 'stockOpname']);
    });

    // Cashier (Kasir) Routes
    Route::middleware('role:kasir')->prefix('cashier')->group(function () {
        Route::get('/bills', [KasirController::class, 'pendingBills']);
        Route::post('/transactions', [KasirController::class, 'storeTransaction']);
        Route::get('/transactions/{id}/receipt', [KasirController::class, 'receipt']);
    });

    // Owner (Pemilik Klinik) Read-Only Reports
    Route::middleware('role:pemilik')->prefix('owner/reports')->group(function () {
        Route::get('/finance', [PemilikController::class, 'financeReport']);
        Route::get('/stock', [PemilikController::class, 'stockReport']);
        Route::get('/audit-rm', [PemilikController::class, 'auditRmReport']);
    });
});
