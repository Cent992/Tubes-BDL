import re
from datetime import date
from flask import Blueprint, flash, redirect, render_template, request, url_for
from auth_helpers import role_required
from db import execute, query_all, query_one

registration_bp = Blueprint("registration", __name__)


def normalize_id_phone(raw: str) -> str:
    cleaned = re.sub(r"[^0-9+]", "", raw or "")
    if cleaned.startswith("0"):
        cleaned = "+62" + cleaned[1:]
    elif cleaned.startswith("62"):
        cleaned = "+" + cleaned
    elif cleaned and not cleaned.startswith("+62"):
        cleaned = "+62" + cleaned.lstrip("+")
    return cleaned


@registration_bp.route("/registration")
@role_required("pendaftaran")
def index():
    tab = request.args.get("tab", "patients")
    q = request.args.get("q", "").strip()
    status_filter = request.args.get("status", "all")

    if q:
        like = f"%{q}%"
        patients = query_all(
            "SELECT * FROM pasien WHERE nik LIKE %s OR nama LIKE %s OR no_telp LIKE %s ORDER BY nama LIMIT 100",
            (like, like, like),
        )
    else:
        patients = query_all("SELECT * FROM pasien ORDER BY nama LIMIT 100")

    if status_filter != "all":
        visits = query_all(
            "SELECT * FROM v_antrean_pasien WHERE status_kunjungan = %s ORDER BY id_kunjungan DESC LIMIT 150",
            (status_filter,),
        )
    else:
        visits = query_all("SELECT * FROM v_antrean_pasien ORDER BY id_kunjungan DESC LIMIT 150")

    doctors = query_all(
        "SELECT id_user, nama_lengkap, spesialisasi FROM users WHERE role='dokter' AND status_aktif='aktif' ORDER BY nama_lengkap"
    )
    schedules = query_all(
        """
        SELECT j.*, u.nama_lengkap AS nama_dokter, u.spesialisasi
        FROM jadwal_dokter j
        JOIN users u ON u.id_user = j.id_dokter
        WHERE j.status_jadwal = 'aktif' AND u.status_aktif = 'aktif'
        ORDER BY FIELD(j.hari,'Senin','Selasa','Rabu','Kamis','Jumat','Sabtu','Minggu'), j.jam_mulai
        """
    )

    return render_template(
        "registration/index.html",
        tab=tab,
        q=q,
        status_filter=status_filter,
        patients=patients,
        visits=visits,
        doctors=doctors,
        schedules=schedules,
        today_str=date.today().isoformat(),
    )


@registration_bp.route("/registration/patients", methods=["POST"])
@role_required("pendaftaran")
def store_patient():
    nik = request.form.get("nik", "").strip()
    nama = request.form.get("nama", "").strip()
    tgl_lahir = request.form.get("tgl_lahir", "").strip()
    alamat = request.form.get("alamat", "").strip()
    phone = normalize_id_phone(request.form.get("no_telp", ""))
    alergi = request.form.get("alergi_obat", "").strip() or "Tidak ada"

    if not re.fullmatch(r"[0-9]{16}", nik):
        flash("NIK must be exactly 16 numeric digits.", "error")
        return redirect(url_for("registration.index", tab="patients"))
    if not tgl_lahir or tgl_lahir > date.today().isoformat():
        flash("Date of birth cannot be in the future.", "error")
        return redirect(url_for("registration.index", tab="patients"))
    if not re.fullmatch(r"\+62[0-9]{9,13}", phone):
        flash("Phone number must use Indonesian +62 format with 9 to 13 digits after +62.", "error")
        return redirect(url_for("registration.index", tab="patients"))

    execute(
        "INSERT INTO pasien (nik, nama, tgl_lahir, alamat, no_telp, alergi_obat) VALUES (%s, %s, %s, %s, %s, %s)",
        (nik, nama, tgl_lahir, alamat, phone, alergi),
    )
    flash("Patient registered successfully.", "success")
    return redirect(url_for("registration.index", tab="patients"))


@registration_bp.route("/registration/patients/<int:patient_id>/update", methods=["POST"])
@role_required("pendaftaran")
def update_patient(patient_id: int):
    nik = request.form.get("nik", "").strip()
    nama = request.form.get("nama", "").strip()
    tgl_lahir = request.form.get("tgl_lahir", "").strip()
    alamat = request.form.get("alamat", "").strip()
    phone = normalize_id_phone(request.form.get("no_telp", ""))
    alergi = request.form.get("alergi_obat", "").strip() or "Tidak ada"

    if not re.fullmatch(r"[0-9]{16}", nik):
        flash("NIK must be exactly 16 numeric digits.", "error")
        return redirect(url_for("registration.index", tab="patients"))
    if not tgl_lahir or tgl_lahir > date.today().isoformat():
        flash("Date of birth cannot be in the future.", "error")
        return redirect(url_for("registration.index", tab="patients"))
    if not re.fullmatch(r"\+62[0-9]{9,13}", phone):
        flash("Phone number must use Indonesian +62 format with 9 to 13 digits after +62.", "error")
        return redirect(url_for("registration.index", tab="patients"))

    execute(
        "UPDATE pasien SET nik=%s, nama=%s, tgl_lahir=%s, alamat=%s, no_telp=%s, alergi_obat=%s WHERE id_pasien=%s",
        (nik, nama, tgl_lahir, alamat, phone, alergi, patient_id),
    )
    flash("Patient profile updated.", "success")
    return redirect(url_for("registration.index", tab="patients"))


@registration_bp.route("/registration/visits", methods=["POST"])
@role_required("pendaftaran")
def store_visit():
    id_pasien = request.form.get("id_pasien", type=int)
    id_dokter = request.form.get("id_dokter", type=int)
    keluhan = request.form.get("keluhan", "").strip()
    if not id_pasien or not id_dokter or not keluhan:
        flash("Patient, active doctor, and complaint are required.", "error")
        return redirect(url_for("registration.index", tab="patients"))

    execute(
        "INSERT INTO kunjungan (id_pasien, id_dokter, tgl_kunjung, status, keluhan) VALUES (%s, %s, NOW(), 'menunggu', %s)",
        (id_pasien, id_dokter, keluhan),
    )
    flash("Visit created and added to doctor queue.", "success")
    return redirect(url_for("registration.index", tab="visits"))


@registration_bp.route("/registration/visits/<int:visit_id>/cancel", methods=["POST"])
@role_required("pendaftaran")
def cancel_visit(visit_id: int):
    visit = query_one("SELECT status FROM kunjungan WHERE id_kunjungan=%s", (visit_id,))
    if not visit or visit["status"] != "menunggu":
        flash("Only visits with 'menunggu' status can be cancelled.", "error")
        return redirect(url_for("registration.index", tab="visits"))
    execute("UPDATE kunjungan SET status='batal' WHERE id_kunjungan=%s", (visit_id,))
    flash("Visit cancelled.", "success")
    return redirect(url_for("registration.index", tab="visits"))


@registration_bp.route("/visits/<int:visit_id>/medical-letter")
@role_required("dokter", "pendaftaran")
def medical_letter(visit_id: int):
    letter_type = request.args.get("type", "sakit")
    letter = query_one("SELECT * FROM v_surat_medis WHERE id_kunjungan=%s", (visit_id,))
    if not letter:
        flash("Medical certificate / referral is only available after the visit is completed (selesai).", "error")
        return redirect(request.referrer or url_for("root"))
    return render_template("print/medical_letter.html", letter=letter, letter_type=letter_type, today_label=date.today().strftime("%d %B %Y"))
