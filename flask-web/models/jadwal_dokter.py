from config import execute, query_all


class JadwalDokter:
    """«entity» JadwalDokter"""

    VALID_DAYS = ("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")

    def __init__(self, id_jadwal=None, id_dokter=None, hari="", jam_mulai="", jam_selesai="", status_jadwal="aktif"):
        self.id_jadwal = id_jadwal
        self.id_dokter = id_dokter
        self.hari = hari
        self.jam_mulai = jam_mulai
        self.jam_selesai = jam_selesai
        self.status_jadwal = status_jadwal

    def is_aktif(self) -> bool:
        return self.status_jadwal == "aktif"

    @staticmethod
    def all(only_active: bool = False) -> list[dict]:
        where = "WHERE j.status_jadwal='aktif' AND u.status_aktif='aktif'" if only_active else ""
        return query_all(
            f"""
            SELECT j.*, u.nama_lengkap AS nama_dokter, u.spesialisasi
            FROM jadwal_dokter j
            JOIN users u ON u.id_user = j.id_dokter
            {where}
            ORDER BY FIELD(j.hari,'Senin','Selasa','Rabu','Kamis','Jumat','Sabtu','Minggu'), j.jam_mulai
            """
        )

    @staticmethod
    def create(id_dokter: int, hari: str, jam_mulai: str, jam_selesai: str, status_jadwal: str = "aktif") -> int:
        return execute(
            "INSERT INTO jadwal_dokter (id_dokter, hari, jam_mulai, jam_selesai, status_jadwal) VALUES (%s, %s, %s, %s, %s)",
            (id_dokter, hari, jam_mulai, jam_selesai, status_jadwal),
            return_last_id=True,
        )

    @staticmethod
    def ubah_jadwal(id_jadwal: int, id_dokter: int, hari: str, jam_mulai: str, jam_selesai: str, status_jadwal: str) -> int:
        return execute(
            "UPDATE jadwal_dokter SET id_dokter=%s, hari=%s, jam_mulai=%s, jam_selesai=%s, status_jadwal=%s WHERE id_jadwal=%s",
            (id_dokter, hari, jam_mulai, jam_selesai, status_jadwal, id_jadwal),
        )

    @staticmethod
    def delete(id_jadwal: int) -> int:
        return execute("DELETE FROM jadwal_dokter WHERE id_jadwal=%s", (id_jadwal,))
