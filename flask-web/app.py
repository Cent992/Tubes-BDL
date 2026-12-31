from flask import Flask, flash, g, redirect, request, url_for
from config import BusinessRuleError, Config
from controllers import (
    AuthController,
    FarmasiFEFOController,
    KunjunganController,
    ResepController,
    TransaksiController,
)


def format_rupiah(value) -> str:
    try:
        amount = int(round(float(value or 0)))
    except (ValueError, TypeError):
        amount = 0
    return f"Rp {amount:,}".replace(",", ".")


def status_class(status: str | None) -> str:
    if status in ("aktif", "selesai", "lunas", "AMAN"):
        return "status-pill bg-[#EBF5F0] text-[#145349] border border-[#C8E1D6]"
    if status in ("menunggu", "baru", "tertunda", "belum_lunas"):
        return "status-pill bg-[#FDF5E6] text-[#8A5312] border border-[#EED7AE]"
    if status in ("diperiksa", "diproses"):
        return "status-pill bg-[#EDF3F8] text-[#1E4B72] border border-[#C9DCEF]"
    if status in ("nonaktif", "batal", "MENIPIS"):
        return "status-pill bg-[#FCEEEB] text-[#9A3025] border border-[#F0CBC4]"
    return "status-pill bg-[#F3F1EC] text-[#485450] border border-[#DFDBD2]"


app = Flask(__name__, template_folder="views", static_folder="static")
app.secret_key = Config.SECRET_KEY
app.config["TEMPLATES_AUTO_RELOAD"] = True


@app.before_request
def _load_user():
    AuthController.load_session_user()


@app.errorhandler(BusinessRuleError)
def _handle_business_error(err: BusinessRuleError):
    flash(str(err), "error")
    return redirect(request.referrer or url_for("login"))


@app.context_processor
def inject_layout_context():
    user = g.get("user")
    role = user.get_role() if user else ""
    role_label = {
        "admin": "Administrator",
        "pendaftaran": "Pendaftaran",
        "dokter": "Dokter",
        "apoteker": "Apoteker",
        "kasir": "Kasir",
        "pemilik": "Pemilik Klinik",
    }.get(role, "")

    nav_map = {
        "admin": [
            {"tab": "staff", "label": "Akun Staf", "url": url_for("admin_dashboard", tab="staff")},
            {"tab": "schedules", "label": "Jadwal Dokter", "url": url_for("admin_dashboard", tab="schedules")},
            {"tab": "medicines", "label": "Master Obat", "url": url_for("admin_dashboard", tab="medicines")},
            {"tab": "batches", "label": "Batch & Opname", "url": url_for("admin_dashboard", tab="batches")},
            {"tab": "logs", "label": "Log Sistem", "url": url_for("admin_dashboard", tab="logs")},
        ],
        "pendaftaran": [
            {"tab": "patients", "label": "Data Pasien", "url": url_for("pendaftaran_dashboard", tab="patients")},
            {"tab": "visits", "label": "Kunjungan & Antrean", "url": url_for("pendaftaran_dashboard", tab="visits")},
            {"tab": "schedules", "label": "Jadwal Dokter", "url": url_for("pendaftaran_dashboard", tab="schedules")},
        ],
        "dokter": [
            {"tab": "queue", "label": "Antrean Aktif", "url": url_for("pemeriksaan_dashboard", tab="queue")},
            {"tab": "completed", "label": "Kunjungan Selesai", "url": url_for("pemeriksaan_dashboard", tab="completed")},
            {"tab": "schedules", "label": "Jadwal Dokter", "url": url_for("pemeriksaan_dashboard", tab="schedules")},
        ],
        "apoteker": [
            {"tab": "prescriptions", "label": "Antrean E-Resep", "url": url_for("apotek_dashboard", tab="prescriptions")},
            {"tab": "batches", "label": "Batch & Opname", "url": url_for("apotek_dashboard", tab="batches")},
        ],
        "kasir": [
            {"tab": "billing", "label": "Tagihan & Pembayaran", "url": url_for("kasir_dashboard")},
        ],
        "pemilik": [
            {"tab": "finance", "label": "Laporan Keuangan", "url": url_for("laporan_dashboard", tab="finance")},
            {"tab": "stock", "label": "Stok & Expired", "url": url_for("laporan_dashboard", tab="stock")},
            {"tab": "audit", "label": "Audit Rekam Medis", "url": url_for("laporan_dashboard", tab="audit")},
            {"tab": "schedules", "label": "Jadwal Dokter", "url": url_for("laporan_dashboard", tab="schedules")},
        ],
    }
    nav_items = nav_map.get(role, [])
    active_tab = request.args.get("tab") or (nav_items[0]["tab"] if nav_items else "")
    return {
        "current_user": user,
        "role_label": role_label,
        "nav_items": nav_items,
        "active_tab": active_tab,
        "rupiah": format_rupiah,
        "status_class": status_class,
    }


# ==================== ROUTING ====================
@app.route("/")
def root():
    if g.get("user"):
        return redirect(url_for(AuthController.role_home(g.user.get_role())))
    return redirect(url_for("login"))


# AuthController
app.add_url_rule("/login", "login", AuthController.login, methods=["GET", "POST"])
app.add_url_rule("/logout", "logout", AuthController.logout, methods=["POST"])
app.add_url_rule("/admin", "admin_dashboard", AuthController.role_required("admin")(AuthController.admin_dashboard))
app.add_url_rule("/admin/users", "admin_store_user", AuthController.role_required("admin")(AuthController.store_user), methods=["POST"])
app.add_url_rule("/admin/users/<int:user_id>/update", "admin_update_user", AuthController.role_required("admin")(AuthController.update_user), methods=["POST"])
app.add_url_rule("/admin/users/<int:user_id>/deactivate", "admin_deactivate_user", AuthController.role_required("admin")(AuthController.nonaktifkan_akun), methods=["POST"])
app.add_url_rule("/admin/users/<int:user_id>/activate", "admin_activate_user", AuthController.role_required("admin")(AuthController.aktifkan_akun), methods=["POST"])
app.add_url_rule("/admin/schedules", "admin_store_schedule", AuthController.role_required("admin")(lambda: AuthController.kelola_jadwal_dokter("create")), methods=["POST"])
app.add_url_rule("/admin/schedules/<int:jadwal_id>/update", "admin_update_schedule", AuthController.role_required("admin")(lambda jadwal_id: AuthController.kelola_jadwal_dokter("update", jadwal_id)), methods=["POST"])
app.add_url_rule("/admin/schedules/<int:jadwal_id>/delete", "admin_delete_schedule", AuthController.role_required("admin")(lambda jadwal_id: AuthController.kelola_jadwal_dokter("delete", jadwal_id)), methods=["POST"])

# KunjunganController
app.add_url_rule("/pendaftaran", "pendaftaran_dashboard", AuthController.role_required("pendaftaran")(KunjunganController.dashboard))
app.add_url_rule("/pendaftaran/patients", "pendaftaran_store_patient", AuthController.role_required("pendaftaran")(KunjunganController.store_patient), methods=["POST"])
app.add_url_rule("/pendaftaran/patients/<int:patient_id>/update", "pendaftaran_update_patient", AuthController.role_required("pendaftaran")(KunjunganController.update_patient), methods=["POST"])
app.add_url_rule("/pendaftaran/visits", "pendaftaran_store_visit", AuthController.role_required("pendaftaran")(KunjunganController.simpan_kunjungan), methods=["POST"])
app.add_url_rule("/pendaftaran/visits/<int:visit_id>/cancel", "pendaftaran_cancel_visit", AuthController.role_required("pendaftaran")(KunjunganController.batalkan_kunjungan), methods=["POST"])
app.add_url_rule("/visits/<int:visit_id>/medical-letter", "cetak_surat_medis", AuthController.role_required("dokter", "pendaftaran")(KunjunganController.cetak_surat_sakit))

# ResepController
app.add_url_rule("/pemeriksaan", "pemeriksaan_dashboard", AuthController.role_required("dokter")(ResepController.dashboard))
app.add_url_rule("/pemeriksaan/visits/<int:visit_id>/examine", "pemeriksaan_save_emr", AuthController.role_required("dokter")(ResepController.simpan_emr), methods=["POST"])
app.add_url_rule("/pemeriksaan/visits/<int:visit_id>/revise", "pemeriksaan_revise_diag", AuthController.role_required("dokter")(ResepController.revisi_diagnosis), methods=["POST"])
app.add_url_rule("/pemeriksaan/prescriptions", "pemeriksaan_store_resep", AuthController.role_required("dokter")(ResepController.simpan_eresep), methods=["POST"])
app.add_url_rule("/pemeriksaan/patients/<int:patient_id>/history", "pemeriksaan_patient_history", AuthController.role_required("dokter")(ResepController.riwayat_pasien_json))

# FarmasiFEFOController
app.add_url_rule("/apotek", "apotek_dashboard", AuthController.role_required("apoteker")(FarmasiFEFOController.dashboard))
app.add_url_rule("/apotek/prescriptions/<int:resep_id>/fefo", "apotek_alokasi_fefo", AuthController.role_required("apoteker")(FarmasiFEFOController.alokasi_fefo), methods=["POST"])
app.add_url_rule("/apotek/prescriptions/<int:resep_id>/defer", "apotek_tunda_resep", AuthController.role_required("apoteker")(FarmasiFEFOController.tunda_resep), methods=["POST"])
app.add_url_rule("/apotek/prescriptions/<int:resep_id>/handover", "apotek_serahkan_obat", AuthController.role_required("apoteker")(FarmasiFEFOController.serahkan_obat), methods=["POST"])
app.add_url_rule("/apotek/prescriptions/<int:resep_id>/copy", "apotek_cetak_salinan", AuthController.role_required("apoteker")(FarmasiFEFOController.cetak_salinan_resep))
app.add_url_rule("/admin/obat", "admin_store_obat", AuthController.role_required("admin")(FarmasiFEFOController.store_obat), methods=["POST"])
app.add_url_rule("/admin/obat/<int:obat_id>/update", "admin_update_obat", AuthController.role_required("admin")(FarmasiFEFOController.update_obat), methods=["POST"])
app.add_url_rule("/admin/obat/<int:obat_id>/delete", "admin_delete_obat", AuthController.role_required("admin")(FarmasiFEFOController.delete_obat), methods=["POST"])
app.add_url_rule("/batches", "store_batch", AuthController.role_required("admin", "apoteker")(FarmasiFEFOController.store_batch), methods=["POST"])
app.add_url_rule("/batches/<int:batch_id>/opname", "stock_opname", AuthController.role_required("admin", "apoteker")(FarmasiFEFOController.sesuaikan_opname), methods=["POST"])

# TransaksiController
app.add_url_rule("/kasir", "kasir_dashboard", AuthController.role_required("kasir")(TransaksiController.kasir_dashboard))
app.add_url_rule("/kasir/transactions", "kasir_proses_bayar", AuthController.role_required("kasir")(TransaksiController.proses_bayar), methods=["POST"])
app.add_url_rule("/kasir/transactions/<int:tx_id>/receipt", "kasir_cetak_struk", AuthController.role_required("kasir")(TransaksiController.cetak_struk))
app.add_url_rule("/laporan", "laporan_dashboard", AuthController.role_required("pemilik")(TransaksiController.rekap_laporan))

if __name__ == "__main__":
    app.run(host="127.0.0.1", port=5000, debug=False)
