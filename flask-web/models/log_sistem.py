from abc import ABC, abstractmethod
from config import query_all


class LogSistem(ABC):
    """«entity» Abstract LogSistem"""

    def __init__(self, id_log=None, tgl_log=None):
        self.id_log = id_log
        self.tgl_log = tgl_log

    @abstractmethod
    def get_ringkasan(self) -> str:
        pass


class LogAuditRM(LogSistem):
    """«entity» LogAuditRM (inherits LogSistem)"""

    def __init__(self, id_log=None, tgl_log=None, diagnosis_lama="", diagnosis_baru=""):
        super().__init__(id_log, tgl_log)
        self.diagnosis_lama = diagnosis_lama
        self.diagnosis_baru = diagnosis_baru

    def get_ringkasan(self) -> str:
        return f"Revisi diagnosis: '{self.diagnosis_lama}' -> '{self.diagnosis_baru}'"

    @staticmethod
    def recent(limit: int = 100) -> list[dict]:
        return query_all("SELECT * FROM v_laporan_audit_rm LIMIT %s", (limit,))


class LogPeringatan(LogSistem):
    """«entity» LogPeringatan (inherits LogSistem)"""

    def __init__(self, id_log=None, tgl_log=None, pesan_peringatan=""):
        super().__init__(id_log, tgl_log)
        self.pesan_peringatan = pesan_peringatan

    def get_ringkasan(self) -> str:
        return self.pesan_peringatan

    @staticmethod
    def recent(limit: int = 100) -> list[dict]:
        return query_all(
            """
            SELECT l.*, o.nama_obat
            FROM log_peringatan l
            LEFT JOIN obat o ON o.id_obat = l.id_obat
            ORDER BY l.tgl_log DESC LIMIT %s
            """,
            (limit,),
        )
