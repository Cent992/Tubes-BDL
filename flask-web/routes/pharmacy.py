from datetime import date
from flask import Blueprint, flash, redirect, render_template, request, url_for
from auth_helpers import role_required
from db import db_transaction, execute, query_all, query_one

pharmacy_bp = Blueprint("pharmacy", __name__)


@pharmacy_bp.route("/pharmacy")
@role_required("apoteker")
def index():
    tab = request.args.get("tab", "prescriptions")
    status_filter = request.args.get("status", "all")

    where = "WHERE r.status_tebus = %s" if status_filter != "all" else ""
    params = (status_filter,) if status_filter != "all" else ()

    prescriptions = query_all(
        f"""
        SELECT r.*, k.id_kunjungan, p.nama AS nama_pasien, p.nik, p.alergi_obat,
               d.nama_lengkap AS nama_dokter, t.status_bayar
        FROM resep r
        JOIN kunjungan k ON k.id_kunjungan = r.id_kunjungan
        JOIN pasien p ON p.id_pasien = k.id_pasien
        JOIN users d ON d.id_user = k.id_dokter
        LEFT JOIN transaksi t ON t.id_kunjungan = k.id_kunjungan
        {where}
        ORDER BY r.tgl_resep DESC
        LIMIT 100
        """,
        params,
    )

    for rx in prescriptions:
        rx["details"] = query_all(
            """
            SELECT dr.*, o.nama_obat, o.satuan, b.no_batch
            FROM detail_resep dr
            JOIN obat o ON o.id_obat = dr.id_obat
            LEFT JOIN batch_obat b ON b.id_batch = dr.id_batch
            WHERE dr.id_resep = %s
            ORDER BY dr.id_detail
            """,
            (rx["id_resep"],),
        )

    medicines = query_all("SELECT * FROM v_stok_obat_fefo ORDER BY nama_obat")
    low_stock_alerts = [m for m in medicines if m["status_stok"] == "MENIPIS"]
    all_obat = query_all("SELECT * FROM obat ORDER BY nama_obat")
    batches = query_all(
        """
        SELECT b.*, o.nama_obat, o.satuan
        FROM batch_obat b
        JOIN obat o ON o.id_obat = b.id_obat
        ORDER BY b.tgl_expired ASC
        """
    )
    opname_logs = query_all(
        """
        SELECT s.*, b.no_batch, o.nama_obat, u.nama_lengkap AS nama_petugas
        FROM stock_opname s
        JOIN batch_obat b ON b.id_batch = s.id_batch
        JOIN obat o ON o.id_obat = b.id_obat
        LEFT JOIN users u ON u.id_user = s.id_user
        ORDER BY s.id_opname DESC
        LIMIT 100
        """
    )

    return render_template(
        "pharmacy/index.html",
        tab=tab,
        status_filter=status_filter,
        prescriptions=prescriptions,
        low_stock_alerts=low_stock_alerts,
        all_obat=all_obat,
        batches=batches,
        opname_logs=opname_logs,
        today_str=date.today().isoformat(),
    )


@pharmacy_bp.route("/pharmacy/prescriptions/<int:resep_id>/validate-fefo", methods=["POST"])
@role_required("apoteker")
def validate_fefo(resep_id: int):
    mode = request.form.get("mode", "full")
    details = query_all("SELECT * FROM detail_resep WHERE id_resep=%s ORDER BY id_detail", (resep_id,))
    if not details:
        flash("Prescription has no medicine items.", "error")
        return redirect(url_for("pharmacy.index", tab="prescriptions"))

    partial_map = {}
    if mode == "partial":
        d_ids = request.form.getlist("detail_id[]")
        d_qtys = request.form.getlist("jumlah_tebus[]")
        for did, dq in zip(d_ids, d_qtys):
            partial_map[int(did)] = int(dq)

    with db_transaction() as cur:
        cur.execute("DELETE FROM detail_resep WHERE id_resep=%s AND id_batch IS NULL", (resep_id,))
        has_clinic_qty = False
        for d in details:
            if mode == "outside":
                qty_tebus = 0
            elif mode == "partial":
                qty_tebus = partial_map.get(d["id_detail"], d["jumlah_resep"])
            else:
                qty_tebus = d["jumlah_resep"]

            if qty_tebus > 0:
                has_clinic_qty = True

            cur.callproc(
                "sp_potong_stok_fefo",
                (resep_id, d["id_obat"], d["jumlah_resep"], qty_tebus, d["aturan_pakai"]),
            )

        new_status = "diproses" if has_clinic_qty else "selesai"
        cur.execute("UPDATE resep SET status_tebus=%s WHERE id_resep=%s", (new_status, resep_id))

    if mode == "outside":
        flash("Outside redemption saved (total_obat = Rp 0). Ready to print Salinan Resep.", "success")
    else:
        flash("FEFO batch allocated cleanly! Awaiting Cashier payment (Lunas) before handover.", "success")
    return redirect(url_for("pharmacy.index", tab="prescriptions"))


@pharmacy_bp.route("/pharmacy/prescriptions/<int:resep_id>/defer", methods=["POST"])
@role_required("apoteker")
def defer(resep_id: int):
    note = request.form.get("catatan", "").strip()
    execute("UPDATE resep SET status_tebus='tertunda' WHERE id_resep=%s", (resep_id,))
    flash(f"Prescription deferred (tertunda). Note sent to Doctor: {note}", "success")
    return redirect(url_for("pharmacy.index", tab="prescriptions"))


@pharmacy_bp.route("/pharmacy/prescriptions/<int:resep_id>/handover", methods=["POST"])
@role_required("apoteker")
def handover(resep_id: int):
    # Trigger trg_before_update_resep_cek_lunas strictly blocks if Cashier is not yet 'lunas'
    execute("UPDATE resep SET status_tebus='selesai' WHERE id_resep=%s", (resep_id,))
    flash("Medicine handed over to patient. Prescription marked Completed (Selesai).", "success")
    return redirect(url_for("pharmacy.index", tab="prescriptions"))


@pharmacy_bp.route("/pharmacy/prescriptions/<int:resep_id>/copy-recipe")
@role_required("apoteker")
def copy_recipe(resep_id: int):
    resep = query_one(
        """
        SELECT r.*, p.nama AS nama_pasien, p.nik, p.alergi_obat, d.nama_lengkap AS nama_dokter
        FROM resep r
        JOIN kunjungan k ON k.id_kunjungan = r.id_kunjungan
        JOIN pasien p ON p.id_pasien = k.id_pasien
        JOIN users d ON d.id_user = k.id_dokter
        WHERE r.id_resep = %s
        """,
        (resep_id,),
    )
    if not resep:
        flash("Prescription not found.", "error")
        return redirect(url_for("pharmacy.index", tab="prescriptions"))
    details = query_all(
        """
        SELECT dr.*, o.nama_obat
        FROM detail_resep dr JOIN obat o ON o.id_obat = dr.id_obat
        WHERE dr.id_resep = %s
        """,
        (resep_id,),
    )
    return render_template("print/copy_recipe.html", resep=resep, details=details)
