from config import execute, query_all, query_one


class BatchObat:
    """«entity» BatchObat"""

    @staticmethod
    def all_with_obat() -> list[dict]:
        return query_all(
            """
            SELECT b.*, o.nama_obat, o.satuan
            FROM batch_obat b
            JOIN obat o ON o.id_obat = b.id_obat
            ORDER BY b.tgl_expired ASC
            """
        )

    @staticmethod
    def exists(id_obat: int, no_batch: str) -> bool:
        return bool(query_one("SELECT 1 AS c FROM batch_obat WHERE id_obat=%s AND no_batch=%s", (id_obat, no_batch)))

    @staticmethod
    def create(id_obat: int, no_batch: str, tgl_expired: str, stok_tersedia: int) -> int:
        return execute(
            "INSERT INTO batch_obat (id_obat, no_batch, tgl_expired, stok_tersedia) VALUES (%s, %s, %s, %s)",
            (id_obat, no_batch, tgl_expired, stok_tersedia),
            return_last_id=True,
        )
