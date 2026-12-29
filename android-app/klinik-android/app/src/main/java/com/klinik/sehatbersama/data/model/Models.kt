package com.klinik.sehatbersama.data.model

import com.google.gson.annotations.SerializedName

// ============================================================================
// AUTH & USERS
// ============================================================================

data class LoginRequest(
    val username: String,
    val password: String
)

data class LoginResponse(
    val token: String,
    val user: StaffUser
)

data class MeResponse(
    val user: StaffUser
)

data class StaffUser(
    @SerializedName("id_user") val idUser: Int,
    val username: String,
    @SerializedName("nama_lengkap") val namaLengkap: String,
    val role: String,
    val spesialisasi: String? = null,
    @SerializedName("status_aktif") val statusAktif: String = "aktif"
)

data class CreateUserRequest(
    val username: String,
    @SerializedName("nama_lengkap") val namaLengkap: String,
    val role: String,
    val spesialisasi: String? = null,
    val password: String
)

data class UpdateUserRequest(
    val username: String? = null,
    @SerializedName("nama_lengkap") val namaLengkap: String? = null,
    val role: String? = null,
    val spesialisasi: String? = null,
    @SerializedName("status_aktif") val statusAktif: String? = null,
    val password: String? = null
)

// ============================================================================
// PATIENTS & VISITS
// ============================================================================

data class Pasien(
    @SerializedName("id_pasien") val idPasien: Int = 0,
    val nik: String,
    val nama: String,
    @SerializedName("tgl_lahir") val tglLahir: String,
    val alamat: String? = null,
    @SerializedName("no_telp") val noTelp: String? = null,
    @SerializedName("alergi_obat") val alergiObat: String? = null
)

data class PatientRequest(
    val nik: String,
    val nama: String,
    @SerializedName("tgl_lahir") val tglLahir: String,
    val alamat: String,
    @SerializedName("no_telp") val noTelp: String,
    @SerializedName("alergi_obat") val alergiObat: String? = null
)

data class QueueItem(
    @SerializedName("id_kunjungan") val idKunjungan: Int,
    @SerializedName("tanggal_kunjungan") val tanggalKunjungan: String,
    @SerializedName("waktu_daftar") val waktuDaftar: String,
    @SerializedName("id_pasien") val idPasien: Int,
    val nik: String,
    @SerializedName("nama_pasien") val namaPasien: String,
    @SerializedName("alergi_obat") val alergiObat: String? = null,
    @SerializedName("id_dokter") val idDokter: Int,
    @SerializedName("nama_dokter") val namaDokter: String,
    val spesialisasi: String? = null,
    @SerializedName("status_kunjungan") val statusKunjungan: String,
    val keluhan: String? = null,
    val diagnosis: String? = null,
    val tindakan: String? = null
)

data class VisitsListResponse(
    val data: List<QueueItem>,
    val doctors: List<DoctorSummary> = emptyList()
)

data class DoctorSummary(
    @SerializedName("id_user") val idUser: Int,
    @SerializedName("nama_lengkap") val namaLengkap: String,
    val spesialisasi: String? = null
)

data class CreateVisitRequest(
    @SerializedName("id_pasien") val idPasien: Int,
    @SerializedName("id_dokter") val idDokter: Int,
    val keluhan: String? = null
)

data class Kunjungan(
    @SerializedName("id_kunjungan") val idKunjungan: Int,
    @SerializedName("id_pasien") val idPasien: Int,
    @SerializedName("id_dokter") val idDokter: Int,
    @SerializedName("tgl_kunjung") val tglKunjung: String,
    val status: String,
    val keluhan: String? = null,
    val diagnosis: String? = null,
    val tindakan: String? = null,
    val pasien: Pasien? = null,
    val dokter: DoctorSummary? = null,
    val resep: Resep? = null,
    val transaksi: Transaksi? = null
)

data class ExamineRequest(
    val keluhan: String,
    val diagnosis: String,
    val tindakan: String,
    val status: String // "diperiksa" or "selesai"
)

data class ReviseDiagnosisRequest(
    val diagnosis: String
)

// ============================================================================
// MEDICINE, BATCHES, FEFO & STOCK OPNAME
// ============================================================================

data class ObatStockSummary(
    @SerializedName("id_obat") val idObat: Int,
    @SerializedName("nama_obat") val namaObat: String,
    val satuan: String,
    @SerializedName("harga_jual") val hargaJual: Double,
    @SerializedName("stok_minimal") val stokMinimal: Int,
    @SerializedName("total_stok_aktif") val totalStokAktif: Int = 0,
    @SerializedName("tgl_expired_terdekat") val tglExpiredTerdekat: String? = null,
    @SerializedName("status_stok") val statusStok: String = "AMAN"
)

data class ObatRequest(
    @SerializedName("nama_obat") val namaObat: String,
    val satuan: String,
    @SerializedName("harga_jual") val hargaJual: Double,
    @SerializedName("stok_minimal") val stokMinimal: Int
)

data class ObatRef(
    @SerializedName("id_obat") val idObat: Int,
    @SerializedName("nama_obat") val namaObat: String,
    val satuan: String,
    @SerializedName("harga_jual") val hargaJual: Double = 0.0,
    @SerializedName("stok_minimal") val stokMinimal: Int = 0
)

data class BatchObat(
    @SerializedName("id_batch") val idBatch: Int,
    @SerializedName("id_obat") val idObat: Int,
    @SerializedName("no_batch") val noBatch: String,
    @SerializedName("tgl_expired") val tglExpired: String,
    @SerializedName("stok_tersedia") val stokTersedia: Int,
    val obat: ObatRef? = null
)

data class CreateBatchRequest(
    @SerializedName("id_obat") val idObat: Int,
    @SerializedName("no_batch") val noBatch: String,
    @SerializedName("tgl_expired") val tglExpired: String,
    @SerializedName("stok_tersedia") val stokTersedia: Int
)

data class StockOpnameRequest(
    @SerializedName("jumlah_kurang") val jumlahKurang: Int,
    val alasan: String
)

// ============================================================================
// E-PRESCRIPTION, FEFO VALIDATION & COPY RECIPE
// ============================================================================

data class CreatePrescriptionRequest(
    @SerializedName("id_kunjungan") val idKunjungan: Int,
    val items: List<PrescriptionDraftItem>
)

data class PrescriptionDraftItem(
    @SerializedName("id_obat") val idObat: Int,
    @SerializedName("jumlah_resep") val jumlahResep: Int,
    @SerializedName("aturan_pakai") val aturanPakai: String
)

data class ValidateFefoRequest(
    val mode: String, // "penuh" | "sebagian" | "luar"
    val items: List<FefoAllocationItem>
)

data class FefoAllocationItem(
    @SerializedName("id_obat") val idObat: Int,
    @SerializedName("jumlah_resep") val jumlahResep: Int,
    @SerializedName("jumlah_tebus") val jumlahTebus: Int,
    @SerializedName("aturan_pakai") val aturanPakai: String
)

data class DeferPrescriptionRequest(
    @SerializedName("catatan_revisi") val catatanRevisi: String
)

data class DetailResep(
    @SerializedName("id_detail") val idDetail: Int,
    @SerializedName("id_resep") val idResep: Int,
    @SerializedName("id_obat") val idObat: Int,
    @SerializedName("id_batch") val idBatch: Int? = null,
    @SerializedName("jumlah_resep") val jumlahResep: Int,
    @SerializedName("jumlah_tebus") val jumlahTebus: Int,
    @SerializedName("harga_satuan") val hargaSatuan: Double,
    @SerializedName("aturan_pakai") val aturanPakai: String,
    val obat: ObatRef? = null,
    val batch: BatchObat? = null
)

data class Resep(
    @SerializedName("id_resep") val idResep: Int,
    @SerializedName("id_kunjungan") val idKunjungan: Int,
    @SerializedName("tgl_resep") val tglResep: String,
    @SerializedName("status_tebus") val statusTebus: String,
    val kunjungan: Kunjungan? = null,
    val details: List<DetailResep> = emptyList()
)

data class CopyRecipeItem(
    @SerializedName("id_obat") val idObat: Int,
    @SerializedName("nama_obat") val namaObat: String,
    val satuan: String,
    @SerializedName("aturan_pakai") val aturanPakai: String,
    @SerializedName("jumlah_resep") val jumlahResep: Int,
    @SerializedName("jumlah_tebus") val jumlahTebus: Int,
    @SerializedName("sisa_belum_tebus") val sisaBelumTebus: Int,
    val keterangan: String
)

data class CopyRecipeData(
    @SerializedName("clinic_name") val clinicName: String,
    @SerializedName("document_type") val documentType: String,
    @SerializedName("id_resep") val idResep: Int,
    @SerializedName("tgl_resep") val tglResep: String,
    @SerializedName("printed_at") val printedAt: String,
    val pasien: Pasien,
    val dokter: DoctorSummary,
    val items: List<CopyRecipeItem>
)

// ============================================================================
// BILLING, RECEIPT & MEDICAL LETTER
// ============================================================================

data class PendingBill(
    @SerializedName("id_kunjungan") val idKunjungan: Int,
    @SerializedName("tgl_kunjung") val tglKunjung: String,
    val pasien: Pasien,
    val dokter: DoctorSummary,
    @SerializedName("status_resep") val statusResep: String,
    @SerializedName("total_obat") val totalObat: Double,
    @SerializedName("status_bayar") val statusBayar: String,
    @SerializedName("id_transaksi") val idTransaksi: Int? = null,
    val transaksi: Transaksi? = null
)

data class CreateTransactionRequest(
    @SerializedName("id_kunjungan") val idKunjungan: Int,
    @SerializedName("biaya_jasa") val biayaJasa: Double,
    @SerializedName("metode_bayar") val metodeBayar: String // tunai, qris, debit, transfer
)

data class Transaksi(
    @SerializedName("id_transaksi") val idTransaksi: Int,
    @SerializedName("id_kunjungan") val idKunjungan: Int,
    @SerializedName("id_user") val idUser: Int,
    @SerializedName("biaya_jasa") val biayaJasa: Double,
    @SerializedName("total_obat") val totalObat: Double,
    @SerializedName("total_bayar") val totalBayar: Double,
    @SerializedName("metode_bayar") val metodeBayar: String,
    @SerializedName("status_bayar") val statusBayar: String,
    @SerializedName("tgl_transaksi") val tglTransaksi: String,
    val kunjungan: Kunjungan? = null,
    val kasir: DoctorSummary? = null
)

data class ReceiptData(
    @SerializedName("clinic_name") val clinicName: String,
    @SerializedName("document_type") val documentType: String,
    val transaksi: Transaksi,
    @SerializedName("total_verifikasi") val totalVerifikasi: Double
)

data class MedicalLetterVisit(
    @SerializedName("id_kunjungan") val idKunjungan: Int,
    @SerializedName("tgl_kunjung") val tglKunjung: String,
    val nik: String,
    @SerializedName("nama_pasien") val namaPasien: String,
    @SerializedName("tgl_lahir") val tglLahir: String,
    val alamat: String? = null,
    val diagnosis: String? = null,
    val tindakan: String? = null,
    @SerializedName("nama_dokter") val namaDokter: String,
    val spesialisasi: String? = null
)

data class MedicalLetterData(
    @SerializedName("clinic_name") val clinicName: String,
    @SerializedName("document_type") val documentType: String,
    @SerializedName("issued_at") val issuedAt: String,
    val visit: MedicalLetterVisit
)

// ============================================================================
// LOGS, ALERTS & OWNER READ-ONLY REPORTS
// ============================================================================

data class LowStockLog(
    @SerializedName("id_log") val idLog: Int,
    @SerializedName("id_obat") val idObat: Int,
    @SerializedName("nama_obat") val namaObat: String? = null,
    @SerializedName("pesan_peringatan") val pesanPeringatan: String,
    @SerializedName("tgl_log") val tglLog: String,
    val obat: ObatRef? = null
)

data class LowStockAlertPayload(
    @SerializedName("low_stock_medicines") val lowStockMedicines: List<ObatStockSummary>,
    @SerializedName("recent_alerts") val recentAlerts: List<LowStockLog>
)

data class AuditRmRow(
    @SerializedName("id_audit") val idAudit: Int,
    @SerializedName("tgl_ubah") val tglUbah: String,
    @SerializedName("id_kunjungan") val idKunjungan: Int,
    val nik: String,
    @SerializedName("nama_pasien") val namaPasien: String,
    @SerializedName("dokter_pengubah") val dokterPengubah: String,
    @SerializedName("diagnosis_lama") val diagnosisLama: String? = null,
    @SerializedName("diagnosis_baru") val diagnosisBaru: String? = null
)

data class SystemLogsPayload(
    @SerializedName("log_peringatan") val logPeringatan: List<LowStockLog>,
    @SerializedName("log_audit_rm") val logAuditRm: List<AuditRmRow>
)

data class FinanceSummary(
    @SerializedName("total_transactions") val totalTransactions: Int,
    @SerializedName("total_biaya_jasa") val totalBiayaJasa: Double,
    @SerializedName("total_obat") val totalObat: Double,
    @SerializedName("grand_total") val grandTotal: Double
)

data class FinanceRow(
    @SerializedName("id_transaksi") val idTransaksi: Int,
    @SerializedName("tgl_transaksi") val tglTransaksi: String,
    val tanggal: String,
    @SerializedName("id_kunjungan") val idKunjungan: Int,
    @SerializedName("nama_pasien") val namaPasien: String,
    @SerializedName("nama_kasir") val namaKasir: String,
    @SerializedName("biaya_jasa") val biayaJasa: Double,
    @SerializedName("total_obat") val totalObat: Double,
    @SerializedName("total_bayar") val totalBayar: Double,
    @SerializedName("metode_bayar") val metodeBayar: String,
    @SerializedName("status_bayar") val statusBayar: String
)

data class FinanceReportResponse(
    val summary: FinanceSummary,
    val data: List<FinanceRow>
)

data class StockReportBatchRow(
    @SerializedName("id_batch") val idBatch: Int,
    @SerializedName("nama_obat") val namaObat: String,
    @SerializedName("no_batch") val noBatch: String,
    @SerializedName("tgl_expired") val tglExpired: String,
    @SerializedName("stok_tersedia") val stokTersedia: Int
)

data class StockReportPayload(
    @SerializedName("stock_summary") val stockSummary: List<ObatStockSummary>,
    val batches: List<StockReportBatchRow>
)

// Generic API response wrappers
data class DataResponse<T>(
    val message: String? = null,
    val data: T
)

data class MessageResponse(
    val message: String
)

data class ApiErrorResponse(
    val message: String? = null,
    @SerializedName("error_code") val errorCode: String? = null,
    val conflicts: List<String>? = null
)
