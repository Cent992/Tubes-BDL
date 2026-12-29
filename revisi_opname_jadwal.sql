USE klinik_sehat_bersama;

CREATE TABLE IF NOT EXISTS stock_opname (
    id_opname INT AUTO_INCREMENT PRIMARY KEY,
    id_batch INT NOT NULL,
    id_user INT NULL,
    stok_lama INT NOT NULL,
    jumlah_kurang INT NOT NULL,
    stok_baru INT NOT NULL,
    alasan VARCHAR(100) NOT NULL,
    tgl_opname DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_opname_batch FOREIGN KEY (id_batch) REFERENCES batch_obat(id_batch) ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_opname_user FOREIGN KEY (id_user) REFERENCES users(id_user) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS jadwal_dokter (
    id_jadwal INT AUTO_INCREMENT PRIMARY KEY,
    id_dokter INT NOT NULL,
    hari ENUM('Senin','Selasa','Rabu','Kamis','Jumat','Sabtu','Minggu') NOT NULL,
    jam_mulai TIME NOT NULL,
    jam_selesai TIME NOT NULL,
    status_jadwal ENUM('aktif','nonaktif') NOT NULL DEFAULT 'aktif',
    CONSTRAINT fk_jadwal_dokter FOREIGN KEY (id_dokter) REFERENCES users(id_user) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB;

DROP PROCEDURE IF EXISTS sp_stock_opname;
DELIMITER //
CREATE PROCEDURE sp_stock_opname(
    IN p_id_batch INT,
    IN p_id_user INT,
    IN p_jumlah_kurang INT,
    IN p_alasan VARCHAR(100)
)
BEGIN
    DECLARE v_stok_lama INT;
    DECLARE v_stok_baru INT;

    IF p_jumlah_kurang <= 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Jumlah pengurangan stok opname harus lebih dari 0';
    END IF;

    IF p_alasan IS NULL OR TRIM(p_alasan) = '' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Alasan stock opname wajib diisi';
    END IF;

    SELECT stok_tersedia INTO v_stok_lama FROM batch_obat WHERE id_batch = p_id_batch FOR UPDATE;

    IF v_stok_lama IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Batch obat tidak ditemukan';
    END IF;

    IF p_jumlah_kurang > v_stok_lama THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Jumlah pengurangan melebihi stok tersedia';
    END IF;

    SET v_stok_baru = v_stok_lama - p_jumlah_kurang;

    UPDATE batch_obat
    SET stok_tersedia = v_stok_baru
    WHERE id_batch = p_id_batch;

    INSERT INTO stock_opname (id_batch, id_user, stok_lama, jumlah_kurang, stok_baru, alasan, tgl_opname)
    VALUES (p_id_batch, p_id_user, v_stok_lama, p_jumlah_kurang, v_stok_baru, p_alasan, NOW());
END //
DELIMITER ;

INSERT INTO jadwal_dokter (id_dokter, hari, jam_mulai, jam_selesai, status_jadwal)
SELECT id_user, 'Senin', '08:00:00', '14:00:00', 'aktif' FROM users WHERE role = 'dokter' AND NOT EXISTS (SELECT 1 FROM jadwal_dokter LIMIT 1)
UNION ALL
SELECT id_user, 'Rabu', '08:00:00', '14:00:00', 'aktif' FROM users WHERE role = 'dokter' AND NOT EXISTS (SELECT 1 FROM jadwal_dokter LIMIT 1)
UNION ALL
SELECT id_user, 'Jumat', '09:00:00', '15:00:00', 'aktif' FROM users WHERE role = 'dokter' AND NOT EXISTS (SELECT 1 FROM jadwal_dokter LIMIT 1);
