from collections import defaultdict
from flask import flash, g, redirect, render_template, request, url_for
from models import DetailResep, JadwalDokter, LogAuditRM, Obat, Transaksi


class TransaksiController:
    """«control» TransaksiController — Pembayaran Kasir & Laporan Read-Only Pemilik Klinik"""

    @staticmethod
    def kasir_dashboard():
        status_filter = request.args.get("filter", "belum_lunas")
        visits = Transaksi.bills_list()
        all_bills = []
        unpaid_count = 0
        paid_count = 0

        for v in visits:
            details = DetailResep.by_resep(v["id_resep"]) if v["id_resep"] else []
            med_total = 0.0
            if v["id_resep"] and v["status_tebus"] != "tertunda":
                med_total = sum(
                    DetailResep.hitung_subtotal(d["jumlah_tebus"], d["harga_satuan"])
                    for d in details if d["id_batch"] is not None and d["jumlah_tebus"] > 0
                )
            is_paid = v["status_bayar"] == "lunas"
            if is_paid:
                paid_count += 1
            else:
                unpaid_count += 1
            v["details"] = details
            v["med_total"] = med_total
            v["is_paid"] = is_paid
            all_bills.append(v)

        if status_filter == "belum_lunas":
            bills = [b for b in all_bills if not b["is_paid"]]
        elif status_filter == "lunas":
            bills = [b for b in all_bills if b["is_paid"]]
        else:
            bills = all_bills

        return render_template(
            "kasir_laporan.html",
            mode="kasir",
            status_filter=status_filter,
            bills=bills,
            unpaid_count=unpaid_count,
            paid_count=paid_count,
            today_revenue=Transaksi.today_revenue(),
        )

    @staticmethod
    def proses_bayar():
        visit_id = request.form.get("id_kunjungan", type=int)
        biaya_jasa = request.form.get("biaya_jasa", type=float) or 0.0
        metode = request.form.get("metode_bayar", "TUNAI").strip()
        Transaksi.lunasi(visit_id, g.user.id_user, biaya_jasa, metode)
        flash("Pembayaran berhasil diproses (Status: LUNAS).", "success")
        return redirect(url_for("kasir_dashboard", filter="lunas"))

    @staticmethod
    def cetak_struk(tx_id: int):
        tx = Transaksi.find_receipt(tx_id)
        if not tx:
            flash("Transaksi tidak ditemukan.", "error")
            return redirect(url_for("kasir_dashboard"))
        details = [d for d in DetailResep.by_resep(tx["id_resep"]) if d["jumlah_tebus"] > 0] if tx["id_resep"] else []
        verified_total = Transaksi.hitung_total(tx["id_kunjungan"]) or float(tx["total_bayar"])
        return render_template("kasir_laporan.html", mode="print_receipt", tx=tx, details=details, verified_total=verified_total)

    @staticmethod
    def rekap_laporan():
        tab = request.args.get("tab", "finance")
        date_from = request.args.get("from", "").strip()
        date_to = request.args.get("to", "").strip()
        finance_rows = Transaksi.finance_report(date_from, date_to)

        daily = defaultdict(float)
        for r in finance_rows:
            day_str = str(r.get("tgl_transaksi") or "")[:10]
            if day_str:
                daily[day_str] += float(r.get("total_bayar") or 0)

        return render_template(
            "kasir_laporan.html",
            mode="owner",
            tab=tab,
            date_from=date_from,
            date_to=date_to,
            finance_rows=finance_rows,
            total_revenue=sum(float(r.get("total_bayar") or 0) for r in finance_rows),
            total_fee=sum(float(r.get("biaya_jasa") or 0) for r in finance_rows),
            total_medicine=sum(float(r.get("total_obat") or 0) for r in finance_rows),
            total_tx=len(finance_rows),
            chart_labels=sorted(daily.keys()),
            chart_values=[daily[k] for k in sorted(daily.keys())],
            stock_summary=Obat.fefo_summary(),
            audit_logs=LogAuditRM.recent(150),
            schedules=JadwalDokter.all(only_active=True),
        )
