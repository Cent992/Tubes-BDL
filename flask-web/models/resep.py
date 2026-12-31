from config import execute, query_all, query_one


class Resep:
    """«entity» Resep"""

    @staticmethod
    def list_with_patient(status_filter: str = "all") -> list[dict]:
        where = "WHERE r.status_tebus=%s" if status_filter != "all" else ""
        params = (status_filter,) if status_filter != "all" else ()
        return query_all(
            f"""
            SELECT r.*, k.id_kunjungan, p.nama AS nama_pasien, p.nik, p.alergi_obat,
                   d.nama_lengkap AS nama_dokter, t.status_bayar
            FROM resep r
            JOIN kunjungan k ON k.id_kunjungan = r.id_kunjungan
            JOIN pasien p ON p.id_pasien = k.id_pasien
            JOIN users d ON d.id_user = k.id_dokter
            LEFT JOIN transaksi t ON t.id_kunjungan = k.id_kunjungan
            {where}
            ORDER BY r.tgl_resep DESC LIMIT 100
            """,
            params,
        )

    @staticmethod
    def find_for_copy(id_resep: int) -> dict | None:
        return query_one(
            """
            SELECT r.*, p.nama AS nama_pasien, p.nik, p.alergi_obat, d.nama_lengkap AS nama_dokter
            FROM resep r
            JOIN kunjungan k ON k.id_kunjungan = r.id_kunjungan
            JOIN pasien p ON p.id_pasien = k.id_pasien
            JOIN users d ON d.id_user = k.id_dokter
            WHERE r.id_resep=%s
            """,
            (id_resep,),
        )

    @staticmethod
    def ubah_status(id_resep: int, status_tebus: str) -> int:
        return execute("UPDATE resep SET status_tebus=%s WHERE id_resep=%s", (status_tebus, id_resep))
