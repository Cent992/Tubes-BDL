-- ============================================================================
-- TEST SCRIPT FOR ALL 5 VIEWS & 7 TRIGGERS (MySQL Workbench)
-- Database: klinik_sehat_bersama
-- Run each section step-by-step (select block -> click lightning bolt icon).
-- ============================================================================

USE klinik_sehat_bersama;

-- ============================================================================
-- PART A: TEST ALL 5 VIEWS
-- ============================================================================

-- View 1: Patient Waiting Queue
SELECT * FROM v_antrean_pasien;

-- View 2: Active Unexpired Stock & FEFO Summary (shows AMAN / MENIPIS)
SELECT * FROM v_stok_obat_fefo;

-- View 3: Financial Report (Lunas Transactions Only)
SELECT * FROM v_laporan_keuangan;

-- View 4: Medical Record Diagnosis Audit Trail
SELECT * FROM v_laporan_audit_rm;

-- View 5: Printable Medical Certificates / Referrals (status = 'selesai' only)
SELECT * FROM v_surat_medis;


-- ============================================================================
-- PART B: TEST ALL 7 TRIGGERS (Step-by-step)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- TRIGGER 1: trg_before_insert_kunjungan_cek_duplikat
-- ----------------------------------------------------------------------------
-- 1a. Create a new active visit for Ahmad Fauzi (id_pasien=1) with dr. Andi (id_dokter=3) -> SHOULD SUCCEED
INSERT INTO kunjungan (id_pasien, id_dokter, tgl_kunjung, status, keluhan)
VALUES (1, 3, NOW(), 'menunggu', 'Demam dan pusing');

SET @visit_id = LAST_INSERT_ID();
SELECT * FROM v_antrean_pasien WHERE id_kunjungan = @visit_id;

-- 1b. Try inserting a DUPLICATE active visit for same patient + doctor today -> SHOULD FAIL (Error 1644)
-- Expected error: "Patient already has an active queue for this doctor today"
INSERT INTO kunjungan (id_pasien, id_dokter, tgl_kunjung, status, keluhan)
VALUES (1, 3, NOW(), 'menunggu', 'Salah klik daftar dua kali');


-- ----------------------------------------------------------------------------
-- TRIGGER 2 & 3: trg_before_update_kunjungan_revisi & trg_after_update_kunjungan_diagnosis
-- ----------------------------------------------------------------------------
-- 2a. Doctor starts examination (status = 'diperiksa') and writes initial diagnosis -> SHOULD SUCCEED
SET @current_user_id = 3;
UPDATE kunjungan
SET status = 'diperiksa', diagnosis = 'Suspek Demam Viral', tindakan = 'Observasi'
WHERE id_kunjungan = @visit_id;

-- 2b. Doctor revises diagnosis while still 'diperiksa' -> SHOULD SUCCEED & auto-log to log_audit_rm!
UPDATE kunjungan
SET diagnosis = 'ISPA Ringan Non-Bakterial'
WHERE id_kunjungan = @visit_id;

-- Verify Trigger 3 auto-logged the revision (check both table and view):
SELECT * FROM v_laporan_audit_rm WHERE id_kunjungan = @visit_id;


-- ----------------------------------------------------------------------------
-- TRIGGER 4: trg_before_insert_detail_resep_alergi
-- ----------------------------------------------------------------------------
-- Maya Anggraini (id_pasien = 2) is allergic to 'Amoxicillin'.
-- Create a visit & E-Resep for Maya (or use her existing visit) and try prescribing Amoxicillin (id_obat = 2):
INSERT INTO kunjungan (id_pasien, id_dokter, tgl_kunjung, status, keluhan)
VALUES (2, 3, NOW(), 'diperiksa', 'Radang tenggorokan');
SET @maya_visit = LAST_INSERT_ID();

INSERT INTO resep (id_kunjungan, tgl_resep, status_tebus)
VALUES (@maya_visit, NOW(), 'baru');
SET @maya_resep = LAST_INSERT_ID();

-- Try inserting Amoxicillin 500mg (id_obat = 2) for Maya -> SHOULD FAIL (Error 1644)
-- Expected error: "Allergy warning: prescribed medicine matches patient allergy record"
INSERT INTO detail_resep (id_resep, id_obat, id_batch, jumlah_resep, jumlah_tebus, harga_satuan, aturan_pakai)
VALUES (@maya_resep, 2, NULL, 10, 0, 4500.00, '3x1 sesudah makan');


-- ----------------------------------------------------------------------------
-- TRIGGER 5: trg_after_update_batch_stok_minimum (via FEFO or Stock Opname)
-- ----------------------------------------------------------------------------
-- OBH Combi (id_obat = 3, stok_minimal = 15) starts with 18 bottles in batch id_batch = 4.
-- Reducing by 5 via Stock Opname drops it to 13 (<= 15) -> SHOULD AUTO-LOG to log_peringatan!
CALL sp_stock_opname(4, 5, 'rusak');

-- Verify Trigger 5 inserted low-stock alert & View 2 now shows status_stok = 'MENIPIS':
SELECT * FROM log_peringatan WHERE id_obat = 3 ORDER BY id_log DESC;
SELECT * FROM v_stok_obat_fefo WHERE id_obat = 3;


-- ----------------------------------------------------------------------------
-- TRIGGER 6: trg_before_update_resep_cek_lunas (Payment Before Handover)
-- ----------------------------------------------------------------------------
-- Issue safe Paracetamol (id_obat = 1) for Ahmad's visit (@visit_id) and allocate FEFO:
INSERT INTO resep (id_kunjungan, tgl_resep, status_tebus)
VALUES (@visit_id, NOW(), 'baru');
SET @ahmad_resep = LAST_INSERT_ID();

CALL sp_potong_stok_fefo(@ahmad_resep, 1, 10, 10, '3x1 sesudah makan');
UPDATE resep SET status_tebus = 'diproses' WHERE id_resep = @ahmad_resep;

-- Finish Ahmad's visit (status = 'selesai') -> now appears in v_surat_medis!
UPDATE kunjungan SET status = 'selesai' WHERE id_kunjungan = @visit_id;
SELECT * FROM v_surat_medis WHERE id_kunjungan = @visit_id;

-- 6a. Try revising diagnosis AFTER status = 'selesai' -> SHOULD FAIL (Trigger 2)!
-- Expected error: "Diagnosis revision is only allowed while visit status is diperiksa"
UPDATE kunjungan SET diagnosis = 'Coba ubah setelah selesai' WHERE id_kunjungan = @visit_id;

-- 6b. Try Pharmacist handover (status_tebus = 'selesai') BEFORE Cashier payment -> SHOULD FAIL (Trigger 6)!
-- Expected error: "Payment must be lunas at Cashier before medicine handover"
UPDATE resep SET status_tebus = 'selesai' WHERE id_resep = @ahmad_resep;

-- 6c. Cashier processes unified payment (biaya_jasa = 50000 + 10*2000 = 70000) -> SHOULD SUCCEED
CALL sp_proses_pembayaran(@visit_id, 5, 50000.00, 'qris');
SELECT * FROM v_laporan_keuangan WHERE id_kunjungan = @visit_id;

-- 6d. Now Pharmacist handover AFTER payment is 'lunas' -> SHOULD SUCCEED!
UPDATE resep SET status_tebus = 'selesai' WHERE id_resep = @ahmad_resep;
SELECT id_resep, status_tebus FROM resep WHERE id_resep = @ahmad_resep;


-- ----------------------------------------------------------------------------
-- TRIGGER 7: trg_before_update_users_last_admin
-- ----------------------------------------------------------------------------
-- Try deactivating admin_klinik (id_user = 1, the only active admin) -> SHOULD FAIL (Error 1644)
-- Expected error: "Cannot deactivate the last remaining active admin account"
UPDATE users SET status_aktif = 'nonaktif' WHERE id_user = 1;
