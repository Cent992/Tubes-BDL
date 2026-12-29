from collections import defaultdict
from flask import Blueprint, render_template, request
from auth_helpers import role_required
from db import query_all

owner_bp = Blueprint("owner", __name__)


@owner_bp.route("/owner")
@role_required("pemilik")
def index():
    tab = request.args.get("tab", "finance")
    date_from = request.args.get("from", "").strip()
    date_to = request.args.get("to", "").strip()

    where = []
    params = []
    if date_from:
        where.append("DATE(tgl_transaksi) >= %s")
        params.append(date_from)
    if date_to:
        where.append("DATE(tgl_transaksi) <= %s")
        params.append(date_to)

    where_sql = f"WHERE {' AND '.join(where)}" if where else ""
    finance_rows = query_all(
        f"SELECT * FROM v_laporan_keuangan {where_sql} ORDER BY tgl_transaksi DESC",
        tuple(params),
    )

    total_revenue = sum(float(r.get("total_bayar") or 0) for r in finance_rows)
    total_fee = sum(float(r.get("biaya_jasa") or 0) for r in finance_rows)
    total_medicine = sum(float(r.get("total_obat") or 0) for r in finance_rows)
    total_tx = len(finance_rows)

    daily = defaultdict(float)
    for r in finance_rows:
        day_str = str(r.get("tgl_transaksi") or "")[:10]
        if day_str:
            daily[day_str] += float(r.get("total_bayar") or 0)
    chart_labels = sorted(daily.keys())
    chart_values = [daily[k] for k in chart_labels]

    stock_summary = query_all("SELECT * FROM v_stok_obat_fefo ORDER BY nama_obat")
    audit_logs = query_all("SELECT * FROM v_laporan_audit_rm LIMIT 150")

    return render_template(
        "owner/index.html",
        tab=tab,
        date_from=date_from,
        date_to=date_to,
        finance_rows=finance_rows,
        total_revenue=total_revenue,
        total_fee=total_fee,
        total_medicine=total_medicine,
        total_tx=total_tx,
        chart_labels=chart_labels,
        chart_values=chart_values,
        stock_summary=stock_summary,
        audit_logs=audit_logs,
    )
