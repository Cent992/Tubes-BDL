from flask import flash, g, jsonify, redirect, render_template, request, url_for
from config import db_transaction, query_one
from models import JadwalDokter, Kunjungan, Obat, Pasien


class ResepController:
    """«control» ResepController — Pemeriksaan Medis, Revisi Diagnosis, E-Resep & Cek Alergi"""

    @staticmethod
    def dashboard():
        tab = request.args.get("tab", "queue")
        date_range = request.args.get("range", "all")
        q = request.args.get("q", "").strip()
        medicines = Obat.fefo_summary()
        low_stock_alerts = [m for m in medicines if m["status_stok"] == "MENIPIS"]
        return render_template(
            "pemeriksaan.html",
            tab=tab,
            date_range=date_range,
            q=q,
            active_queue=Kunjungan.doctor_active_queue(g.user.id_user),
            completed_visits=Kunjungan.doctor_completed(g.user.id_user, date_range, q),
            schedules=JadwalDokter.all(only_active=True),
            medicines=medicines,
            low_stock_alerts=low_stock_alerts,
        )

    @staticmethod
    def simpan_emr(visit_id: int):
        keluhan = request.form.get("keluhan", "").strip()
        diagnosis = request.form.get("diagnosis", "").strip()
        tindakan = request.form.get("tindakan", "").strip()
        status = request.form.get("status", "diperiksa")
        if status not in ("diperiksa", "selesai"):
            status = "diperiksa"
        Kunjungan.save_emr(visit_id, g.user.id_user, keluhan, diagnosis, tindakan, status)
        flash("Hasil pemeriksaan EMR berhasil disimpan.", "success")
        return redirect(url_for("pemeriksaan_dashboard", tab="queue"))

    @staticmethod
    def revisi_diagnosis(visit_id: int):
        new_diag = request.form.get("diagnosis_baru", "").strip()
        if not new_diag:
            flash("Diagnosis baru wajib diisi.", "error")
            return redirect(url_for("pemeriksaan_dashboard", tab="queue"))
        Kunjungan.revisi_diagnosis(visit_id, g.user.id_user, new_diag)
        flash("Diagnosis berhasil direvisi dan tercatat otomatis di log_audit_rm.", "success")
        return redirect(url_for("pemeriksaan_dashboard", tab="queue"))

    @staticmethod
    def simpan_eresep():
        visit_id = request.form.get("id_kunjungan", type=int)
        obat_ids = request.form.getlist("id_obat[]")
        qtys = request.form.getlist("jumlah_resep[]")
        dosages = request.form.getlist("aturan_pakai[]")

        visit = query_one(
            """
            SELECT k.id_kunjungan, p.nama AS nama_pasien, p.alergi_obat
            FROM kunjungan k JOIN pasien p ON p.id_pasien = k.id_pasien
            WHERE k.id_kunjungan=%s AND k.id_dokter=%s
            """,
            (visit_id, g.user.id_user),
        )
        if not visit or not obat_ids:
            flash("Pilih minimal satu obat untuk E-Resep.", "error")
            return redirect(url_for("pemeriksaan_dashboard", tab="queue"))

        pasien_obj = Pasien(nama=visit["nama_pasien"], alergi_obat=visit["alergi_obat"])
        items = []
        for oid_str, qty_str, dos in zip(obat_ids, qtys, dosages):
            obat = Obat.find_by_id(int(oid_str))
            qty = int(qty_str)
            if not obat or qty <= 0:
                continue
            if pasien_obj.has_alergi(obat["nama_obat"]):
                flash(
                    f"Pasien {visit['nama_pasien']} memiliki alergi ({visit['alergi_obat']}) yang bentrok dengan {obat['nama_obat']}. Ganti obat sebelum menyimpan!",
                    "allergy_warning",
                )
                return redirect(url_for("pemeriksaan_dashboard", tab="queue"))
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

        flash("E-Resep paperless berhasil diterbitkan ke antrean Apoteker.", "success")
        return redirect(url_for("pemeriksaan_dashboard", tab="queue"))

    @staticmethod
    def riwayat_pasien_json(patient_id: int):
        patient = Pasien.find_by_id(patient_id)
        if patient and patient.get("tgl_lahir"):
            patient["tgl_lahir"] = str(patient["tgl_lahir"])
        return jsonify({"patient": patient, "visits": Kunjungan.patient_history(patient_id)})
