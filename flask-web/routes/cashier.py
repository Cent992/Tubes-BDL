from flask import Blueprint, flash, g, redirect, render_template, request, url_for
from auth_helpers import role_required
from db import call_proc, query_all, query_one

cashier_bp = Blueprint("cashier", __name__)


@cashier_bp.route("/cashier")
@role_required("kasir")
def index():
    status_filter = request.args.get("filter", "belum_lunas")
    visits = query_all(
        """
        SELECT k.id_kunjungan, k.tgl_kunjung, k.status AS status_kunjungan,
               p.nama AS nama_pasien, d.nama_lengkap AS nama_dokter,
               r.id_resep, r.status_tebus,
               t.id_transaksi, t.biaya_jasa, t.total_obat AS tx_total_obat,
               t.total_bayar, t.metode_bayar, t.status_bayar, t.tgl_transaksi
        FROM kunjungan k
        JOIN pasien p ON p.id_pasien = k.id_pasien
        JOIN users d ON d.id_user = k.id_dokter
        LEFT JOIN resep r ON r.id_kunjungan = k.id_kunjungan
        LEFT JOIN transaksi t ON t.id_kunjungan = k.id_kunjungan
        WHERE k.status IN ('diperiksa', 'selesai')
        ORDER BY k.id_kunjungan DESC
        LIMIT 120
        """
    )

    all_bills = []
    unpaid_count = 0
    paid_count = 0
    today_revenue = 0.0

    today_row = query_one(
        "SELECT COALESCE(SUM(total_bayar), 0) AS rev FROM transaksi WHERE status_bayar='lunas' AND DATE(tgl_transaksi)=CURDATE()"
    )
    today_revenue = float(today_row["rev"] if today_row else 0)

    for v in visits:
        details = []
        med_total = 0.0
        if v["id_resep"]:
            details = query_all(
                """
                SELECT dr.*, o.nama_obat
                FROM detail_resep dr JOIN obat o ON o.id_obat = dr.id_obat
                WHERE dr.id_resep = %s
                """,
                (v["id_resep"],),
            )
            if v["status_tebus"] != "tertunda":
                med_total = sum(float(d["jumlah_tebus"]) * float(d["harga_satuan"]) for d in details if d["id_batch"] is not None and d["jumlah_tebus"] > 0)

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
        "cashier/index.html",
        status_filter=status_filter,
        bills=bills,
        unpaid_count=unpaid_count,
        paid_count=paid_count,
        today_revenue=today_revenue,
    )


@cashier_bp.route("/cashier/transactions", methods=["POST"])
@role_required("kasir")
def store_transaction():
    visit_id = request.form.get("id_kunjungan", type=int)
    biaya_jasa = request.form.get("biaya_jasa", type=float) or 0.0
    metode = request.form.get("metode_bayar", "TUNAI").strip()

    call_proc("sp_proses_pembayaran", (visit_id, g.user["id_user"], biaya_jasa, metode))
    flash("Payment processed successfully (Status: LUNAS).", "success")
    return redirect(url_for("cashier.index", filter="lunas"))


@cashier_bp.route("/cashier/transactions/<int:tx_id>/receipt")
@role_required("kasir")
def receipt(tx_id: int):
    tx = query_one(
        """
        SELECT t.*, p.nama AS nama_pasien, d.nama_lengkap AS nama_dokter,
               u.nama_lengkap AS nama_kasir, r.id_resep
        FROM transaksi t
        JOIN kunjungan k ON k.id_kunjungan = t.id_kunjungan
        JOIN pasien p ON p.id_pasien = k.id_pasien
        JOIN users d ON d.id_user = k.id_dokter
        JOIN users u ON u.id_user = t.id_user
        LEFT JOIN resep r ON r.id_kunjungan = k.id_kunjungan
        WHERE t.id_transaksi = %s
        """,
        (tx_id,),
    )
    if not tx:
        flash("Transaction not found.", "error")
        return redirect(url_for("cashier.index"))

    details = []
    if tx["id_resep"]:
        details = query_all(
            "SELECT dr.*, o.nama_obat FROM detail_resep dr JOIN obat o ON o.id_obat = dr.id_obat WHERE dr.id_resep=%s AND dr.jumlah_tebus > 0",
            (tx["id_resep"],),
        )
    fn_row = query_one("SELECT fn_hitung_total_tagihan(%s) AS total_verifikasi", (tx["id_kunjungan"],))
    verified_total = float(fn_row["total_verifikasi"] if fn_row and fn_row["total_verifikasi"] is not None else tx["total_bayar"])

    return render_template("print/receipt.html", tx=tx, details=details, verified_total=verified_total)
