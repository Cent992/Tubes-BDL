package com.klinik.sehatbersama.data.repository

import com.google.gson.Gson
import com.klinik.sehatbersama.data.local.SessionManager
import com.klinik.sehatbersama.data.model.*
import com.klinik.sehatbersama.data.remote.ApiService
import retrofit2.Response

sealed class ApiResult<out T> {
    data class Success<T>(val data: T, val message: String? = null) : ApiResult<T>()
    data class Error(
        val message: String,
        val errorCode: String? = null,
        val conflicts: List<String> = emptyList()
    ) : ApiResult<Nothing>()
}

private val gson = Gson()

private suspend fun <T> safeCall(call: suspend () -> Response<T>): ApiResult<T> {
    return try {
        val response = call()
        if (response.isSuccessful) {
            val body = response.body()
            if (body != null) {
                ApiResult.Success(body)
            } else {
                ApiResult.Error("Empty response body from server.")
            }
        } else {
            val raw = response.errorBody()?.string()
            val parsed = try {
                gson.fromJson(raw, ApiErrorResponse::class.java)
            } catch (_: Exception) {
                null
            }
            ApiResult.Error(
                message = parsed?.message ?: "Request failed (HTTP ${response.code()}).",
                errorCode = parsed?.errorCode,
                conflicts = parsed?.conflicts ?: emptyList()
            )
        }
    } catch (e: Exception) {
        ApiResult.Error(e.localizedMessage ?: "Network connection error.")
    }
}

class AuthRepository(
    private val api: ApiService,
    private val sessionManager: SessionManager
) {
    suspend fun login(username: String, password: String): ApiResult<LoginResponse> {
        val result = safeCall { api.login(LoginRequest(username.trim(), password)) }
        if (result is ApiResult.Success) {
            sessionManager.saveSession(result.data.token, result.data.user)
        }
        return result
    }

    suspend fun logout() {
        try { api.logout() } catch (_: Exception) {}
        sessionManager.clearSession()
    }
}

class AdminRepository(private val api: ApiService) {
    suspend fun getUsers() = safeCall { api.getUsers() }
    suspend fun createUser(req: CreateUserRequest) = safeCall { api.createUser(req) }
    suspend fun updateUser(id: Int, req: UpdateUserRequest) = safeCall { api.updateUser(id, req) }
    suspend fun deactivateUser(id: Int) = safeCall { api.deactivateUser(id) }
    suspend fun getObat() = safeCall { api.getObatCatalog() }
    suspend fun createObat(req: ObatRequest) = safeCall { api.createObat(req) }
    suspend fun updateObat(id: Int, req: ObatRequest) = safeCall { api.updateObat(id, req) }
    suspend fun deleteObat(id: Int) = safeCall { api.deleteObat(id) }
    suspend fun getSystemLogs() = safeCall { api.getSystemLogs() }
}

class VisitRepository(private val api: ApiService) {
    suspend fun getPatients(query: String? = null) = safeCall { api.getPatients(query) }
    suspend fun createPatient(req: PatientRequest) = safeCall { api.createPatient(req) }
    suspend fun updatePatient(id: Int, req: PatientRequest) = safeCall { api.updatePatient(id, req) }
    suspend fun getVisits(date: String? = null) = safeCall { api.getVisits(date) }
    suspend fun createVisit(req: CreateVisitRequest) = safeCall { api.createVisit(req) }
    suspend fun cancelVisit(id: Int) = safeCall { api.cancelVisit(id) }
    suspend fun getMedicalLetter(id: Int, type: String = "surat_sakit") = safeCall { api.getMedicalLetter(id, type) }
}

class PrescriptionRepository(private val api: ApiService) {
    suspend fun getDoctorQueue() = safeCall { api.getDoctorQueue() }
    suspend fun getPatientHistory(patientId: Int) = safeCall { api.getPatientHistory(patientId) }
    suspend fun examineVisit(visitId: Int, req: ExamineRequest) = safeCall { api.examineVisit(visitId, req) }
    suspend fun reviseDiagnosis(visitId: Int, diagnosis: String) = safeCall { api.reviseDiagnosis(visitId, ReviseDiagnosisRequest(diagnosis)) }
    suspend fun createPrescription(req: CreatePrescriptionRequest) = safeCall { api.createPrescription(req) }
    suspend fun getObatCatalog() = safeCall { api.getObatCatalog() }
    suspend fun getLowStockAlerts() = safeCall { api.getLowStockAlerts() }
}

class PharmacyFefoRepository(private val api: ApiService) {
    suspend fun getPrescriptions(status: String? = null) = safeCall { api.getPrescriptions(status) }
    suspend fun validateFefo(id: Int, req: ValidateFefoRequest) = safeCall { api.validateFefo(id, req) }
    suspend fun deferPrescription(id: Int, note: String) = safeCall { api.deferPrescription(id, DeferPrescriptionRequest(note)) }
    suspend fun handover(id: Int) = safeCall { api.handoverPrescription(id) }
    suspend fun getCopyRecipe(id: Int) = safeCall { api.getCopyRecipe(id) }
    suspend fun getBatches(onlyUnexpired: Boolean? = null) = safeCall { api.getBatches(onlyUnexpired) }
    suspend fun createBatch(req: CreateBatchRequest) = safeCall { api.createBatch(req) }
    suspend fun performStockOpname(batchId: Int, req: StockOpnameRequest) = safeCall { api.performStockOpname(batchId, req) }
    suspend fun getLowStockAlerts() = safeCall { api.getLowStockAlerts() }
    suspend fun getObatCatalog() = safeCall { api.getObatCatalog() }
}

class TransactionRepository(private val api: ApiService) {
    suspend fun getPendingBills() = safeCall { api.getPendingBills() }
    suspend fun createTransaction(req: CreateTransactionRequest) = safeCall { api.createTransaction(req) }
    suspend fun getReceipt(id: Int) = safeCall { api.getReceipt(id) }
}

class ReportRepository(private val api: ApiService) {
    suspend fun getFinanceReport(from: String? = null, to: String? = null) = safeCall { api.getFinanceReport(from, to) }
    suspend fun getStockReport() = safeCall { api.getStockReport() }
    suspend fun getAuditRmReport() = safeCall { api.getAuditRmReport() }
}
