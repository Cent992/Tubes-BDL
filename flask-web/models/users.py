import bcrypt
from config import execute, query_all, query_one


class Users:
    """«entity» Users"""

    def __init__(self, id_user=None, username="", nama_lengkap="", role="", spesialisasi=None, status_aktif="aktif", password=""):
        self.id_user = id_user
        self.username = username
        self.nama_lengkap = nama_lengkap
        self.role = role
        self.spesialisasi = spesialisasi
        self.status_aktif = status_aktif
        self.password = password

    def is_aktif(self) -> bool:
        return self.status_aktif == "aktif"

    def get_role(self) -> str:
        return self.role

    def verifikasi_password(self, plain_password: str) -> bool:
        if not self.password:
            return False
        normalized = self.password.replace("$2y$", "$2b$", 1) if self.password.startswith("$2y$") else self.password
        try:
            return bcrypt.checkpw(plain_password.encode("utf-8"), normalized.encode("utf-8"))
        except ValueError:
            return False

    @staticmethod
    def hash_password(plain_password: str) -> str:
        return bcrypt.hashpw(plain_password.encode("utf-8"), bcrypt.gensalt()).decode("utf-8")

    @classmethod
    def from_row(cls, row: dict | None):
        if not row:
            return None
        return cls(
            id_user=row.get("id_user"),
            username=row.get("username", ""),
            nama_lengkap=row.get("nama_lengkap", ""),
            role=row.get("role", ""),
            spesialisasi=row.get("spesialisasi"),
            status_aktif=row.get("status_aktif", "aktif"),
            password=row.get("password", ""),
        )

    @classmethod
    def find_by_id(cls, id_user: int):
        return cls.from_row(query_one("SELECT * FROM users WHERE id_user=%s", (id_user,)))

    @classmethod
    def find_by_username(cls, username: str):
        return cls.from_row(query_one("SELECT * FROM users WHERE username=%s", (username,)))

    @staticmethod
    def all() -> list[dict]:
        return query_all("SELECT id_user, username, nama_lengkap, role, spesialisasi, status_aktif FROM users ORDER BY id_user")

    @staticmethod
    def active_doctors() -> list[dict]:
        return query_all("SELECT id_user, nama_lengkap, spesialisasi FROM users WHERE role='dokter' AND status_aktif='aktif' ORDER BY nama_lengkap")

    @staticmethod
    def create(username: str, nama_lengkap: str, role: str, spesialisasi: str | None, plain_password: str) -> int:
        return execute(
            "INSERT INTO users (username, nama_lengkap, role, spesialisasi, status_aktif, password) VALUES (%s, %s, %s, %s, 'aktif', %s)",
            (username, nama_lengkap, role, spesialisasi, Users.hash_password(plain_password)),
            return_last_id=True,
        )

    @staticmethod
    def update(id_user: int, nama_lengkap: str, role: str, spesialisasi: str | None, plain_password: str = "") -> int:
        if plain_password:
            return execute(
                "UPDATE users SET nama_lengkap=%s, role=%s, spesialisasi=%s, password=%s WHERE id_user=%s",
                (nama_lengkap, role, spesialisasi, Users.hash_password(plain_password), id_user),
            )
        return execute(
            "UPDATE users SET nama_lengkap=%s, role=%s, spesialisasi=%s WHERE id_user=%s",
            (nama_lengkap, role, spesialisasi, id_user),
        )

    @staticmethod
    def set_status(id_user: int, status_aktif: str) -> int:
        return execute("UPDATE users SET status_aktif=%s WHERE id_user=%s", (status_aktif, id_user))
