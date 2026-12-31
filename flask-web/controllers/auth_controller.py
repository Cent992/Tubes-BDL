from datetime import date
from functools import wraps
from flask import flash, g, redirect, render_template, request, session, url_for
from models import BatchObat, JadwalDokter, LogAuditRM, LogPeringatan, Obat, StockOpname, Users

VALID_ROLES = {"admin", "pendaftaran", "dokter", "apoteker", "kasir", "pemilik"}


class AuthController:
    """«control» AuthController — Login, Role Guard, Kelola Akun Staf & Jadwal Dokter"""

    @staticmethod
    def role_home(role: str) -> str:
        return {
            "admin": "admin_dashboard",
            "pendaftaran": "pendaftaran_dashboard",
            "dokter": "pemeriksaan_dashboard",
            "apoteker": "apotek_dashboard",
            "kasir": "kasir_dashboard",
            "pemilik": "laporan_dashboard",
        }.get(role, "login")

    @staticmethod
    def load_session_user():
        uid = session.get("user_id")
        if not uid:
            g.user = None
            return None
        user = Users.find_by_id(uid)
        if not user or not user.is_aktif():
            session.clear()
            g.user = None
            return None
        g.user = user
        return user

    @classmethod
    def role_required(cls, *allowed_roles):
        def decorator(fn):
            @wraps(fn)
            def wrapper(*args, **kwargs):
                user = cls.load_session_user()
                if not user:
                    flash("Silakan login terlebih dahulu.", "error")
                    return redirect(url_for("login"))
                if user.get_role() not in allowed_roles:
                    flash("Akses ditolak untuk peran akun Anda.", "error")
                    return redirect(url_for(cls.role_home(user.get_role())))
                return fn(*args, **kwargs)
            return wrapper
        return decorator

    @classmethod
    def login(cls):
        if request.method == "POST":
            username = request.form.get("username", "").strip()
            password = request.form.get("password", "")
            user = Users.find_by_username(username)
            if not user or not user.verifikasi_password(password):
                flash("Username atau password salah.", "error")
                return render_template("login_staf.html", mode="login", old_username=username)
            if not user.is_aktif():
                flash("Akun staf Anda nonaktif. Hubungi Admin.", "error")
                return render_template("login_staf.html", mode="login", old_username=username)

            session.clear()
            session["user_id"] = user.id_user
            flash(f"Selamat datang, {user.nama_lengkap}!", "success")
            return redirect(url_for(cls.role_home(user.get_role())))

        return render_template("login_staf.html", mode="login", old_username="")

    @staticmethod
    def logout():
        session.clear()
        flash("Anda telah keluar dari sistem.", "success")
        return redirect(url_for("login"))

    @staticmethod
    def admin_dashboard():
        tab = request.args.get("tab", "staff")
        return render_template(
            "login_staf.html",
            mode="admin",
            tab=tab,
            users=Users.all(),
            doctors=Users.active_doctors(),
            schedules=JadwalDokter.all(only_active=False),
            medicines=Obat.fefo_summary(),
            all_obat=Obat.all(),
            batches=BatchObat.all_with_obat(),
            opname_logs=StockOpname.history(),
            low_stock_logs=LogPeringatan.recent(),
            audit_logs=LogAuditRM.recent(),
            today_str=date.today().isoformat(),
        )

    @staticmethod
    def store_user():
        username = request.form.get("username", "").strip()
        nama = request.form.get("nama_lengkap", "").strip()
        role = request.form.get("role", "").strip()
        spesialisasi = request.form.get("spesialisasi", "").strip() or None
        password = request.form.get("password", "")
        confirm = request.form.get("password_confirmation", "")

        if not username or not nama or role not in VALID_ROLES:
            flash("Lengkapi semua data akun staf.", "error")
            return redirect(url_for("admin_dashboard", tab="staff"))
        if len(password) < 6 or password != confirm:
            flash("Password minimal 6 karakter dan harus sama dengan Konfirmasi Password.", "error")
            return redirect(url_for("admin_dashboard", tab="staff"))

        Users.create(username, nama, role, spesialisasi, password)
        flash("Akun staf berhasil ditambahkan.", "success")
        return redirect(url_for("admin_dashboard", tab="staff"))

    @staticmethod
    def update_user(user_id: int):
        nama = request.form.get("nama_lengkap", "").strip()
        role = request.form.get("role", "").strip()
        spesialisasi = request.form.get("spesialisasi", "").strip() or None
        password = request.form.get("password", "")
        confirm = request.form.get("password_confirmation", "")
        if password and (len(password) < 6 or password != confirm):
            flash("Password minimal 6 karakter dan harus cocok.", "error")
            return redirect(url_for("admin_dashboard", tab="staff"))
        Users.update(user_id, nama, role, spesialisasi, password)
        flash("Data akun staf berhasil diperbarui.", "success")
        return redirect(url_for("admin_dashboard", tab="staff"))

    @staticmethod
    def nonaktifkan_akun(user_id: int):
        if user_id == g.user.id_user:
            flash("Tidak dapat menonaktifkan akun yang sedang login.", "error")
            return redirect(url_for("admin_dashboard", tab="staff"))
        Users.set_status(user_id, "nonaktif")
        flash("Akun staf berhasil dinonaktifkan.", "success")
        return redirect(url_for("admin_dashboard", tab="staff"))

    @staticmethod
    def aktifkan_akun(user_id: int):
        Users.set_status(user_id, "aktif")
        flash("Akun staf berhasil diaktifkan kembali.", "success")
        return redirect(url_for("admin_dashboard", tab="staff"))

    @staticmethod
    def kelola_jadwal_dokter(action: str, jadwal_id: int | None = None):
        if action == "delete" and jadwal_id:
            JadwalDokter.delete(jadwal_id)
            flash("Jadwal dokter berhasil dihapus.", "success")
            return redirect(url_for("admin_dashboard", tab="schedules"))

        id_dokter = request.form.get("id_dokter", type=int)
        hari = request.form.get("hari", "")
        jam_mulai = request.form.get("jam_mulai", "")
        jam_selesai = request.form.get("jam_selesai", "")
        status_jadwal = request.form.get("status_jadwal", "aktif")

        if not id_dokter or hari not in JadwalDokter.VALID_DAYS or not jam_mulai or not jam_selesai or jam_selesai <= jam_mulai:
            flash("Jadwal tidak valid: pastikan dokter aktif terpilih, hari valid, dan jam selesai > jam mulai.", "error")
            return redirect(url_for("admin_dashboard", tab="schedules"))

        if action == "update" and jadwal_id:
            JadwalDokter.ubah_jadwal(jadwal_id, id_dokter, hari, jam_mulai, jam_selesai, status_jadwal)
            flash("Jadwal dokter berhasil diperbarui.", "success")
        else:
            JadwalDokter.create(id_dokter, hari, jam_mulai, jam_selesai, status_jadwal)
            flash("Jadwal dokter berhasil ditambahkan.", "success")
        return redirect(url_for("admin_dashboard", tab="schedules"))
