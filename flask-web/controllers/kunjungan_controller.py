import re
from datetime import date
from flask import flash, redirect, render_template, request, url_for
from models import JadwalDokter, Kunjungan, Pasien, Users


class KunjunganController:
    """«control» KunjunganController — Pasien, Antrean Kunjungan, Jadwal Dokter, Surat Medis"""

    @staticmethod
    def _normalize_phone(raw: str) -> str:
        cleaned = re.sub(r"[^0-9+]", "", raw or "")
        if cleaned.startswith("0"):
            cleaned = "+62" + cleaned[1:]
        elif cleaned.startswith("62"):
            cleaned = "+" + cleaned
        elif cleaned and not cleaned.startswith("+62"):
            cleaned = "+62" + cleaned.lstrip("+")
        return cleaned

    @staticmethod
    def dashboard():
        tab = request.args.get("tab", "patients")
        q = request.args.get("q", "").strip()
        status_filter = request.args.get("status", "all")
        return render_template(
            "pendaftaran.html",
            tab=tab,
            q=q,
            status_filter=status_filter,
            patients=Pasien.search(q),
            visits=Kunjungan.list_queue(status_filter),
            doctors=Users.active_doctors(),
            schedules=JadwalDokter.all(only_active=True),
            today_str=date.today().isoformat(),
        )

    @classmethod
    def store_patient(cls):
        nik = request.form.get("nik", "").strip()
        nama = request.form.get("nama", "").strip()
        tgl_lahir = request.form.get("tgl_lahir", "").strip()
        alamat = request.form.get("alamat", "").strip()
        phone = cls._normalize_phone(request.form.get("no_telp", ""))
        alergi = request.form.get("alergi_obat", "").strip() or "Tidak ada"

        if not re.fullmatch(r"[0-9]{16}", nik):
            flash("NIK wajib 16 digit numerik.", "error")
            return redirect(url_for("pendaftaran_dashboard", tab="patients"))
        if not tgl_lahir or tgl_lahir > date.today().isoformat():
            flash("Tanggal lahir tidak boleh melebihi hari ini.", "error")
            return redirect(url_for("pendaftaran_dashboard", tab="patients"))
        if not re.fullmatch(r"\+62[0-9]{9,13}", phone):
            flash("Nomor telepon wajib format Indonesia +62 (9–13 digit).", "error")
            return redirect(url_for("pendaftaran_dashboard", tab="patients"))

        Pasien.create(nik, nama, tgl_lahir, alamat, phone, alergi)
        flash("Pasien baru berhasil didaftarkan.", "success")
        return redirect(url_for("pendaftaran_dashboard", tab="patients"))

    @classmethod
    def update_patient(cls, patient_id: int):
        nik = request.form.get("nik", "").strip()
        nama = request.form.get("nama", "").strip()
        tgl_lahir = request.form.get("tgl_lahir", "").strip()
        alamat = request.form.get("alamat", "").strip()
        phone = cls._normalize_phone(request.form.get("no_telp", ""))
        alergi = request.form.get("alergi_obat", "").strip() or "Tidak ada"

        if not re.fullmatch(r"[0-9]{16}", nik) or not re.fullmatch(r"\+62[0-9]{9,13}", phone):
            flash("Periksa kembali NIK (16 digit) dan No. Telp (+62).", "error")
            return redirect(url_for("pendaftaran_dashboard", tab="patients"))

        Pasien.update_profil(patient_id, nik, nama, tgl_lahir, alamat, phone, alergi)
        flash("Profil pasien berhasil diperbarui.", "success")
        return redirect(url_for("pendaftaran_dashboard", tab="patients"))

    @staticmethod
    def simpan_kunjungan():
        id_pasien = request.form.get("id_pasien", type=int)
        id_dokter = request.form.get("id_dokter", type=int)
        keluhan = request.form.get("keluhan", "").strip()
        if not id_pasien or not id_dokter or not keluhan:
            flash("Pasien, dokter aktif, dan keluhan wajib diisi.", "error")
            return redirect(url_for("pendaftaran_dashboard", tab="patients"))
        Kunjungan.create(id_pasien, id_dokter, keluhan)
        flash("Kunjungan berhasil dibuat dan masuk antrean dokter.", "success")
        return redirect(url_for("pendaftaran_dashboard", tab="visits"))

    @staticmethod
    def batalkan_kunjungan(visit_id: int):
        v = Kunjungan.find_by_id(visit_id)
        if not v or v["status"] != "menunggu":
            flash("Hanya kunjungan berstatus 'menunggu' yang dapat dibatalkan.", "error")
            return redirect(url_for("pendaftaran_dashboard", tab="visits"))
        Kunjungan.ubah_status(visit_id, "batal")
        flash("Kunjungan berhasil dibatalkan.", "success")
        return redirect(url_for("pendaftaran_dashboard", tab="visits"))

    @staticmethod
    def cetak_surat_sakit(visit_id: int):
        letter_type = request.args.get("type", "sakit")
        letter = Kunjungan.medical_letter(visit_id)
        if not letter:
            flash("Surat Keterangan Sakit / Rujukan hanya dapat dicetak untuk kunjungan berstatus selesai.", "error")
            return redirect(request.referrer or url_for("pendaftaran_dashboard", tab="visits"))
        return render_template(
            "pendaftaran.html",
            tab="print_letter",
            letter=letter,
            letter_type=letter_type,
            today_label=date.today().strftime("%d %B %Y"),
        )
