from config import call_proc, query_all, query_one


class Transaksi:
    """«entity» Transaksi"""

    @staticmethod
    def lunasi(id_kunjungan: int, id_user: int, biaya_jasa: float, metode_bayar: str):
        return call_proc("sp_proses_pembayaran", (id_kunjungan, id_user, biaya_jasa, metode_bayar))

    @staticmethod
    def hitung_total(id_kunjungan: int) -> float:
        row = query_one("SELECT fn_hitung_total_tagihan(%s) AS total_verifikasi", (id_kunjungan,))
        return float(row["total_verifikasi"] if row and row["total_verifikasi"] is not None else 0.0)

    @staticmethod
    def today_revenue() -> float:
        row = query_one(
            "SELECT COALESCE(SUM(total_bayar), 0) AS rev FROM transaksi WHERE status_bayar='lunas' AND DATE(tgl_transaksi)=CURDATE()"
        )
        return float(row["rev"] if row else 0.0)

    @staticmethod
    def bills_list() -> list[dict]:
        return query_all(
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
            ORDER BY k.id_kunjungan DESC LIMIT 120
            """
        )

    @staticmethod
    def find_receipt(id_transaksi: int) -> dict | None:
        return query_one(
            """
            SELECT t.*, p.nama AS nama_pasien, d.nama_lengkap AS nama_dokter,
                   u.nama_lengkap AS nama_kasir, r.id_resep
            FROM transaksi t
            JOIN kunjungan k ON k.id_kunjungan = t.id_kunjungan
            JOIN pasien p ON p.id_pasien = k.id_pasien
            JOIN users d ON d.id_user = k.id_dokter
            JOIN users u ON u.id_user = t.id_user
            LEFT JOIN resep r ON r.id_kunjungan = k.id_kunjungan
            WHERE t.id_transaksi=%s
            """,
            (id_transaksi,),
        )

    @staticmethod
    def finance_report(date_from: str = "", date_to: str = "") -> list[dict]:
        where, params = [], []
        if date_from:
            where.append("DATE(tgl_transaksi) >= %s")
            params.append(date_from)
        if date_to:
            where.append("DATE(tgl_transaksi) <= %s")
            params.append(date_to)
        where_sql = f"WHERE {' AND '.join(where)}" if where else ""
        return query_all(f"SELECT * FROM v_laporan_keuangan {where_sql} ORDER BY tgl_transaksi DESC", tuple(params))
