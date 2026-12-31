from config import execute, query_all, query_one


class Pasien:
    """«entity» Pasien"""

    def __init__(self, id_pasien=None, nik="", nama="", tgl_lahir="", alamat="", no_telp="", alergi_obat="Tidak ada"):
        self.id_pasien = id_pasien
        self.nik = nik
        self.nama = nama
        self.tgl_lahir = tgl_lahir
        self.alamat = alamat
        self.no_telp = no_telp
        self.alergi_obat = alergi_obat

    def has_alergi(self, nama_obat: str) -> bool:
        alergi = (self.alergi_obat or "").strip().lower()
        if not alergi or alergi in ("tidak ada", "-", "none"):
            return False
        tokens = [tok.strip() for tok in alergi.replace(";", ",").split(",") if len(tok.strip()) >= 3]
        return any(tok in (nama_obat or "").lower() for tok in tokens)

    @staticmethod
    def search(q: str = "") -> list[dict]:
        if q:
            like = f"%{q}%"
            return query_all(
                "SELECT * FROM pasien WHERE nik LIKE %s OR nama LIKE %s OR no_telp LIKE %s ORDER BY nama LIMIT 100",
                (like, like, like),
            )
        return query_all("SELECT * FROM pasien ORDER BY nama LIMIT 100")

    @staticmethod
    def find_by_id(id_pasien: int) -> dict | None:
        return query_one("SELECT * FROM pasien WHERE id_pasien=%s", (id_pasien,))

    @staticmethod
    def create(nik: str, nama: str, tgl_lahir: str, alamat: str, no_telp: str, alergi_obat: str) -> int:
        return execute(
            "INSERT INTO pasien (nik, nama, tgl_lahir, alamat, no_telp, alergi_obat) VALUES (%s, %s, %s, %s, %s, %s)",
            (nik, nama, tgl_lahir, alamat, no_telp, alergi_obat),
            return_last_id=True,
        )

    @staticmethod
    def update_profil(id_pasien: int, nik: str, nama: str, tgl_lahir: str, alamat: str, no_telp: str, alergi_obat: str) -> int:
        return execute(
            "UPDATE pasien SET nik=%s, nama=%s, tgl_lahir=%s, alamat=%s, no_telp=%s, alergi_obat=%s WHERE id_pasien=%s",
            (nik, nama, tgl_lahir, alamat, no_telp, alergi_obat, id_pasien),
        )
