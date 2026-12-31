from datetime import date, timedelta
from config import db_transaction, execute, query_all, query_one


class Kunjungan:
    """«entity» Kunjungan"""

    @staticmethod
    def list_queue(status_filter: str = "all") -> list[dict]:
        if status_filter != "all":
            return query_all(
                "SELECT * FROM v_antrean_pasien WHERE status_kunjungan=%s ORDER BY id_kunjungan DESC LIMIT 150",
                (status_filter,),
            )
        return query_all("SELECT * FROM v_antrean_pasien ORDER BY id_kunjungan DESC LIMIT 150")

    @staticmethod
    def create(id_pasien: int, id_dokter: int, keluhan: str) -> int:
        return execute(
            "INSERT INTO kunjungan (id_pasien, id_dokter, tgl_kunjung, status, keluhan) VALUES (%s, %s, NOW(), 'menunggu', %s)",
            (id_pasien, id_dokter, keluhan),
            return_last_id=True,
        )

    @staticmethod
    def ubah_status(id_kunjungan: int, status: str) -> int:
        return execute("UPDATE kunjungan SET status=%s WHERE id_kunjungan=%s", (status, id_kunjungan))

    @staticmethod
    def find_by_id(id_kunjungan: int) -> dict | None:
        return query_one("SELECT * FROM kunjungan WHERE id_kunjungan=%s", (id_kunjungan,))

    @staticmethod
    def doctor_active_queue(id_dokter: int) -> list[dict]:
        return query_all(
            """
            SELECT k.*, p.nama AS nama_pasien, p.nik, p.alergi_obat, r.id_resep, r.status_tebus
            FROM kunjungan k
            JOIN pasien p ON p.id_pasien = k.id_pasien
            LEFT JOIN resep r ON r.id_kunjungan = k.id_kunjungan
            WHERE k.id_dokter=%s AND k.status IN ('menunggu', 'diperiksa')
            ORDER BY k.tgl_kunjung ASC
            """,
            (id_dokter,),
        )

    @staticmethod
    def doctor_completed(id_dokter: int, date_range: str = "all", q: str = "") -> list[dict]:
        where = ["k.id_dokter=%s", "k.status='selesai'"]
        params = [id_dokter]
        if date_range == "today":
            where.append("DATE(k.tgl_kunjung) = CURDATE()")
        elif date_range == "7d":
            where.append("k.tgl_kunjung >= %s")
            params.append((date.today() - timedelta(days=7)).isoformat())
        elif date_range == "30d":
            where.append("k.tgl_kunjung >= %s")
            params.append((date.today() - timedelta(days=30)).isoformat())
        if q:
            like = f"%{q}%"
            where.append("(p.nama LIKE %s OR p.nik LIKE %s OR k.diagnosis LIKE %s)")
            params.extend([like, like, like])
        return query_all(
            f"""
            SELECT k.*, p.nama AS nama_pasien, p.nik
            FROM kunjungan k
            JOIN pasien p ON p.id_pasien = k.id_pasien
            WHERE {' AND '.join(where)}
            ORDER BY k.tgl_kunjung DESC LIMIT 150
            """,
            tuple(params),
        )

    @staticmethod
    def save_emr(id_kunjungan: int, id_dokter: int, keluhan: str, diagnosis: str, tindakan: str, status: str) -> None:
        with db_transaction() as cur:
            cur.execute("SET @current_user_id = %s", (id_dokter,))
            cur.execute(
                "UPDATE kunjungan SET keluhan=%s, diagnosis=%s, tindakan=%s, status=%s WHERE id_kunjungan=%s AND id_dokter=%s",
                (keluhan, diagnosis, tindakan, status, id_kunjungan, id_dokter),
            )

    @staticmethod
    def revisi_diagnosis(id_kunjungan: int, id_dokter: int, diagnosis_baru: str) -> None:
        with db_transaction() as cur:
            cur.execute("SET @current_user_id = %s", (id_dokter,))
            cur.execute(
                "UPDATE kunjungan SET diagnosis=%s WHERE id_kunjungan=%s AND id_dokter=%s",
                (diagnosis_baru, id_kunjungan, id_dokter),
            )

    @staticmethod
    def medical_letter(id_kunjungan: int) -> dict | None:
        return query_one("SELECT * FROM v_surat_medis WHERE id_kunjungan=%s", (id_kunjungan,))

    @staticmethod
    def patient_history(id_pasien: int) -> list[dict]:
        return query_all(
            """
            SELECT k.id_kunjungan, DATE_FORMAT(k.tgl_kunjung, '%%Y-%%m-%%d %%H:%%i') AS tgl_kunjung,
                   k.status, k.keluhan, k.diagnosis, k.tindakan, u.nama_lengkap AS nama_dokter
            FROM kunjungan k
            JOIN users u ON u.id_user = k.id_dokter
            WHERE k.id_pasien=%s
            ORDER BY k.tgl_kunjung DESC LIMIT 30
            """,
            (id_pasien,),
        )
