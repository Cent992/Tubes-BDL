-- ============================================================================
-- Integrated Clinic & Pharmacy Information System (FEFO)
-- Klinik Pratama Sehat Bersama (Small-Scale Clinic)
-- Target DBMS: MySQL 8.0+ / MariaDB 10.6+
-- ============================================================================

CREATE DATABASE IF NOT EXISTS klinik_sehat_bersama
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE klinik_sehat_bersama;

-- ============================================================================
-- 1. MASTER & TRANSACTIONAL TABLES (10 Tables)
-- ============================================================================

-- 1.1 Staff Accounts (Strict Policy: 1 Account = 1 Single Role)
CREATE TABLE users (
    id_user       INT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(100) NOT NULL UNIQUE,
    nama_lengkap  VARCHAR(100) NOT NULL,
    role          VARCHAR(30)  NOT NULL,
    spesialisasi  VARCHAR(100) NULL,
    status_aktif  VARCHAR(20)  NOT NULL DEFAULT 'aktif',
    password      VARCHAR(255) NOT NULL,
    CONSTRAINT chk_users_role CHECK (
        role IN ('admin', 'pendaftaran', 'dokter', 'apoteker', 'kasir', 'pemilik')
    ),
    CONSTRAINT chk_users_status CHECK (
        status_aktif IN ('aktif', 'nonaktif')
    )
) ENGINE=InnoDB;

-- 1.2 Patients
CREATE TABLE pasien (
    id_pasien    INT AUTO_INCREMENT PRIMARY KEY,
    nik          VARCHAR(16)  NOT NULL UNIQUE,
    nama         VARCHAR(100) NOT NULL,
    tgl_lahir    DATE         NOT NULL,
    alamat       TEXT         NULL,
    no_telp      VARCHAR(20)  NULL,
    alergi_obat  TEXT         NULL
) ENGINE=InnoDB;

-- 1.3 Visits & Integrated Electronic Medical Records (EMR)
CREATE TABLE kunjungan (
    id_kunjungan  INT AUTO_INCREMENT PRIMARY KEY,
    id_pasien     INT         NOT NULL,
    id_dokter     INT         NOT NULL,
    tgl_kunjung   DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status        VARCHAR(20) NOT NULL DEFAULT 'menunggu',
    keluhan       TEXT        NULL,
    diagnosis     TEXT        NULL,
    tindakan      TEXT        NULL,
    CONSTRAINT fk_kunjungan_pasien FOREIGN KEY (id_pasien) REFERENCES pasien(id_pasien)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_kunjungan_dokter FOREIGN KEY (id_dokter) REFERENCES users(id_user)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_kunjungan_status CHECK (
        status IN ('menunggu', 'diperiksa', 'selesai', 'batal')
    )
) ENGINE=InnoDB;

CREATE INDEX idx_kunjungan_tgl_status ON kunjungan (tgl_kunjung, status);
CREATE INDEX idx_kunjungan_dokter_status ON kunjungan (id_dokter, status);

-- 1.4 E-Prescriptions (1:1 with Visit)
CREATE TABLE resep (
    id_resep      INT AUTO_INCREMENT PRIMARY KEY,
    id_kunjungan  INT         NOT NULL UNIQUE,
    tgl_resep     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status_tebus  VARCHAR(20) NOT NULL DEFAULT 'baru',
    CONSTRAINT fk_resep_kunjungan FOREIGN KEY (id_kunjungan) REFERENCES kunjungan(id_kunjungan)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_resep_status CHECK (
        status_tebus IN ('baru', 'diproses', 'selesai', 'tertunda')
    )
) ENGINE=InnoDB;

-- 1.5 Medicine Master Catalog
CREATE TABLE obat (
    id_obat       INT AUTO_INCREMENT PRIMARY KEY,
    nama_obat     VARCHAR(100)  NOT NULL,
    satuan        VARCHAR(30)   NOT NULL,
    harga_jual    DECIMAL(10,2) NOT NULL,
    stok_minimal  INT           NOT NULL DEFAULT 10,
    CONSTRAINT chk_obat_harga CHECK (harga_jual >= 0),
    CONSTRAINT chk_obat_stok_min CHECK (stok_minimal >= 0)
) ENGINE=InnoDB;

-- 1.6 Medicine Stock Batches (FEFO & Stock Opname)
CREATE TABLE batch_obat (
    id_batch       INT AUTO_INCREMENT PRIMARY KEY,
    id_obat        INT         NOT NULL,
    no_batch       VARCHAR(50) NOT NULL,
    tgl_expired    DATE        NOT NULL,
    stok_tersedia  INT         NOT NULL,
    CONSTRAINT fk_batch_obat FOREIGN KEY (id_obat) REFERENCES obat(id_obat)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT uq_obat_no_batch UNIQUE (id_obat, no_batch),
    CONSTRAINT chk_batch_stok CHECK (stok_tersedia >= 0)
) ENGINE=InnoDB;

CREATE INDEX idx_batch_fefo ON batch_obat (id_obat, tgl_expired, stok_tersedia);

-- 1.7 Prescription Details (Supports Full, Partial, and Outside Redemption)
CREATE TABLE detail_resep (
    id_detail      INT AUTO_INCREMENT PRIMARY KEY,
    id_resep       INT           NOT NULL,
    id_obat        INT           NOT NULL,
    id_batch       INT           NULL,
    jumlah_resep   INT           NOT NULL,
    jumlah_tebus   INT           NOT NULL DEFAULT 0,
    harga_satuan   DECIMAL(10,2) NOT NULL,
    aturan_pakai   VARCHAR(100)  NOT NULL,
    CONSTRAINT fk_detail_resep FOREIGN KEY (id_resep) REFERENCES resep(id_resep)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_detail_obat FOREIGN KEY (id_obat) REFERENCES obat(id_obat)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_detail_batch FOREIGN KEY (id_batch) REFERENCES batch_obat(id_batch)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_detail_jumlah_resep CHECK (jumlah_resep > 0),
    CONSTRAINT chk_detail_jumlah_tebus CHECK (jumlah_tebus >= 0 AND jumlah_tebus <= jumlah_resep),
    CONSTRAINT chk_detail_harga CHECK (harga_satuan >= 0)
) ENGINE=InnoDB;

-- 1.8 Integrated Billing Transactions (1:1 with Visit; id_user = Cashier)
CREATE TABLE transaksi (
    id_transaksi   INT AUTO_INCREMENT PRIMARY KEY,
    id_kunjungan   INT           NOT NULL UNIQUE,
    id_user        INT           NOT NULL,
    biaya_jasa     DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    total_obat     DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    total_bayar    DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    metode_bayar   VARCHAR(30)   NOT NULL,
    status_bayar   VARCHAR(20)   NOT NULL DEFAULT 'belum_lunas',
    tgl_transaksi  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_transaksi_kunjungan FOREIGN KEY (id_kunjungan) REFERENCES kunjungan(id_kunjungan)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT fk_transaksi_kasir FOREIGN KEY (id_user) REFERENCES users(id_user)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_transaksi_nilai CHECK (
        biaya_jasa >= 0 AND total_obat >= 0 AND total_bayar >= 0
    ),
    CONSTRAINT chk_transaksi_status CHECK (
        status_bayar IN ('belum_lunas', 'lunas')
    )
) ENGINE=InnoDB;

-- 1.9 Automatic Minimum Stock Alert Logs
CREATE TABLE log_peringatan (
    id_log            INT AUTO_INCREMENT PRIMARY KEY,
    id_obat           INT          NOT NULL,
    pesan_peringatan  VARCHAR(255) NOT NULL,
    tgl_log           DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_log_peringatan_obat FOREIGN KEY (id_obat) REFERENCES obat(id_obat)
        ON UPDATE CASCADE ON DELETE CASCADE
) ENGINE=InnoDB;

-- 1.10 Automatic Medical Record Diagnosis Audit Trail
CREATE TABLE log_audit_rm (
    id_audit        INT AUTO_INCREMENT PRIMARY KEY,
    id_kunjungan    INT      NOT NULL,
    diagnosis_lama  TEXT     NULL,
    diagnosis_baru  TEXT     NULL,
    id_user         INT      NOT NULL,
    tgl_ubah        DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_log_audit_kunjungan FOREIGN KEY (id_kunjungan) REFERENCES kunjungan(id_kunjungan)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_log_audit_user FOREIGN KEY (id_user) REFERENCES users(id_user)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB;

-- ============================================================================
-- 2. VIEWS, FUNCTIONS, STORED PROCEDURES & TRIGGERS
-- ============================================================================

DELIMITER //

-- 2.1 Patient Queue View (Pendaftaran & Dokter)
CREATE OR REPLACE VIEW v_antrean_pasien AS
SELECT
    k.id_kunjungan,
    DATE(k.tgl_kunjung) AS tanggal_kunjungan,
    TIME(k.tgl_kunjung) AS waktu_daftar,
    k.id_pasien,
    p.nik,
    p.nama AS nama_pasien,
    p.alergi_obat,
    u.id_user AS id_dokter,
    u.nama_lengkap AS nama_dokter,
    u.spesialisasi,
    k.status AS status_kunjungan
FROM kunjungan k
JOIN pasien p ON k.id_pasien = p.id_pasien
JOIN users u  ON k.id_dokter = u.id_user
ORDER BY k.tgl_kunjung ASC, k.id_kunjungan ASC;
//

-- 2.2 Active Unexpired Stock & FEFO Summary View (Dokter, Apoteker & Pemilik)
CREATE OR REPLACE VIEW v_stok_obat_fefo AS
SELECT
    o.id_obat,
    o.nama_obat,
    o.satuan,
    o.harga_jual,
    o.stok_minimal,
    COALESCE(SUM(CASE WHEN b.tgl_expired > CURDATE() THEN b.stok_tersedia ELSE 0 END), 0) AS total_stok_aktif,
    MIN(CASE WHEN b.tgl_expired > CURDATE() AND b.stok_tersedia > 0 THEN b.tgl_expired ELSE NULL END) AS tgl_expired_terdekat,
    CASE
        WHEN COALESCE(SUM(CASE WHEN b.tgl_expired > CURDATE() THEN b.stok_tersedia ELSE 0 END), 0) <= o.stok_minimal THEN 'MENIPIS'
        ELSE 'AMAN'
    END AS status_stok
FROM obat o
LEFT JOIN batch_obat b ON b.id_obat = o.id_obat
GROUP BY o.id_obat, o.nama_obat, o.satuan, o.harga_jual, o.stok_minimal;
//

-- 2.3 Financial Report View (Kasir & Pemilik - Read Only)
CREATE OR REPLACE VIEW v_laporan_keuangan AS
SELECT
    t.id_transaksi,
    t.tgl_transaksi,
    DATE(t.tgl_transaksi) AS tanggal,
    t.id_kunjungan,
    p.nama AS nama_pasien,
    u.nama_lengkap AS nama_kasir,
    t.biaya_jasa,
    t.total_obat,
    t.total_bayar,
    t.metode_bayar,
    t.status_bayar
FROM transaksi t
JOIN kunjungan k ON t.id_kunjungan = k.id_kunjungan
JOIN pasien p    ON k.id_pasien = p.id_pasien
JOIN users u     ON t.id_user = u.id_user
WHERE t.status_bayar = 'lunas'
ORDER BY t.tgl_transaksi DESC;
//

-- 2.4 Medical Record Audit Trail View (Pemilik - Read Only)
CREATE OR REPLACE VIEW v_laporan_audit_rm AS
SELECT
    a.id_audit,
    a.tgl_ubah,
    a.id_kunjungan,
    p.nik,
    p.nama AS nama_pasien,
    u.nama_lengkap AS dokter_pengubah,
    a.diagnosis_lama,
    a.diagnosis_baru
FROM log_audit_rm a
JOIN kunjungan k ON a.id_kunjungan = k.id_kunjungan
JOIN pasien p    ON k.id_pasien = p.id_pasien
JOIN users u     ON a.id_user = u.id_user
ORDER BY a.tgl_ubah DESC;
//

-- 2.5 Medical Certificate / Referral View (Dokter & Pendaftaran)
CREATE OR REPLACE VIEW v_surat_medis AS
SELECT
    k.id_kunjungan,
    k.tgl_kunjung,
    p.nik,
    p.nama AS nama_pasien,
    p.tgl_lahir,
    p.alamat,
    k.diagnosis,
    k.tindakan,
    u.nama_lengkap AS nama_dokter,
    u.spesialisasi
FROM kunjungan k
JOIN pasien p ON k.id_pasien = p.id_pasien
JOIN users u  ON k.id_dokter = u.id_user
WHERE k.status = 'selesai';
//

-- 2.2 Unified Billing Calculator Function
CREATE FUNCTION fn_hitung_total_tagihan(p_id_kunjungan INT)
RETURNS DECIMAL(10,2)
DETERMINISTIC
READS SQL DATA
BEGIN
    DECLARE v_biaya_jasa DECIMAL(10,2) DEFAULT 0.00;
    DECLARE v_total_obat DECIMAL(10,2) DEFAULT 0.00;

    SELECT COALESCE(biaya_jasa, 0.00)
    INTO v_biaya_jasa
    FROM transaksi
    WHERE id_kunjungan = p_id_kunjungan
    LIMIT 1;

    SELECT COALESCE(SUM(dr.jumlah_tebus * dr.harga_satuan), 0.00)
    INTO v_total_obat
    FROM resep r
    JOIN detail_resep dr ON dr.id_resep = r.id_resep
    WHERE r.id_kunjungan = p_id_kunjungan
      AND r.status_tebus <> 'tertunda'
      AND dr.id_batch IS NOT NULL
      AND dr.jumlah_tebus > 0;

    RETURN v_biaya_jasa + v_total_obat;
END;
//

-- 2.3 FEFO Stock Allocation Procedure (Filters Strictly Unexpired Batches: tgl_expired > CURDATE())
-- Supports full redemption (p_jumlah_tebus = p_jumlah_resep), partial redemption, or multi-batch split.
CREATE PROCEDURE sp_potong_stok_fefo(
    IN p_id_resep     INT,
    IN p_id_obat      INT,
    IN p_jumlah_resep INT,
    IN p_jumlah_tebus INT,
    IN p_aturan_pakai VARCHAR(100)
)
BEGIN
    DECLARE v_sisa_butuh      INT DEFAULT p_jumlah_tebus;
    DECLARE v_total_stok_aktif INT DEFAULT 0;
    DECLARE v_harga_satuan    DECIMAL(10,2) DEFAULT 0.00;
    DECLARE v_id_batch        INT;
    DECLARE v_stok_batch      INT;
    DECLARE v_jumlah_potong   INT;
    DECLARE v_selesai         INT DEFAULT 0;

    DECLARE cur_batch_fefo CURSOR FOR
        SELECT id_batch, stok_tersedia
        FROM batch_obat
        WHERE id_obat = p_id_obat
          AND stok_tersedia > 0
          AND tgl_expired > CURDATE()
        ORDER BY tgl_expired ASC, id_batch ASC;

    DECLARE CONTINUE HANDLER FOR NOT FOUND SET v_selesai = 1;

    IF p_jumlah_resep <= 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Prescribed quantity (jumlah_resep) must be greater than 0';
    END IF;

    IF p_jumlah_tebus < 0 OR p_jumlah_tebus > p_jumlah_resep THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Redeemed quantity (jumlah_tebus) must be between 0 and jumlah_resep';
    END IF;

    SELECT harga_jual
    INTO v_harga_satuan
    FROM obat
    WHERE id_obat = p_id_obat;

    -- Outside redemption (tebus luar / copy prescription only): no batch deduction
    IF p_jumlah_tebus = 0 THEN
        INSERT INTO detail_resep (id_resep, id_obat, id_batch, jumlah_resep, jumlah_tebus, harga_satuan, aturan_pakai)
        VALUES (p_id_resep, p_id_obat, NULL, p_jumlah_resep, 0, v_harga_satuan, p_aturan_pakai);
    ELSE
        SELECT COALESCE(SUM(stok_tersedia), 0)
        INTO v_total_stok_aktif
        FROM batch_obat
        WHERE id_obat = p_id_obat
          AND stok_tersedia > 0
          AND tgl_expired > CURDATE();

        IF v_total_stok_aktif < p_jumlah_tebus THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Active unexpired batch stock is insufficient for FEFO allocation';
        END IF;

        OPEN cur_batch_fefo;
        fefo_loop: LOOP
            FETCH cur_batch_fefo INTO v_id_batch, v_stok_batch;
            IF v_selesai = 1 OR v_sisa_butuh <= 0 THEN
                LEAVE fefo_loop;
            END IF;

            IF v_stok_batch >= v_sisa_butuh THEN
                SET v_jumlah_potong = v_sisa_butuh;
            ELSE
                SET v_jumlah_potong = v_stok_batch;
            END IF;

            UPDATE batch_obat
            SET stok_tersedia = stok_tersedia - v_jumlah_potong
            WHERE id_batch = v_id_batch;

            INSERT INTO detail_resep (id_resep, id_obat, id_batch, jumlah_resep, jumlah_tebus, harga_satuan, aturan_pakai)
            VALUES (p_id_resep, p_id_obat, v_id_batch, p_jumlah_resep, v_jumlah_potong, v_harga_satuan, p_aturan_pakai);

            SET v_sisa_butuh = v_sisa_butuh - v_jumlah_potong;
        END LOOP;
        CLOSE cur_batch_fefo;
    END IF;
END;
//

-- (sp_stock_opname versi 4 parameter didefinisikan di bagian revisi stock_opname)

-- 2.11 Unified Payment Procedure (Kasir - Prevents Double Payment)
CREATE PROCEDURE sp_proses_pembayaran(
    IN p_id_kunjungan INT,
    IN p_id_user      INT,
    IN p_biaya_jasa   DECIMAL(10,2),
    IN p_metode_bayar VARCHAR(30)
)
BEGIN
    DECLARE v_sudah_lunas INT DEFAULT 0;
    DECLARE v_total_obat  DECIMAL(10,2) DEFAULT 0.00;
    DECLARE v_total_bayar DECIMAL(10,2) DEFAULT 0.00;

    SELECT COUNT(*)
    INTO v_sudah_lunas
    FROM transaksi
    WHERE id_kunjungan = p_id_kunjungan
      AND status_bayar = 'lunas';

    IF v_sudah_lunas > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Visit already has a paid (lunas) transaction';
    END IF;

    SELECT COALESCE(SUM(dr.jumlah_tebus * dr.harga_satuan), 0.00)
    INTO v_total_obat
    FROM resep r
    JOIN detail_resep dr ON dr.id_resep = r.id_resep
    WHERE r.id_kunjungan = p_id_kunjungan
      AND r.status_tebus <> 'tertunda'
      AND dr.id_batch IS NOT NULL
      AND dr.jumlah_tebus > 0;

    SET v_total_bayar = p_biaya_jasa + v_total_obat;

    INSERT INTO transaksi (id_kunjungan, id_user, biaya_jasa, total_obat, total_bayar, metode_bayar, status_bayar, tgl_transaksi)
    VALUES (p_id_kunjungan, p_id_user, p_biaya_jasa, v_total_obat, v_total_bayar, p_metode_bayar, 'lunas', NOW())
    ON DUPLICATE KEY UPDATE
        id_user       = VALUES(id_user),
        biaya_jasa    = VALUES(biaya_jasa),
        total_obat    = VALUES(total_obat),
        total_bayar   = VALUES(total_bayar),
        metode_bayar  = VALUES(metode_bayar),
        status_bayar  = 'lunas',
        tgl_transaksi = NOW();
END;
//

-- 2.12 Trigger: Guard Against Duplicate Active Queue & Inactive Doctor (Pendaftaran)
CREATE TRIGGER trg_before_insert_kunjungan_cek_duplikat
BEFORE INSERT ON kunjungan
FOR EACH ROW
BEGIN
    DECLARE v_dokter_valid INT DEFAULT 0;
    DECLARE v_duplikat     INT DEFAULT 0;

    SELECT COUNT(*)
    INTO v_dokter_valid
    FROM users
    WHERE id_user = NEW.id_dokter
      AND role = 'dokter'
      AND status_aktif = 'aktif';

    IF v_dokter_valid = 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Selected doctor is invalid or inactive';
    END IF;

    SELECT COUNT(*)
    INTO v_duplikat
    FROM kunjungan
    WHERE id_pasien = NEW.id_pasien
      AND id_dokter = NEW.id_dokter
      AND DATE(tgl_kunjung) = DATE(NEW.tgl_kunjung)
      AND status IN ('menunggu', 'diperiksa');

    IF v_duplikat > 0 THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Patient already has an active queue for this doctor today';
    END IF;
END;
//

-- 2.13 Trigger: Allow Diagnosis Revision Only While Visit Status = 'diperiksa'
CREATE TRIGGER trg_before_update_kunjungan_revisi
BEFORE UPDATE ON kunjungan
FOR EACH ROW
BEGIN
    IF OLD.diagnosis IS NOT NULL AND NOT (NEW.diagnosis <=> OLD.diagnosis) THEN
        IF OLD.status <> 'diperiksa' THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Diagnosis revision is only allowed while visit status is diperiksa';
        END IF;
        IF TRIM(COALESCE(NEW.diagnosis, '')) = '' THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'New diagnosis cannot be empty';
        END IF;
    END IF;
END;
//

-- 2.14 Trigger: Automatic Allergy Check Before Inserting Prescription Detail
CREATE TRIGGER trg_before_insert_detail_resep_alergi
BEFORE INSERT ON detail_resep
FOR EACH ROW
BEGIN
    DECLARE v_alergi    TEXT;
    DECLARE v_nama_obat VARCHAR(100);

    SELECT p.alergi_obat
    INTO v_alergi
    FROM resep r
    JOIN kunjungan k ON k.id_kunjungan = r.id_kunjungan
    JOIN pasien p    ON p.id_pasien = k.id_pasien
    WHERE r.id_resep = NEW.id_resep;

    SELECT nama_obat INTO v_nama_obat FROM obat WHERE id_obat = NEW.id_obat;

    IF v_alergi IS NOT NULL
       AND TRIM(v_alergi) <> ''
       AND LOWER(TRIM(v_alergi)) <> 'tidak ada'
       AND (
           LOWER(v_nama_obat) LIKE CONCAT('%', LOWER(TRIM(v_alergi)), '%')
           OR LOWER(v_alergi) LIKE CONCAT('%', LOWER(SUBSTRING_INDEX(v_nama_obat, ' ', 1)), '%')
       ) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'Allergy warning: prescribed medicine matches patient allergy record';
    END IF;
END;
//

-- 2.15 Trigger: Require Paid (lunas) Transaction Before Completing Clinic Medicine Handover
CREATE TRIGGER trg_before_update_resep_cek_lunas
BEFORE UPDATE ON resep
FOR EACH ROW
BEGIN
    DECLARE v_ada_tebus_klinik INT DEFAULT 0;
    DECLARE v_sudah_lunas      INT DEFAULT 0;

    IF NEW.status_tebus = 'selesai' AND OLD.status_tebus <> 'selesai' THEN
        SELECT COUNT(*)
        INTO v_ada_tebus_klinik
        FROM detail_resep
        WHERE id_resep = NEW.id_resep
          AND jumlah_tebus > 0;

        IF v_ada_tebus_klinik > 0 THEN
            SELECT COUNT(*)
            INTO v_sudah_lunas
            FROM transaksi
            WHERE id_kunjungan = NEW.id_kunjungan
              AND status_bayar = 'lunas';

            IF v_sudah_lunas = 0 THEN
                SIGNAL SQLSTATE '45000'
                    SET MESSAGE_TEXT = 'Payment must be lunas at Cashier before medicine handover';
            END IF;
        END IF;
    END IF;
END;
//

-- 2.16 Trigger: Prevent Deactivating the Last Active Admin
CREATE TRIGGER trg_before_update_users_last_admin
BEFORE UPDATE ON users
FOR EACH ROW
BEGIN
    DECLARE v_sisa_admin INT DEFAULT 0;

    IF OLD.role = 'admin' AND OLD.status_aktif = 'aktif' AND NEW.status_aktif = 'nonaktif' THEN
        SELECT COUNT(*)
        INTO v_sisa_admin
        FROM users
        WHERE role = 'admin'
          AND status_aktif = 'aktif'
          AND id_user <> OLD.id_user;

        IF v_sisa_admin = 0 THEN
            SIGNAL SQLSTATE '45000'
                SET MESSAGE_TEXT = 'Cannot deactivate the last remaining active admin account';
        END IF;
    END IF;
END;
//

-- 2.17 Trigger: Minimum Stock Alert on Batch Reduction (FEFO or Stock Opname)
CREATE TRIGGER trg_after_update_batch_stok_minimum
AFTER UPDATE ON batch_obat
FOR EACH ROW
BEGIN
    DECLARE v_nama_obat    VARCHAR(100);
    DECLARE v_stok_minimal INT DEFAULT 0;
    DECLARE v_total_stok   INT DEFAULT 0;

    IF NEW.stok_tersedia < OLD.stok_tersedia THEN
        SELECT o.nama_obat, o.stok_minimal, COALESCE(SUM(b.stok_tersedia), 0)
        INTO v_nama_obat, v_stok_minimal, v_total_stok
        FROM obat o
        LEFT JOIN batch_obat b
            ON b.id_obat = o.id_obat
           AND b.tgl_expired > CURDATE()
        WHERE o.id_obat = NEW.id_obat
        GROUP BY o.id_obat, o.nama_obat, o.stok_minimal;

        IF v_total_stok <= v_stok_minimal THEN
            INSERT INTO log_peringatan (id_obat, pesan_peringatan, tgl_log)
            VALUES (
                NEW.id_obat,
                CONCAT(
                    'Low stock alert: ', v_nama_obat,
                    ' reached minimum threshold (available: ', v_total_stok,
                    ', minimum: ', v_stok_minimal, ')'
                ),
                NOW()
            );
        END IF;
    END IF;
END;
//

-- 2.5 Trigger: Medical Record Diagnosis Revision Audit Trail
CREATE TRIGGER trg_after_update_kunjungan_diagnosis
AFTER UPDATE ON kunjungan
FOR EACH ROW
BEGIN
    IF OLD.diagnosis IS NOT NULL AND NOT (NEW.diagnosis <=> OLD.diagnosis) THEN
        INSERT INTO log_audit_rm (
            id_kunjungan,
            diagnosis_lama,
            diagnosis_baru,
            id_user,
            tgl_ubah
        )
        VALUES (
            OLD.id_kunjungan,
            OLD.diagnosis,
            NEW.diagnosis,
            COALESCE(@current_user_id, NEW.id_dokter),
            NOW()
        );
    END IF;
END;
//

DELIMITER ;

-- ============================================================================
-- 3. INITIAL SEED DATA
-- ============================================================================

INSERT INTO users (username, nama_lengkap, role, spesialisasi, status_aktif, password) VALUES
('admin_klinik',   'Admin Klinik',        'admin',       NULL,          'aktif', '$2y$12$HI7wwBjqdngGF.djIOdZeuO8788MU/5h0.H5YC/Hx8OjspbPRnDdO'),
('pendaftaran1',   'Staf Pendaftaran 1',  'pendaftaran', NULL,          'aktif', '$2y$12$HI7wwBjqdngGF.djIOdZeuO8788MU/5h0.H5YC/Hx8OjspbPRnDdO'),
('dr_andi',        'dr. Andi Wijaya',     'dokter',      'Dokter Umum', 'aktif', '$2y$12$HI7wwBjqdngGF.djIOdZeuO8788MU/5h0.H5YC/Hx8OjspbPRnDdO'),
('apoteker1',      'Rina Apt., S.Farm',   'apoteker',    NULL,          'aktif', '$2y$12$HI7wwBjqdngGF.djIOdZeuO8788MU/5h0.H5YC/Hx8OjspbPRnDdO'),
('kasir1',         'Dewi Kasir',          'kasir',       NULL,          'aktif', '$2y$12$HI7wwBjqdngGF.djIOdZeuO8788MU/5h0.H5YC/Hx8OjspbPRnDdO'),
('pemilik_klinik', 'Pemilik Klinik',      'pemilik',     NULL,          'aktif', '$2y$12$HI7wwBjqdngGF.djIOdZeuO8788MU/5h0.H5YC/Hx8OjspbPRnDdO');

INSERT INTO obat (nama_obat, satuan, harga_jual, stok_minimal) VALUES
('Paracetamol 500mg', 'tablet',  2000.00, 30),
('Amoxicillin 500mg', 'kapsul',  4500.00, 25),
('OBH Combi 100ml',   'botol',  18000.00, 15),
('Cetirizine 10mg',   'tablet',  3500.00, 20);

INSERT INTO batch_obat (id_obat, no_batch, tgl_expired, stok_tersedia) VALUES
(1, 'PCT-2026-01', '2027-02-10', 25),
(1, 'PCT-2026-02', '2027-09-15', 60),
(2, 'AMX-2026-01', '2027-04-05', 40),
(3, 'OBH-2026-01', '2027-01-25', 18),
(4, 'CTZ-2026-01', '2027-08-30', 35);

INSERT INTO pasien (nik, nama, tgl_lahir, alamat, no_telp, alergi_obat) VALUES
('3273011504960001', 'Ahmad Fauzi',    '1996-04-15', 'Jl. Melati No. 12, Bandung', '081234567890', 'Tidak ada'),
('3273012208910002', 'Maya Anggraini', '1991-08-22', 'Jl. Kenanga No. 5, Bandung', '081298765432', 'Amoxicillin'),
('3273010311000003', 'Rizky Pratama',  '2000-11-03', 'Jl. Mawar No. 8, Bandung',   '081345678901', NULL);


-- === REVISI STOCK_OPNAME & JADWAL_DOKTER ===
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

-- Seed Dokter Gigi Dr. Vera & jadwal dokter
INSERT INTO users (username, nama_lengkap, role, spesialisasi, status_aktif, password)
SELECT 'dr_vera', 'Dr. Vera', 'dokter', 'Dokter Gigi', 'aktif', '$2y$12$HI7wwBjqdngGF.djIOdZeuO8788MU/5h0.H5YC/Hx8OjspbPRnDdO'
WHERE NOT EXISTS (SELECT 1 FROM users WHERE username = 'dr_vera');

SET @id_andi = (SELECT id_user FROM users WHERE username = 'dr_andi' LIMIT 1);
SET @id_vera = (SELECT id_user FROM users WHERE username = 'dr_vera' LIMIT 1);
SET @id_kasir = (SELECT id_user FROM users WHERE username = 'kasir1' LIMIT 1);
SET @id_apoteker = (SELECT id_user FROM users WHERE username = 'apoteker1' LIMIT 1);
SET @id_admin = (SELECT id_user FROM users WHERE username = 'admin_klinik' LIMIT 1);

INSERT INTO jadwal_dokter (id_dokter, hari, jam_mulai, jam_selesai, status_jadwal)
VALUES
(@id_andi, 'Senin',  '08:00:00', '14:00:00', 'aktif'),
(@id_andi, 'Rabu',   '08:00:00', '14:00:00', 'aktif'),
(@id_andi, 'Jumat',  '09:00:00', '15:00:00', 'aktif'),
(@id_vera, 'Selasa', '09:00:00', '15:00:00', 'aktif'),
(@id_vera, 'Kamis',  '09:00:00', '15:00:00', 'aktif'),
(@id_vera, 'Sabtu',  '08:00:00', '13:00:00', 'aktif');

-- Tambahan pasien dummy
INSERT INTO pasien (nik, nama, tgl_lahir, alamat, no_telp, alergi_obat) VALUES
('3273011205940005', 'Siti Rahmawati', '1994-05-12', 'Jl. Anggrek No. 21, Bandung', '+628122334455', 'Tidak ada'),
('3273010809880006', 'Dedi Kurniawan', '1988-09-08', 'Jl. Cempaka No. 14, Bandung', '+628133445566', 'Tidak ada');

SET @p_siti = (SELECT id_pasien FROM pasien WHERE nik = '3273011205940005' LIMIT 1);
SET @p_dedi = (SELECT id_pasien FROM pasien WHERE nik = '3273010809880006' LIMIT 1);

-- Data dummy kunjungan selesai + revisi diagnosis (log_audit_rm) + transaksi lunas
INSERT INTO kunjungan (id_pasien, id_dokter, tgl_kunjung, status, keluhan, diagnosis, tindakan)
VALUES (1, @id_andi, '2026-12-28 09:15:00', 'diperiksa', 'Demam, batuk kering, tenggorokan gatal 3 hari', 'Faringitis Akut', 'Pemeriksaan fisik & terapi oral');
SET @k_a = LAST_INSERT_ID();
SET @current_user_id = @id_andi;
UPDATE kunjungan SET diagnosis = 'Faringitis Akut disertai Rhinitis Alergi' WHERE id_kunjungan = @k_a;
UPDATE kunjungan SET status = 'selesai' WHERE id_kunjungan = @k_a;
INSERT INTO resep (id_kunjungan, tgl_resep, status_tebus) VALUES (@k_a, '2026-12-28 09:30:00', 'diproses');
SET @r_a = LAST_INSERT_ID();
INSERT INTO detail_resep (id_resep, id_obat, id_batch, jumlah_resep, jumlah_tebus, harga_satuan, aturan_pakai)
VALUES (@r_a, 1, 2, 10, 10, 2000.00, '3x1 Sesudah Makan'), (@r_a, 4, 5, 5, 5, 3500.00, '1x1 Malam Hari');
INSERT INTO transaksi (id_kunjungan, id_user, biaya_jasa, total_obat, total_bayar, metode_bayar, status_bayar, tgl_transaksi)
VALUES (@k_a, @id_kasir, 60000.00, 37500.00, 97500.00, 'QRIS', 'lunas', '2026-12-28 09:45:00');
UPDATE resep SET status_tebus = 'selesai' WHERE id_resep = @r_a;

INSERT INTO kunjungan (id_pasien, id_dokter, tgl_kunjung, status, keluhan, diagnosis, tindakan)
VALUES (@p_siti, @id_vera, '2026-12-29 10:30:00', 'diperiksa', 'Gigi geraham kanan ngilu saat minum dingin', 'Karies Dentis Ringan', 'Tambal gigi komposit & edukasi kebersihan mulut');
SET @k_b = LAST_INSERT_ID();
SET @current_user_id = @id_vera;
UPDATE kunjungan SET diagnosis = 'Pulpitis Reversibel Gigi Geraham Kanan' WHERE id_kunjungan = @k_b;
UPDATE kunjungan SET status = 'selesai' WHERE id_kunjungan = @k_b;
INSERT INTO resep (id_kunjungan, tgl_resep, status_tebus) VALUES (@k_b, '2026-12-29 10:50:00', 'diproses');
SET @r_b = LAST_INSERT_ID();
INSERT INTO detail_resep (id_resep, id_obat, id_batch, jumlah_resep, jumlah_tebus, harga_satuan, aturan_pakai)
VALUES (@r_b, 1, 2, 10, 10, 2000.00, '3x1 Bila Nyeri'), (@r_b, 2, 3, 10, 10, 4500.00, '3x1 Habiskan');
INSERT INTO transaksi (id_kunjungan, id_user, biaya_jasa, total_obat, total_bayar, metode_bayar, status_bayar, tgl_transaksi)
VALUES (@k_b, @id_kasir, 120000.00, 65000.00, 185000.00, 'DEBIT', 'lunas', '2026-12-29 11:05:00');
UPDATE resep SET status_tebus = 'selesai' WHERE id_resep = @r_b;

INSERT INTO kunjungan (id_pasien, id_dokter, tgl_kunjung, status, keluhan, diagnosis, tindakan)
VALUES (@p_dedi, @id_vera, '2026-12-30 13:30:00', 'selesai', 'Gusi sering berdarah saat sikat gigi', 'Gingivitis Kronis', 'Scaling rahang atas & bawah');
SET @k_c = LAST_INSERT_ID();
INSERT INTO resep (id_kunjungan, tgl_resep, status_tebus) VALUES (@k_c, '2026-12-30 14:00:00', 'diproses');
SET @r_c = LAST_INSERT_ID();
INSERT INTO detail_resep (id_resep, id_obat, id_batch, jumlah_resep, jumlah_tebus, harga_satuan, aturan_pakai)
VALUES (@r_c, 1, 2, 6, 6, 2000.00, '3x1 Sesudah Makan');
INSERT INTO transaksi (id_kunjungan, id_user, biaya_jasa, total_obat, total_bayar, metode_bayar, status_bayar, tgl_transaksi)
VALUES (@k_c, @id_kasir, 150000.00, 12000.00, 162000.00, 'TRANSFER', 'lunas', '2026-12-30 14:15:00');
UPDATE resep SET status_tebus = 'selesai' WHERE id_resep = @r_c;

INSERT INTO kunjungan (id_pasien, id_dokter, tgl_kunjung, status, keluhan, diagnosis, tindakan)
VALUES (2, @id_andi, '2026-12-31 10:00:00', 'selesai', 'Batuk berdahak dan pegal-pegal 2 hari', 'Bronkitis Akut Ringan', 'Nebulisasi & terapi simtomatik');
SET @k_d = LAST_INSERT_ID();
INSERT INTO resep (id_kunjungan, tgl_resep, status_tebus) VALUES (@k_d, '2026-12-31 10:20:00', 'diproses');
SET @r_d = LAST_INSERT_ID();
INSERT INTO detail_resep (id_resep, id_obat, id_batch, jumlah_resep, jumlah_tebus, harga_satuan, aturan_pakai)
VALUES (@r_d, 3, 4, 1, 1, 18000.00, '3x1 Sendok Takar'), (@r_d, 1, 2, 10, 10, 2000.00, '3x1 Sesudah Makan');
INSERT INTO transaksi (id_kunjungan, id_user, biaya_jasa, total_obat, total_bayar, metode_bayar, status_bayar, tgl_transaksi)
VALUES (@k_d, @id_kasir, 75000.00, 38000.00, 113000.00, 'TUNAI', 'lunas', '2026-12-31 10:35:00');
UPDATE resep SET status_tebus = 'selesai' WHERE id_resep = @r_d;

INSERT INTO kunjungan (id_pasien, id_dokter, tgl_kunjung, status, keluhan, diagnosis, tindakan)
VALUES (3, @id_vera, '2027-01-01 09:00:00', 'selesai', 'Kontrol tambalan gigi & pembersihan plak', 'Kontrol Pasca Restorasi Gigi', 'Polishing & fluoridasi topikal');
SET @k_e = LAST_INSERT_ID();
INSERT INTO transaksi (id_kunjungan, id_user, biaya_jasa, total_obat, total_bayar, metode_bayar, status_bayar, tgl_transaksi)
VALUES (@k_e, @id_kasir, 110000.00, 0.00, 110000.00, 'QRIS', 'lunas', '2027-01-01 09:30:00');

-- Data dummy tagihan belum lunas untuk Kasir + antrean aktif Dr. Vera
INSERT INTO kunjungan (id_pasien, id_dokter, tgl_kunjung, status, keluhan, diagnosis, tindakan)
VALUES (@p_siti, @id_andi, '2027-01-01 11:15:00', 'selesai', 'Pusing berputar dan demam ringan', 'Vertigo Perifer Ringan', 'Observasi & terapi oral');
SET @k_u1 = LAST_INSERT_ID();
INSERT INTO resep (id_kunjungan, tgl_resep, status_tebus) VALUES (@k_u1, '2027-01-01 11:30:00', 'diproses');
SET @r_u1 = LAST_INSERT_ID();
INSERT INTO detail_resep (id_resep, id_obat, id_batch, jumlah_resep, jumlah_tebus, harga_satuan, aturan_pakai)
VALUES (@r_u1, 1, 2, 10, 10, 2000.00, '3x1 Sesudah Makan'), (@r_u1, 4, 5, 4, 4, 3500.00, '1x1 Malam Hari');

INSERT INTO kunjungan (id_pasien, id_dokter, tgl_kunjung, status, keluhan, diagnosis, tindakan)
VALUES (1, @id_vera, '2027-01-01 13:00:00', 'selesai', 'Nyeri gigi bungsu kanan bawah', 'Perikoronitis Ringan', 'Irigasi antiseptik & medikasi');
SET @k_u2 = LAST_INSERT_ID();
INSERT INTO resep (id_kunjungan, tgl_resep, status_tebus) VALUES (@k_u2, '2027-01-01 13:20:00', 'diproses');
SET @r_u2 = LAST_INSERT_ID();
INSERT INTO detail_resep (id_resep, id_obat, id_batch, jumlah_resep, jumlah_tebus, harga_satuan, aturan_pakai)
VALUES (@r_u2, 2, 3, 10, 10, 4500.00, '3x1 Habiskan'), (@r_u2, 1, 2, 10, 10, 2000.00, '3x1 Bila Nyeri');

INSERT INTO kunjungan (id_pasien, id_dokter, tgl_kunjung, status, keluhan)
VALUES (@p_dedi, @id_vera, '2027-01-01 14:30:00', 'menunggu', 'Gigi depan berlubang kecil ingin konsultasi tambal');

-- Data dummy Stock Opname (4 parameter)
CALL sp_stock_opname(1, @id_apoteker, 2, 'rusak');
CALL sp_stock_opname(4, @id_admin, 1, 'selisih hitung');

