from config import execute, query_all, query_one


class Obat:
    """«entity» Obat"""

    @staticmethod
    def fefo_summary() -> list[dict]:
        return query_all("SELECT * FROM v_stok_obat_fefo ORDER BY nama_obat")

    @staticmethod
    def all() -> list[dict]:
        return query_all("SELECT * FROM obat ORDER BY nama_obat")

    @staticmethod
    def find_by_id(id_obat: int) -> dict | None:
        return query_one("SELECT * FROM obat WHERE id_obat=%s", (id_obat,))

    @staticmethod
    def create(nama_obat: str, satuan: str, harga_jual: float, stok_minimal: int) -> int:
        return execute(
            "INSERT INTO obat (nama_obat, satuan, harga_jual, stok_minimal) VALUES (%s, %s, %s, %s)",
            (nama_obat, satuan, harga_jual, stok_minimal),
            return_last_id=True,
        )

    @staticmethod
    def update(id_obat: int, nama_obat: str, satuan: str, harga_jual: float, stok_minimal: int) -> int:
        return execute(
            "UPDATE obat SET nama_obat=%s, satuan=%s, harga_jual=%s, stok_minimal=%s WHERE id_obat=%s",
            (nama_obat, satuan, harga_jual, stok_minimal, id_obat),
        )

    @staticmethod
    def is_referenced(id_obat: int) -> bool:
        b = query_one("SELECT 1 AS c FROM batch_obat WHERE id_obat=%s LIMIT 1", (id_obat,))
        d = query_one("SELECT 1 AS c FROM detail_resep WHERE id_obat=%s LIMIT 1", (id_obat,))
        return bool(b or d)

    @staticmethod
    def delete(id_obat: int) -> int:
        return execute("DELETE FROM obat WHERE id_obat=%s", (id_obat,))
