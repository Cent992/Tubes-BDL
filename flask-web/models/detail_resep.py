from config import query_all


class DetailResep:
    """«entity» DetailResep"""

    @staticmethod
    def by_resep(id_resep: int) -> list[dict]:
        return query_all(
            """
            SELECT dr.*, o.nama_obat, o.satuan, b.no_batch
            FROM detail_resep dr
            JOIN obat o ON o.id_obat = dr.id_obat
            LEFT JOIN batch_obat b ON b.id_batch = dr.id_batch
            WHERE dr.id_resep=%s
            ORDER BY dr.id_detail
            """,
            (id_resep,),
        )

    @staticmethod
    def hitung_subtotal(jumlah_tebus: int, harga_satuan: float) -> float:
        return float(jumlah_tebus or 0) * float(harga_satuan or 0)

    @staticmethod
    def get_sisa_tebus(jumlah_resep: int, jumlah_tebus: int) -> int:
        return max(0, int(jumlah_resep or 0) - int(jumlah_tebus or 0))
