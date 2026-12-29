package com.klinik.sehatbersama.data.remote

import com.klinik.sehatbersama.data.model.*
import retrofit2.Response
import retrofit2.http.*

interface ApiService {

    // Auth
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    @POST("auth/logout")
    suspend fun logout(): Response<MessageResponse>

    @GET("auth/me")
    suspend fun me(): Response<MeResponse>

    // Admin — Staff & Medicine Master & System Logs
    @GET("admin/users")
    suspend fun getUsers(): Response<DataResponse<List<StaffUser>>>

    @POST("admin/users")
    suspend fun createUser(@Body request: CreateUserRequest): Response<DataResponse<StaffUser>>

    @PUT("admin/users/{id}")
    suspend fun updateUser(@Path("id") id: Int, @Body request: UpdateUserRequest): Response<DataResponse<StaffUser>>

    @PATCH("admin/users/{id}/deactivate")
    suspend fun deactivateUser(@Path("id") id: Int): Response<DataResponse<StaffUser>>

    @GET("obat")
    suspend fun getObatCatalog(): Response<DataResponse<List<ObatStockSummary>>>

    @POST("admin/obat")
    suspend fun createObat(@Body request: ObatRequest): Response<DataResponse<ObatRef>>

    @PUT("admin/obat/{id}")
    suspend fun updateObat(@Path("id") id: Int, @Body request: ObatRequest): Response<DataResponse<ObatRef>>

    @DELETE("admin/obat/{id}")
    suspend fun deleteObat(@Path("id") id: Int): Response<MessageResponse>

    @GET("admin/logs")
    suspend fun getSystemLogs(): Response<DataResponse<SystemLogsPayload>>

    // Pendaftaran — Patients, Visits & Medical Letter
    @GET("patients")
    suspend fun getPatients(@Query("q") query: String? = null): Response<DataResponse<List<Pasien>>>

    @POST("patients")
    suspend fun createPatient(@Body request: PatientRequest): Response<DataResponse<Pasien>>

    @PUT("patients/{id}")
    suspend fun updatePatient(@Path("id") id: Int, @Body request: PatientRequest): Response<DataResponse<Pasien>>

    @GET("visits")
    suspend fun getVisits(@Query("tanggal") tanggal: String? = null): Response<VisitsListResponse>

    @POST("visits")
    suspend fun createVisit(@Body request: CreateVisitRequest): Response<DataResponse<Kunjungan>>

    @PATCH("visits/{id}/cancel")
    suspend fun cancelVisit(@Path("id") id: Int): Response<DataResponse<Kunjungan>>

    @GET("visits/{id}/medical-letter")
    suspend fun getMedicalLetter(
        @Path("id") id: Int,
        @Query("type") type: String = "surat_sakit"
    ): Response<DataResponse<MedicalLetterData>>

    // Dokter — Queue, EMR, Diagnosis Revision, Paperless E-Resep, Low Stock Alerts
    @GET("doctor/queue")
    suspend fun getDoctorQueue(): Response<DataResponse<List<QueueItem>>>

    @GET("doctor/patients/{id}/history")
    suspend fun getPatientHistory(@Path("id") id: Int): Response<DataResponse<List<Kunjungan>>>

    @PUT("doctor/visits/{id}/examine")
    suspend fun examineVisit(@Path("id") id: Int, @Body request: ExamineRequest): Response<DataResponse<Kunjungan>>

    @PATCH("doctor/visits/{id}/revise-diagnosis")
    suspend fun reviseDiagnosis(@Path("id") id: Int, @Body request: ReviseDiagnosisRequest): Response<DataResponse<Kunjungan>>

    @POST("doctor/prescriptions")
    suspend fun createPrescription(@Body request: CreatePrescriptionRequest): Response<DataResponse<Resep>>

    @GET("alerts/low-stock")
    suspend fun getLowStockAlerts(): Response<DataResponse<LowStockAlertPayload>>

    // Apoteker — E-Resep FEFO, Defer, Handover, Salinan Resep
    @GET("pharmacy/prescriptions")
    suspend fun getPrescriptions(@Query("status_tebus") status: String? = null): Response<DataResponse<List<Resep>>>

    @POST("pharmacy/prescriptions/{id}/validate-fefo")
    suspend fun validateFefo(@Path("id") id: Int, @Body request: ValidateFefoRequest): Response<DataResponse<Resep>>

    @POST("pharmacy/prescriptions/{id}/defer")
    suspend fun deferPrescription(@Path("id") id: Int, @Body request: DeferPrescriptionRequest): Response<DataResponse<Resep>>

    @POST("pharmacy/prescriptions/{id}/handover")
    suspend fun handoverPrescription(@Path("id") id: Int): Response<DataResponse<Resep>>

    @GET("pharmacy/prescriptions/{id}/copy-recipe")
    suspend fun getCopyRecipe(@Path("id") id: Int): Response<DataResponse<CopyRecipeData>>

    // Admin & Apoteker — Batches & Stock Opname
    @GET("batches")
    suspend fun getBatches(@Query("only_unexpired") onlyUnexpired: Boolean? = null): Response<DataResponse<List<BatchObat>>>

    @POST("batches")
    suspend fun createBatch(@Body request: CreateBatchRequest): Response<DataResponse<BatchObat>>

    @POST("batches/{id}/opname")
    suspend fun performStockOpname(@Path("id") id: Int, @Body request: StockOpnameRequest): Response<DataResponse<BatchObat>>

    // Kasir — Unified Billing & Receipt
    @GET("cashier/bills")
    suspend fun getPendingBills(): Response<DataResponse<List<PendingBill>>>

    @POST("cashier/transactions")
    suspend fun createTransaction(@Body request: CreateTransactionRequest): Response<DataResponse<Transaksi>>

    @GET("cashier/transactions/{id}/receipt")
    suspend fun getReceipt(@Path("id") id: Int): Response<DataResponse<ReceiptData>>

    // Pemilik — Read-Only Reports
    @GET("owner/reports/finance")
    suspend fun getFinanceReport(@Query("from") from: String? = null, @Query("to") to: String? = null): Response<FinanceReportResponse>

    @GET("owner/reports/stock")
    suspend fun getStockReport(): Response<DataResponse<StockReportPayload>>

    @GET("owner/reports/audit-rm")
    suspend fun getAuditRmReport(): Response<DataResponse<List<AuditRmRow>>>
}
