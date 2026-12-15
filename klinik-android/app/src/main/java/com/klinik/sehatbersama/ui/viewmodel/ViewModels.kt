package com.klinik.sehatbersama.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.klinik.sehatbersama.data.model.*
import com.klinik.sehatbersama.data.remote.NetworkModule
import com.klinik.sehatbersama.data.repository.ApiResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ============================================================================
// 1. AUTH VIEWMODEL (Strict 1 Account = 1 Single Role Routing)
// ============================================================================

data class AuthUiState(
    val isLoading: Boolean = false,
    val loggedInRole: String? = null,
    val error: String? = null
)

class AuthViewModel : ViewModel() {
    private val repo = NetworkModule.authRepository
    private val session = NetworkModule.sessionManager

    private val _state = MutableStateFlow(
        AuthUiState(loggedInRole = if (session.isLoggedIn()) session.getRole() else null)
    )
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun login(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            _state.update { it.copy(error = "Username and password are required.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val res = repo.login(username, password)) {
                is ApiResult.Success -> _state.update {
                    it.copy(isLoading = false, loggedInRole = res.data.user.role, error = null)
                }
                is ApiResult.Error -> _state.update {
                    it.copy(isLoading = false, error = res.message)
                }
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            repo.logout()
            _state.update { AuthUiState(loggedInRole = null) }
        }
    }
}

// ============================================================================
// 2. ADMIN VIEWMODEL (Staff CRUD, Medicine CRUD, Batch, Stock Opname, Logs)
// ============================================================================

data class AdminUiState(
    val isLoading: Boolean = false,
    val users: List<StaffUser> = emptyList(),
    val medicines: List<ObatStockSummary> = emptyList(),
    val batches: List<BatchObat> = emptyList(),
    val logs: SystemLogsPayload? = null,
    val message: String? = null,
    val error: String? = null
)

class AdminViewModel : ViewModel() {
    private val adminRepo = NetworkModule.adminRepository
    private val pharmacyRepo = NetworkModule.pharmacyFefoRepository

    private val _state = MutableStateFlow(AdminUiState())
    val state: StateFlow<AdminUiState> = _state.asStateFlow()

    fun loadAll() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val u = adminRepo.getUsers()
            val m = adminRepo.getObat()
            val b = pharmacyRepo.getBatches()
            val l = adminRepo.getSystemLogs()
            _state.update {
                it.copy(
                    isLoading = false,
                    users = if (u is ApiResult.Success) u.data.data else it.users,
                    medicines = if (m is ApiResult.Success) m.data.data else it.medicines,
                    batches = if (b is ApiResult.Success) b.data.data else it.batches,
                    logs = if (l is ApiResult.Success) l.data.data else it.logs,
                    error = listOf(u, m, b, l).filterIsInstance<ApiResult.Error>().firstOrNull()?.message
                )
            }
        }
    }

    fun createUser(req: CreateUserRequest) = runMutation("Staff account created.") { adminRepo.createUser(req) }
    fun updateUser(id: Int, req: UpdateUserRequest) = runMutation("Staff account updated.") { adminRepo.updateUser(id, req) }
    fun deactivateUser(id: Int) = runMutation("Staff account deactivated.") { adminRepo.deactivateUser(id) }
    fun activateUser(id: Int) = runMutation("Staff account activated.") {
        adminRepo.updateUser(id, UpdateUserRequest(statusAktif = "aktif"))
    }
    fun createObat(req: ObatRequest) = runMutation("Medicine added.") { adminRepo.createObat(req) }
    fun updateObat(id: Int, req: ObatRequest) = runMutation("Medicine updated.") { adminRepo.updateObat(id, req) }
    fun deleteObat(id: Int) = runMutation("Medicine deleted.") { adminRepo.deleteObat(id) }
    fun createBatch(req: CreateBatchRequest) = runMutation("Medicine batch recorded.") { pharmacyRepo.createBatch(req) }
    fun stockOpname(batchId: Int, qty: Int, reason: String) =
        runMutation("Stock opname saved.") { pharmacyRepo.performStockOpname(batchId, StockOpnameRequest(qty, reason)) }

    private fun <T> runMutation(successMsg: String, block: suspend () -> ApiResult<T>) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null) }
            when (val res = block()) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = successMsg) }
                    loadAll()
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun clearFeedback() = _state.update { it.copy(message = null, error = null) }
}

// ============================================================================
// 3. REGISTRATION VIEWMODEL (Patients, Visits, Duplicate Queue, Medical Letter)
// ============================================================================

data class RegistrationUiState(
    val isLoading: Boolean = false,
    val patients: List<Pasien> = emptyList(),
    val visits: List<QueueItem> = emptyList(),
    val doctors: List<DoctorSummary> = emptyList(),
    val medicalLetter: MedicalLetterData? = null,
    val message: String? = null,
    val error: String? = null
)

class RegistrationViewModel : ViewModel() {
    private val repo = NetworkModule.visitRepository

    private val _state = MutableStateFlow(RegistrationUiState())
    val state: StateFlow<RegistrationUiState> = _state.asStateFlow()

    fun loadAll(query: String? = null) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val p = repo.getPatients(query)
            val v = repo.getVisits()
            _state.update {
                it.copy(
                    isLoading = false,
                    patients = if (p is ApiResult.Success) p.data.data else it.patients,
                    visits = if (v is ApiResult.Success) v.data.data else it.visits,
                    doctors = if (v is ApiResult.Success) v.data.doctors else it.doctors,
                    error = listOf(p, v).filterIsInstance<ApiResult.Error>().firstOrNull()?.message
                )
            }
        }
    }

    fun registerPatient(req: PatientRequest) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null) }
            when (val res = repo.createPatient(req)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = "Patient registered successfully.") }
                    loadAll()
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun updatePatient(id: Int, req: PatientRequest) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null) }
            when (val res = repo.updatePatient(id, req)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = "Patient profile updated.") }
                    loadAll()
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun createVisit(patientId: Int, doctorId: Int, keluhan: String?) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null) }
            when (val res = repo.createVisit(CreateVisitRequest(patientId, doctorId, keluhan))) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = "Visit created successfully.") }
                    loadAll()
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun cancelVisit(visitId: Int) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null) }
            when (val res = repo.cancelVisit(visitId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = "Visit cancelled.") }
                    loadAll()
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun fetchMedicalLetter(visitId: Int, type: String = "surat_sakit") {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val res = repo.getMedicalLetter(visitId, type)) {
                is ApiResult.Success -> _state.update { it.copy(isLoading = false, medicalLetter = res.data.data) }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun clearMedicalLetter() = _state.update { it.copy(medicalLetter = null) }
    fun clearFeedback() = _state.update { it.copy(message = null, error = null) }
}

// ============================================================================
// 4. DOCTOR VIEWMODEL (Queue, EMR, Revision, Paperless E-Resep, Allergy Alert)
// ============================================================================

data class DoctorUiState(
    val isLoading: Boolean = false,
    val queue: List<QueueItem> = emptyList(),
    val medicines: List<ObatStockSummary> = emptyList(),
    val lowStock: LowStockAlertPayload? = null,
    val patientHistory: List<Kunjungan> = emptyList(),
    val allergyWarningMessage: String? = null,
    val medicalLetter: MedicalLetterData? = null,
    val message: String? = null,
    val error: String? = null
)

class DoctorViewModel : ViewModel() {
    private val repo = NetworkModule.prescriptionRepository
    private val visitRepo = NetworkModule.visitRepository

    private val _state = MutableStateFlow(DoctorUiState())
    val state: StateFlow<DoctorUiState> = _state.asStateFlow()

    fun loadDashboard() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val q = repo.getDoctorQueue()
            val m = repo.getObatCatalog()
            val a = repo.getLowStockAlerts()
            _state.update {
                it.copy(
                    isLoading = false,
                    queue = if (q is ApiResult.Success) q.data.data else it.queue,
                    medicines = if (m is ApiResult.Success) m.data.data else it.medicines,
                    lowStock = if (a is ApiResult.Success) a.data.data else it.lowStock,
                    error = listOf(q, m, a).filterIsInstance<ApiResult.Error>().firstOrNull()?.message
                )
            }
        }
    }

    fun loadPatientHistory(patientId: Int) {
        viewModelScope.launch {
            when (val res = repo.getPatientHistory(patientId)) {
                is ApiResult.Success -> _state.update { it.copy(patientHistory = res.data.data) }
                is ApiResult.Error -> _state.update { it.copy(error = res.message) }
            }
        }
    }

    fun saveExamination(visitId: Int, keluhan: String, diagnosis: String, tindakan: String, status: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null) }
            when (val res = repo.examineVisit(visitId, ExamineRequest(keluhan, diagnosis, tindakan, status))) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = "EMR saved ($status).") }
                    loadDashboard()
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun reviseDiagnosis(visitId: Int, newDiagnosis: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null) }
            when (val res = repo.reviseDiagnosis(visitId, newDiagnosis)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = "Diagnosis revised and logged to audit trail.") }
                    loadDashboard()
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun submitPaperlessEResep(visitId: Int, items: List<PrescriptionDraftItem>) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null, allergyWarningMessage = null) }
            when (val res = repo.createPrescription(CreatePrescriptionRequest(visitId, items))) {
                is ApiResult.Success -> {
                    _state.update { it.copy(isLoading = false, message = "Paperless E-Resep sent to Pharmacy.") }
                    loadDashboard()
                }
                is ApiResult.Error -> {
                    if (res.errorCode == "ALLERGY_CONFLICT" || res.message.contains("allergy", ignoreCase = true)) {
                        _state.update { it.copy(isLoading = false, allergyWarningMessage = res.message) }
                    } else {
                        _state.update { it.copy(isLoading = false, error = res.message) }
                    }
                }
            }
        }
    }

    fun fetchMedicalLetter(visitId: Int, type: String = "surat_sakit") {
        viewModelScope.launch {
            when (val res = visitRepo.getMedicalLetter(visitId, type)) {
                is ApiResult.Success -> _state.update { it.copy(medicalLetter = res.data.data) }
                is ApiResult.Error -> _state.update { it.copy(error = res.message) }
            }
        }
    }

    fun dismissAllergyDialog() = _state.update { it.copy(allergyWarningMessage = null) }
    fun clearMedicalLetter() = _state.update { it.copy(medicalLetter = null) }
    fun clearFeedback() = _state.update { it.copy(message = null, error = null) }
}

// ============================================================================
// 5. PHARMACIST VIEWMODEL (FEFO, Partial/Outside, Salinan Resep, Handover, Opname)
// ============================================================================

data class PharmacistUiState(
    val isLoading: Boolean = false,
    val prescriptions: List<Resep> = emptyList(),
    val batches: List<BatchObat> = emptyList(),
    val medicines: List<ObatStockSummary> = emptyList(),
    val lowStock: LowStockAlertPayload? = null,
    val copyRecipe: CopyRecipeData? = null,
    val message: String? = null,
    val error: String? = null
)

class PharmacistViewModel : ViewModel() {
    private val repo = NetworkModule.pharmacyFefoRepository

    private val _state = MutableStateFlow(PharmacistUiState())
    val state: StateFlow<PharmacistUiState> = _state.asStateFlow()

    fun loadAll() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val p = repo.getPrescriptions()
            val b = repo.getBatches()
            val m = repo.getObatCatalog()
            val a = repo.getLowStockAlerts()
            _state.update {
                it.copy(
                    isLoading = false,
                    prescriptions = if (p is ApiResult.Success) p.data.data else it.prescriptions,
                    batches = if (b is ApiResult.Success) b.data.data else it.batches,
                    medicines = if (m is ApiResult.Success) m.data.data else it.medicines,
                    lowStock = if (a is ApiResult.Success) a.data.data else it.lowStock,
                    error = listOf(p, b, m, a).filterIsInstance<ApiResult.Error>().firstOrNull()?.message
                )
            }
        }
    }

    fun validateFefo(resepId: Int, mode: String, items: List<FefoAllocationItem>) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null) }
            when (val res = repo.validateFefo(resepId, ValidateFefoRequest(mode, items))) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = res.data.message ?: "FEFO allocation completed.") }
                    if (mode == "sebagian" || mode == "luar") {
                        fetchCopyRecipe(resepId)
                    }
                    loadAll()
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun deferPrescription(resepId: Int, note: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null) }
            when (val res = repo.deferPrescription(resepId, note)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = "Prescription marked tertunda & note sent to Doctor.") }
                    loadAll()
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun handover(resepId: Int) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null) }
            when (val res = repo.handover(resepId)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = "Medicine handed over (status: selesai).") }
                    loadAll()
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun fetchCopyRecipe(resepId: Int) {
        viewModelScope.launch {
            when (val res = repo.getCopyRecipe(resepId)) {
                is ApiResult.Success -> _state.update { it.copy(copyRecipe = res.data.data) }
                is ApiResult.Error -> _state.update { it.copy(error = res.message) }
            }
        }
    }

    fun createBatch(req: CreateBatchRequest) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null) }
            when (val res = repo.createBatch(req)) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = "New batch recorded.") }
                    loadAll()
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun performOpname(batchId: Int, qty: Int, reason: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null) }
            when (val res = repo.performStockOpname(batchId, StockOpnameRequest(qty, reason))) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = "Stock opname saved.") }
                    loadAll()
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun clearCopyRecipe() = _state.update { it.copy(copyRecipe = null) }
    fun clearFeedback() = _state.update { it.copy(message = null, error = null) }
}

// ============================================================================
// 6. CASHIER VIEWMODEL (Unified Billing & Receipt)
// ============================================================================

data class CashierUiState(
    val isLoading: Boolean = false,
    val bills: List<PendingBill> = emptyList(),
    val receipt: ReceiptData? = null,
    val message: String? = null,
    val error: String? = null
)

class CashierViewModel : ViewModel() {
    private val repo = NetworkModule.transactionRepository

    private val _state = MutableStateFlow(CashierUiState())
    val state: StateFlow<CashierUiState> = _state.asStateFlow()

    fun loadBills() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val res = repo.getPendingBills()) {
                is ApiResult.Success -> _state.update { it.copy(isLoading = false, bills = res.data.data) }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun processPayment(visitId: Int, biayaJasa: Double, metodeBayar: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, error = null) }
            when (val res = repo.createTransaction(CreateTransactionRequest(visitId, biayaJasa, metodeBayar))) {
                is ApiResult.Success -> {
                    _state.update { it.copy(message = "Payment lunas recorded.") }
                    fetchReceipt(res.data.data.idTransaksi)
                    loadBills()
                }
                is ApiResult.Error -> _state.update { it.copy(isLoading = false, error = res.message) }
            }
        }
    }

    fun fetchReceipt(transactionId: Int) {
        viewModelScope.launch {
            when (val res = repo.getReceipt(transactionId)) {
                is ApiResult.Success -> _state.update { it.copy(receipt = res.data.data) }
                is ApiResult.Error -> _state.update { it.copy(error = res.message) }
            }
        }
    }

    fun clearReceipt() = _state.update { it.copy(receipt = null) }
    fun clearFeedback() = _state.update { it.copy(message = null, error = null) }
}

// ============================================================================
// 7. OWNER REPORT VIEWMODEL (Strictly Read-Only Executive Reports)
// ============================================================================

data class OwnerReportUiState(
    val isLoading: Boolean = false,
    val finance: FinanceReportResponse? = null,
    val stock: StockReportPayload? = null,
    val auditRm: List<AuditRmRow> = emptyList(),
    val error: String? = null
)

class OwnerReportViewModel : ViewModel() {
    private val repo = NetworkModule.reportRepository

    private val _state = MutableStateFlow(OwnerReportUiState())
    val state: StateFlow<OwnerReportUiState> = _state.asStateFlow()

    fun loadAllReports(from: String? = null, to: String? = null) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            val f = repo.getFinanceReport(from, to)
            val s = repo.getStockReport()
            val a = repo.getAuditRmReport()
            _state.update {
                it.copy(
                    isLoading = false,
                    finance = if (f is ApiResult.Success) f.data else it.finance,
                    stock = if (s is ApiResult.Success) s.data.data else it.stock,
                    auditRm = if (a is ApiResult.Success) a.data.data else it.auditRm,
                    error = listOf(f, s, a).filterIsInstance<ApiResult.Error>().firstOrNull()?.message
                )
            }
        }
    }
}
