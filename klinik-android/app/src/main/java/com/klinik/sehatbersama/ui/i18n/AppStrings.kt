package com.klinik.sehatbersama.ui.i18n

import androidx.compose.runtime.compositionLocalOf
import com.klinik.sehatbersama.data.remote.NetworkModule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppStrings(
    val langCode: String,
    // Common
    val signOut: String,
    val signOutConfirm: String,
    val cancel: String,
    val confirm: String,
    val save: String,
    val edit: String,
    val delete: String,
    val search: String,
    val refresh: String,
    val select: String,
    val all: String,
    val available: String,
    val allergy: String,
    val activeStock: String,
    // Status badge translations
    val stAktif: String,
    val stNonaktif: String,
    val stMenunggu: String,
    val stDiperiksa: String,
    val stSelesai: String,
    val stBatal: String,
    val stBaru: String,
    val stDiproses: String,
    val stTertunda: String,
    val stLunas: String,
    val stBelumLunas: String,
    val stAman: String,
    val stMenipis: String,
    val stAlergi: String,
    // Admin
    val tabStaff: String,
    val tabMedicines: String,
    val tabBatches: String,
    val tabLogs: String,
    val addStaff: String,
    val addMedicine: String,
    val addBatch: String,
    val deactivate: String,
    val activate: String,
    val opname: String,
    val lowStockAlerts: String,
    val diagnosisAudit: String,
    // Registration
    val tabPatients: String,
    val tabVisitsLetters: String,
    val newPatient: String,
    val searchPatientHint: String,
    val createVisit: String,
    val cancelVisit: String,
    val sickLetter: String,
    val referralLetter: String,
    // Doctor
    val tabActiveQueue: String,
    val tabCompletedToday: String,
    val examineEResep: String,
    val history: String,
    val lowStockBanner: String,
    val allergyWarning: String,
    val changeMedicine: String,
    val saveDiperiksa: String,
    val finishSelesai: String,
    val reviseDiagnosis: String,
    val sendEResep: String,
    // Pharmacist
    val tabEResep: String,
    val tabBatchesOpname: String,
    val modeFull: String,
    val modePartial: String,
    val modeOutside: String,
    val allocateFefo: String,
    val defer: String,
    val handoverMedicine: String,
    val awaitingCashier: String,
    val copyRecipe: String,
    // Cashier
    val pendingBills: String,
    val collected: String,
    val unifiedTotal: String,
    val confirmPayPrint: String,
    val reprintReceipt: String,
    // Owner
    val tabFinance: String,
    val tabStockExp: String,
    val tabAuditRm: String,
    val filterDateRange: String,
    val applyFilter: String,
    val reset: String,
    val transactions: String,
    val grandTotal: String,
    val doctorFees: String,
    val medicineSales: String,
    val stockSummaryTitle: String,
    val batchExpiryTitle: String
) {
    fun translateStatus(raw: String): String = when (raw.lowercase().trim()) {
        "aktif" -> stAktif
        "nonaktif" -> stNonaktif
        "menunggu" -> stMenunggu
        "diperiksa" -> stDiperiksa
        "selesai" -> stSelesai
        "batal" -> stBatal
        "baru" -> stBaru
        "diproses" -> stDiproses
        "tertunda" -> stTertunda
        "lunas" -> stLunas
        "belum_lunas", "belum lunas" -> stBelumLunas
        "aman" -> stAman
        "menipis" -> stMenipis
        "alergi" -> stAlergi
        else -> raw.replace('_', ' ').uppercase()
    }

    fun toTabCase(text: String): String = text
        .lowercase()
        .split(" ")
        .filter { it.isNotBlank() }
        .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
}

val EnglishStrings = AppStrings(
    langCode = "en",
    signOut = "Sign Out",
    signOutConfirm = "Are you sure you want to sign out of",
    cancel = "Cancel",
    confirm = "Confirm",
    save = "Save",
    edit = "Edit",
    delete = "Delete",
    search = "Search",
    refresh = "Refresh",
    select = "Select",
    all = "All",
    available = "Available",
    allergy = "Allergy",
    activeStock = "Active FEFO Stock",
    stAktif = "ACTIVE",
    stNonaktif = "INACTIVE",
    stMenunggu = "WAITING",
    stDiperiksa = "EXAMINING",
    stSelesai = "COMPLETED",
    stBatal = "CANCELLED",
    stBaru = "NEW",
    stDiproses = "IN PROGRESS",
    stTertunda = "DEFERRED",
    stLunas = "PAID",
    stBelumLunas = "UNPAID",
    stAman = "SAFE",
    stMenipis = "LOW STOCK",
    stAlergi = "ALLERGY",
    tabStaff = "Staff",
    tabMedicines = "Medicines",
    tabBatches = "Batches",
    tabLogs = "Logs",
    addStaff = "Add Staff",
    addMedicine = "Add Medicine",
    addBatch = "Add Batch",
    deactivate = "Deactivate",
    activate = "Activate",
    opname = "Opname",
    lowStockAlerts = "Low Stock Alerts",
    diagnosisAudit = "Diagnosis Audit RM",
    tabPatients = "Patients",
    tabVisitsLetters = "Visits & Letters",
    newPatient = "New Patient",
    searchPatientHint = "Search NIK, Name, or Phone",
    createVisit = "Create Visit",
    cancelVisit = "Cancel Visit",
    sickLetter = "Sick Letter",
    referralLetter = "Referral",
    tabActiveQueue = "Active Queue",
    tabCompletedToday = "Completed",
    examineEResep = "Examine / E-Resep",
    history = "History",
    lowStockBanner = "Low Stock Alert (FEFO)",
    allergyWarning = "ALLERGY WARNING",
    changeMedicine = "Change Medicine",
    saveDiperiksa = "Save (Examining)",
    finishSelesai = "Finish (Completed)",
    reviseDiagnosis = "Revise Diagnosis (Audit Trail)",
    sendEResep = "Send Paperless E-Resep",
    tabEResep = "E-Resep",
    tabBatchesOpname = "Batches & Opname",
    modeFull = "Full",
    modePartial = "Partial",
    modeOutside = "Outside",
    allocateFefo = "Allocate FEFO",
    defer = "Defer",
    handoverMedicine = "Handover Medicine",
    awaitingCashier = "Awaiting Cashier Paid",
    copyRecipe = "Copy Prescription",
    pendingBills = "Unpaid Bills",
    collected = "Collected",
    unifiedTotal = "Unified Total",
    confirmPayPrint = "Confirm Paid & Print Receipt",
    reprintReceipt = "Reprint Receipt",
    tabFinance = "Finance",
    tabStockExp = "Stock & Exp",
    tabAuditRm = "Audit RM",
    filterDateRange = "Filter Date Range",
    applyFilter = "Apply Filter",
    reset = "Reset",
    transactions = "Transactions",
    grandTotal = "Grand Total",
    doctorFees = "Doctor Fees",
    medicineSales = "Medicine Sales",
    stockSummaryTitle = "Medicine Active Stock (FEFO)",
    batchExpiryTitle = "Batch Expiry Schedule"
)

val IndonesianStrings = AppStrings(
    langCode = "id",
    signOut = "Keluar",
    signOutConfirm = "Yakin ingin keluar dari akun",
    cancel = "Batal",
    confirm = "Konfirmasi",
    save = "Simpan",
    edit = "Ubah",
    delete = "Hapus",
    search = "Cari",
    refresh = "Muat Ulang",
    select = "Pilih",
    all = "Semua",
    available = "Tersedia",
    allergy = "Alergi",
    activeStock = "Stok Aktif FEFO",
    stAktif = "AKTIF",
    stNonaktif = "NONAKTIF",
    stMenunggu = "MENUNGGU",
    stDiperiksa = "DIPERIKSA",
    stSelesai = "SELESAI",
    stBatal = "BATAL",
    stBaru = "BARU",
    stDiproses = "DIPROSES",
    stTertunda = "TERTUNDA",
    stLunas = "LUNAS",
    stBelumLunas = "BELUM LUNAS",
    stAman = "AMAN",
    stMenipis = "MENIPIS",
    stAlergi = "ALERGI",
    tabStaff = "Staf",
    tabMedicines = "Obat",
    tabBatches = "Batch",
    tabLogs = "Log",
    addStaff = "Tambah Staf",
    addMedicine = "Tambah Obat",
    addBatch = "Tambah Batch",
    deactivate = "Nonaktifkan",
    activate = "Aktifkan",
    opname = "Opname",
    lowStockAlerts = "Peringatan Stok Minimum",
    diagnosisAudit = "Audit Diagnosis RM",
    tabPatients = "Pasien",
    tabVisitsLetters = "Kunjungan & Surat",
    newPatient = "Pasien Baru",
    searchPatientHint = "Cari NIK, Nama, atau No. HP",
    createVisit = "Buat Kunjungan",
    cancelVisit = "Batalkan",
    sickLetter = "Surat Sakit",
    referralLetter = "Rujukan",
    tabActiveQueue = "Antrean Aktif",
    tabCompletedToday = "Selesai",
    examineEResep = "Periksa / E-Resep",
    history = "Riwayat",
    lowStockBanner = "Peringatan Stok Menipis (FEFO)",
    allergyWarning = "PERINGATAN ALERGI OBAT",
    changeMedicine = "Ganti Obat",
    saveDiperiksa = "Simpan (Diperiksa)",
    finishSelesai = "Selesai Periksa",
    reviseDiagnosis = "Revisi Diagnosis (Catat Audit)",
    sendEResep = "Kirim E-Resep ke Apotek",
    tabEResep = "E-Resep",
    tabBatchesOpname = "Batch & Opname",
    modeFull = "Tebus Penuh",
    modePartial = "Sebagian",
    modeOutside = "Tebus Luar",
    allocateFefo = "Alokasi FEFO",
    defer = "Tunda",
    handoverMedicine = "Serahkan Obat",
    awaitingCashier = "Menunggu Lunas Kasir",
    copyRecipe = "Salinan Resep",
    pendingBills = "Belum Lunas",
    collected = "Terkumpul",
    unifiedTotal = "Total Tagihan",
    confirmPayPrint = "Bayar Lunas & Cetak Struk",
    reprintReceipt = "Cetak Ulang Struk",
    tabFinance = "Keuangan",
    tabStockExp = "Stok & Exp",
    tabAuditRm = "Audit RM",
    filterDateRange = "Filter Rentang Tanggal",
    applyFilter = "Terapkan",
    reset = "Reset",
    transactions = "Transaksi",
    grandTotal = "Total Pendapatan",
    doctorFees = "Jasa Dokter",
    medicineSales = "Penjualan Obat",
    stockSummaryTitle = "Stok Aktif Obat (FEFO)",
    batchExpiryTitle = "Jadwal Kedaluwarsa Batch"
)

object LanguageManager {
    private val _language = MutableStateFlow("en")
    val language: StateFlow<String> = _language.asStateFlow()

    fun init() {
        _language.value = NetworkModule.sessionManager.getLanguage()
    }

    fun setLanguage(code: String) {
        val normalized = if (code == "id") "id" else "en"
        NetworkModule.sessionManager.setLanguage(normalized)
        _language.value = normalized
    }

    fun toggle() {
        setLanguage(if (_language.value == "en") "id" else "en")
    }
}

val LocalAppStrings = compositionLocalOf { EnglishStrings }
