from datetime import date, timedelta
from flask import Blueprint, flash, g, jsonify, redirect, render_template, request, url_for
from auth_helpers import role_required
from db import db_transaction, execute, query_all, query_one

doctor_bp = Blueprint("doctor", __name__)


@doctor_bp.route("/doctor")
@role_required("dokter")
def index():
    tab = request.args.get("tab", "queue")
    date_range = request.args.get("range", "all")
    q = request.args.get("q", "").strip()
    doc_id = g.user["id_user"]

    active_queue = query_all(
        """
        SELECT k.*, p.nama AS nama_pasien, p.nik, p.alergi_obat,
               r.id_resep, r.status_tebus
        FROM kunjungan k
        JOIN pasien p ON p.id_pasien = k.id_pasien
        LEFT JOIN resep r ON r.id_kunjungan = k.id_kunjungan
        WHERE k.id_dokter = %s AND k.status IN ('menunggu', 'diperiksa')
        ORDER BY k.tgl_kunjung ASC
        """,
        (doc_id,),
    )

    where = ["k.id_dokter = %s", "k.status = 'selesai'"]
    params = [doc_id]
    if date_range == "today":
        where.append("DATE(k.tgl_kunjung) = CURDATE()")
    elif date_range == "7d":
        where.append("k.tgl_kunjung >= %s")
        params.append((date.today() - timedelta(days=7)).isoformat())
    elif date_range == "30d":
        where.append("k.tgl_kunjung >= %s")
        params.append((date.today() - timedelta(days=30)).isoformat())
    if q:
        where.append("(p.nama LIKE %s OR p.nik LIKE %s OR k.diagnosis LIKE %s)")
        like = f"%{q}%"
        params.extend([like, like, like])

    completed_visits = query_all(
        f"""
        SELECT k.*, p.nama AS nama_pasien, p.nik
        FROM kunjungan k
        JOIN pasien p ON p.id_pasien = k.id_pasien
        WHERE {' AND '.join(where)}
        ORDER BY k.tgl_kunjung DESC
        LIMIT 150
        """,
        tuple(params),
    )

    medicines = query_all("SELECT * FROM v_stok_obat_fefo ORDER BY nama_obat")
    low_stock_alerts = [m for m in medicines if m["status_stok"] == "MENIPIS"]

    return render_template(
        "doctor/index.html",
        tab=tab,
        date_range=date_range,
        q=q,
        active_queue=active_queue,
        completed_visits=completed_visits,
        medicines=medicines,
        low_stock_alerts=low_stock_alerts,
    )


@doctor_bp.route("/doctor/visits/<int:visit_id>/examine", methods=["POST"])
@role_required("dokter")
def examine(visit_id: int):
    keluhan = request.form.get("keluhan", "").strip()
    diagnosis = request.form.get("diagnosis", "").strip()
    tindakan = request.form.get("tindakan", "").strip()
    status = request.form.get("status", "diperiksa")
    if status not in ("diperiksa", "selesai"):
        status = "diperiksa"

    with db_transaction() as cur:
        cur.execute("SET @current_user_id = %s", (g.user["id_user"],))
        cur.execute(
            "UPDATE kunjungan SET keluhan=%s, diagnosis=%s, tindakan=%s, status=%s WHERE id_kunjungan=%s AND id_dokter=%s",
            (keluhan, diagnosis, tindakan, status, visit_id, g.user["id_user"]),
        )
    flash("EMR examination saved successfully.", "success")
    return redirect(url_for("doctor.index", tab="queue"))


@doctor_bp.route("/doctor/visits/<int:visit_id>/revise-diagnosis", methods=["POST"])
@role_required("dokter")
def revise_diagnosis(visit_id: int):
    new_diag = request.form.get("diagnosis_baru", "").strip()
    if not new_diag:
        flash("New diagnosis is required.", "error")
        return redirect(url_for("doctor.index", tab="queue"))

    with db_transaction() as cur:
        cur.execute("SET @current_user_id = %s", (g.user["id_user"],))
        cur.execute(
            "UPDATE kunjungan SET diagnosis=%s WHERE id_kunjungan=%s AND id_dokter=%s",
            (new_diag, visit_id, g.user["id_user"]),
        )
    flash("Diagnosis revised and automatically recorded in log_audit_rm.", "success")
    return redirect(url_for("doctor.index", tab="queue"))


@doctor_bp.route("/doctor/prescriptions", methods=["POST"])
@role_required("dokter")
def store_prescription():
    visit_id = request.form.get("id_kunjungan", type=int)
    obat_ids = request.form.getlist("id_obat[]")
    qtys = request.form.getlist("jumlah_resep[]")
    dosages = request.form.getlist("aturan_pakai[]")

    visit = query_one(
        """
        SELECT k.id_kunjungan, p.nama AS nama_pasien, p.alergi_obat
        FROM kunjungan k JOIN pasien p ON p.id_pasien = k.id_pasien
        WHERE k.id_kunjungan = %s AND k.id_dokter = %s
        """,
        (visit_id, g.user["id_user"]),
    )
    if not visit or not obat_ids:
        flash("Please select at least one medicine for the E-Resep.", "error")
        return redirect(url_for("doctor.index", tab="queue"))

    alergi = (visit["alergi_obat"] or "").strip().lower()
    items = []
    for oid_str, qty_str, dos in zip(obat_ids, qtys, dosages):
        oid = int(oid_str)
        qty = int(qty_str)
        obat = query_one("SELECT id_obat, nama_obat, harga_jual FROM obat WHERE id_obat=%s", (oid,))
        if not obat or qty <= 0:
            continue
        if alergi and alergi not in ("tidak ada", "-", "none"):
            tokens = [tok.strip() for tok in alergi.replace(";", ",").split(",") if len(tok.strip()) >= 3]
            if any(tok in obat["nama_obat"].lower() for tok in tokens):
                flash(
                    f"Patient {visit['nama_pasien']} has recorded drug allergy ({visit['alergi_obat']}), which conflicts with {obat['nama_obat']}. Please replace this medicine before saving!",
                    "allergy_warning",
                )
                return redirect(url_for("doctor.index", tab="queue"))
        items.append((obat, qty, dos.strip() or "3x1 Sesudah Makan"))

    with db_transaction() as cur:
        cur.execute("SELECT id_resep FROM resep WHERE id_kunjungan=%s", (visit_id,))
        existing = cur.fetchone()
        if existing:
            resep_id = existing["id_resep"]
            cur.execute("UPDATE resep SET status_tebus='baru', tgl_resep=NOW() WHERE id_resep=%s", (resep_id,))
            cur.execute("DELETE FROM detail_resep WHERE id_resep=%s AND id_batch IS NULL", (resep_id,))
        else:
            cur.execute("INSERT INTO resep (id_kunjungan, tgl_resep, status_tebus) VALUES (%s, NOW(), 'baru')", (visit_id,))
            resep_id = cur.lastrowid

        for obat, qty, dos in items:
            cur.execute(
                """
                INSERT INTO detail_resep (id_resep, id_obat, id_batch, jumlah_resep, jumlah_tebus, harga_satuan, aturan_pakai)
                VALUES (%s, %s, NULL, %s, 0, %s, %s)
                """,
                (resep_id, obat["id_obat"], qty, obat["harga_jual"], dos),
            )

    flash("Paperless E-Resep issued and sent to Pharmacy queue.", "success")
    return redirect(url_for("doctor.index", tab="queue"))


@doctor_bp.route("/doctor/patients/<int:patient_id>/history")
@role_required("dokter")
def patient_history_json(patient_id: int):
    patient = query_one("SELECT * FROM pasien WHERE id_pasien=%s", (patient_id,))
    visits = query_all(
        """
        SELECT k.id_kunjungan, DATE_FORMAT(k.tgl_kunjung, '%%Y-%%m-%%d %%H:%%i') AS tgl_kunjung,
               k.status, k.keluhan, k.diagnosis, k.tindakan, u.nama_lengkap AS nama_dokter
        FROM kunjungan k
        JOIN users u ON u.id_user = k.id_dokter
        WHERE k.id_pasien = %s
        ORDER BY k.tgl_kunjung DESC
        LIMIT 30
        """,
        (patient_id,),
    )
    if patient and patient.get("tgl_lahir"):
        patient["tgl_lahir"] = str(patient["tgl_lahir"])
    return jsonify({"patient": patient, "visits": visits})
