from config import call_proc, query_all


class StockOpname:
    """«entity» StockOpname"""

    @staticmethod
    def catat_opname(id_batch: int, id_user: int, jumlah_kurang: int, alasan: str):
        return call_proc("sp_stock_opname", (id_batch, id_user, jumlah_kurang, alasan))

    @staticmethod
    def history(limit: int = 100) -> list[dict]:
        return query_all(
            """
            SELECT s.*, b.no_batch, o.nama_obat, u.nama_lengkap AS nama_petugas
            FROM stock_opname s
            JOIN batch_obat b ON b.id_batch = s.id_batch
            JOIN obat o ON o.id_obat = b.id_obat
            LEFT JOIN users u ON u.id_user = s.id_user
            ORDER BY s.id_opname DESC
            LIMIT %s
            """,
            (limit,),
        )
