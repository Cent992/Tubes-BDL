from datetime import date
from flask import flash, g, redirect, render_template, request, url_for
from config import db_transaction
from models import BatchObat, DetailResep, Obat, Resep, StockOpname


class FarmasiFEFOController:
    """«control» FarmasiFEFOController — Validasi E-Resep, Alokasi FEFO, Batch, Stock Opname"""

    @staticmethod
    def dashboard():
        tab = request.args.get("tab", "prescriptions")
        status_filter = request.args.get("status", "all")
        prescriptions = Resep.list_with_patient(status_filter)
        for rx in prescriptions:
            rx["details"] = DetailResep.by_resep(rx["id_resep"])
        medicines = Obat.fefo_summary()
        low_stock_alerts = [m for m in medicines if m["status_stok"] == "MENIPIS"]
        return render_template(
            "apotek_fefo.html",
            tab=tab,
            status_filter=status_filter,
            prescriptions=prescriptions,
            low_stock_alerts=low_stock_alerts,
            all_obat=Obat.all(),
            batches=BatchObat.all_with_obat(),
            opname_logs=StockOpname.history(),
            today_str=date.today().isoformat(),
        )

    @staticmethod
    def alokasi_fefo(resep_id: int):
        mode = request.form.get("mode", "full")
        details = DetailResep.by_resep(resep_id)
        if not details:
            flash("Resep tidak memiliki rincian obat.", "error")
            return redirect(url_for("apotek_dashboard", tab="prescriptions"))

        partial_map = {}
        if mode == "partial":
            for did, dq in zip(request.form.getlist("detail_id[]"), request.form.getlist("jumlah_tebus[]")):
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
                cur.callproc("sp_potong_stok_fefo", (resep_id, d["id_obat"], d["jumlah_resep"], qty_tebus, d["aturan_pakai"]))
            cur.execute("UPDATE resep SET status_tebus=%s WHERE id_resep=%s", ("diproses" if has_clinic_qty else "selesai", resep_id))

        flash("Alokasi FEFO berhasil diproses.", "success")
        return redirect(url_for("apotek_dashboard", tab="prescriptions"))

    @staticmethod
    def tunda_resep(resep_id: int):
        note = request.form.get("catatan", "").strip()
        Resep.ubah_status(resep_id, "tertunda")
        flash(f"Resep ditunda (tertunda). Catatan ke Dokter: {note}", "success")
        return redirect(url_for("apotek_dashboard", tab="prescriptions"))

    @staticmethod
    def serahkan_obat(resep_id: int):
        Resep.ubah_status(resep_id, "selesai")
        flash("Obat berhasil diserahkan ke pasien (Status: Selesai).", "success")
        return redirect(url_for("apotek_dashboard", tab="prescriptions"))

    @staticmethod
    def cetak_salinan_resep(resep_id: int):
        resep = Resep.find_for_copy(resep_id)
        if not resep:
            flash("Resep tidak ditemukan.", "error")
            return redirect(url_for("apotek_dashboard", tab="prescriptions"))
        return render_template("apotek_fefo.html", tab="print_copy", resep=resep, details=DetailResep.by_resep(resep_id))

    @staticmethod
    def store_obat():
        Obat.create(
            request.form.get("nama_obat", "").strip(),
            request.form.get("satuan", "").strip(),
            request.form.get("harga_jual", type=float) or 0.0,
            request.form.get("stok_minimal", type=int) or 0,
        )
        flash("Master obat berhasil ditambahkan.", "success")
        return redirect(url_for("admin_dashboard", tab="medicines"))

    @staticmethod
    def update_obat(obat_id: int):
        Obat.update(
            obat_id,
            request.form.get("nama_obat", "").strip(),
            request.form.get("satuan", "").strip(),
            request.form.get("harga_jual", type=float) or 0.0,
            request.form.get("stok_minimal", type=int) or 0,
        )
        flash("Master obat berhasil diperbarui.", "success")
        return redirect(url_for("admin_dashboard", tab="medicines"))

    @staticmethod
    def delete_obat(obat_id: int):
        if Obat.is_referenced(obat_id):
            flash("Obat tidak dapat dihapus karena sudah terikat pada batch_obat atau detail_resep.", "error")
            return redirect(url_for("admin_dashboard", tab="medicines"))
        Obat.delete(obat_id)
        flash("Master obat berhasil dihapus.", "success")
        return redirect(url_for("admin_dashboard", tab="medicines"))

    @staticmethod
    def store_batch():
        id_obat = request.form.get("id_obat", type=int)
        no_batch = request.form.get("no_batch", "").strip()
        tgl_expired = request.form.get("tgl_expired", "").strip()
        stok = request.form.get("stok_tersedia", type=int) or 0

        if not id_obat or not no_batch or tgl_expired <= date.today().isoformat() or stok <= 0:
            flash("Data batch tidak valid (expired harus > hari ini dan stok > 0).", "error")
            return redirect(request.referrer or url_for("apotek_dashboard", tab="batches"))
        if BatchObat.exists(id_obat, no_batch):
            flash("Kombinasi obat dan nomor batch sudah terdaftar.", "error")
            return redirect(request.referrer or url_for("apotek_dashboard", tab="batches"))

        BatchObat.create(id_obat, no_batch, tgl_expired, stok)
        flash("Batch obat baru berhasil dicatat.", "success")
        return redirect(request.referrer or url_for("apotek_dashboard", tab="batches"))

    @staticmethod
    def sesuaikan_opname(batch_id: int):
        qty = request.form.get("jumlah_kurang", type=int) or 0
        alasan = request.form.get("alasan", "").strip()
        StockOpname.catat_opname(batch_id, g.user.id_user, qty, alasan)
        flash("Stock opname berhasil dicatat (stok_lama & stok_baru tersimpan di stock_opname).", "success")
        return redirect(request.referrer or url_for("apotek_dashboard", tab="batches"))
