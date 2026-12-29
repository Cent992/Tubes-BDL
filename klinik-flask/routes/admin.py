from datetime import date
from flask import Blueprint, flash, g, redirect, render_template, request, url_for
from auth_helpers import hash_password, role_required
from db import call_proc, execute, query_all, query_one

admin_bp = Blueprint("admin", __name__)
VALID_ROLES = {"admin", "pendaftaran", "dokter", "apoteker", "kasir", "pemilik"}
VALID_DAYS = {"Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"}


@admin_bp.route("/admin")
@role_required("admin")
def index():
    tab = request.args.get("tab", "staff")
    users = query_all("SELECT id_user, username, nama_lengkap, role, spesialisasi, status_aktif FROM users ORDER BY id_user")
    doctors = query_all("SELECT id_user, nama_lengkap, spesialisasi FROM users WHERE role = 'dokter' AND status_aktif = 'aktif' ORDER BY nama_lengkap")
    schedules = query_all(
        """
        SELECT j.*, u.nama_lengkap AS nama_dokter, u.spesialisasi
        FROM jadwal_dokter j
        JOIN users u ON u.id_user = j.id_dokter
        ORDER BY j.id_dokter, FIELD(j.hari,'Senin','Selasa','Rabu','Kamis','Jumat','Sabtu','Minggu'), j.jam_mulai
        """
    )
    medicines = query_all("SELECT * FROM v_stok_obat_fefo ORDER BY nama_obat")
    all_obat = query_all("SELECT * FROM obat ORDER BY nama_obat")
    batches = query_all(
        """
        SELECT b.*, o.nama_obat, o.satuan
        FROM batch_obat b
        JOIN obat o ON o.id_obat = b.id_obat
        ORDER BY b.tgl_expired ASC
        """
    )
    opname_logs = query_all(
        """
        SELECT s.*, b.no_batch, o.nama_obat, u.nama_lengkap AS nama_petugas
        FROM stock_opname s
        JOIN batch_obat b ON b.id_batch = s.id_batch
        JOIN obat o ON o.id_obat = b.id_obat
        LEFT JOIN users u ON u.id_user = s.id_user
        ORDER BY s.id_opname DESC
        LIMIT 100
        """
    )
    low_stock_logs = query_all(
        """
        SELECT l.*, o.nama_obat
        FROM log_peringatan l
        LEFT JOIN obat o ON o.id_obat = l.id_obat
        ORDER BY l.tgl_log DESC
        LIMIT 100
        """
    )
    audit_logs = query_all("SELECT * FROM v_laporan_audit_rm LIMIT 100")

    return render_template(
        "admin/index.html",
        tab=tab,
        users=users,
        doctors=doctors,
        schedules=schedules,
        medicines=medicines,
        all_obat=all_obat,
        batches=batches,
        opname_logs=opname_logs,
        low_stock_logs=low_stock_logs,
        audit_logs=audit_logs,
        today_str=date.today().isoformat(),
    )


@admin_bp.route("/admin/users", methods=["POST"])
@role_required("admin")
def store_user():
    username = request.form.get("username", "").strip()
    nama = request.form.get("nama_lengkap", "").strip()
    role = request.form.get("role", "").strip()
    spesialisasi = request.form.get("spesialisasi", "").strip() or None
    password = request.form.get("password", "")
    confirm = request.form.get("password_confirmation", "")

    if not username or not nama or role not in VALID_ROLES:
        flash("Please complete all required staff fields.", "error")
        return redirect(url_for("admin.index", tab="staff"))
    if len(password) < 6 or password != confirm:
        flash("Password must be at least 6 characters and match Confirm Password.", "error")
        return redirect(url_for("admin.index", tab="staff"))

    execute(
        "INSERT INTO users (username, nama_lengkap, role, spesialisasi, status_aktif, password) VALUES (%s, %s, %s, %s, 'aktif', %s)",
        (username, nama, role, spesialisasi, hash_password(password)),
    )
    flash("Staff account created.", "success")
    return redirect(url_for("admin.index", tab="staff"))


@admin_bp.route("/admin/users/<int:user_id>/update", methods=["POST"])
@role_required("admin")
def update_user(user_id: int):
    nama = request.form.get("nama_lengkap", "").strip()
    role = request.form.get("role", "").strip()
    spesialisasi = request.form.get("spesialisasi", "").strip() or None
    password = request.form.get("password", "")
    confirm = request.form.get("password_confirmation", "")

    if not nama or role not in VALID_ROLES:
        flash("Invalid staff details.", "error")
        return redirect(url_for("admin.index", tab="staff"))

    if password:
        if len(password) < 6 or password != confirm:
            flash("Password must be at least 6 characters and match Confirm Password.", "error")
            return redirect(url_for("admin.index", tab="staff"))
        execute(
            "UPDATE users SET nama_lengkap=%s, role=%s, spesialisasi=%s, password=%s WHERE id_user=%s",
            (nama, role, spesialisasi, hash_password(password), user_id),
        )
    else:
        execute(
            "UPDATE users SET nama_lengkap=%s, role=%s, spesialisasi=%s WHERE id_user=%s",
            (nama, role, spesialisasi, user_id),
        )
    flash("Staff account updated.", "success")
    return redirect(url_for("admin.index", tab="staff"))


@admin_bp.route("/admin/users/<int:user_id>/deactivate", methods=["POST"])
@role_required("admin")
def deactivate_user(user_id: int):
    if user_id == g.user["id_user"]:
        flash("Cannot deactivate your own currently logged-in account.", "error")
        return redirect(url_for("admin.index", tab="staff"))
    execute("UPDATE users SET status_aktif='nonaktif' WHERE id_user=%s", (user_id,))
    flash("Staff account deactivated.", "success")
    return redirect(url_for("admin.index", tab="staff"))


@admin_bp.route("/admin/users/<int:user_id>/activate", methods=["POST"])
@role_required("admin")
def activate_user(user_id: int):
    execute("UPDATE users SET status_aktif='aktif' WHERE id_user=%s", (user_id,))
    flash("Staff account reactivated.", "success")
    return redirect(url_for("admin.index", tab="staff"))


@admin_bp.route("/admin/schedules", methods=["POST"])
@role_required("admin")
def store_schedule():
    id_dokter = request.form.get("id_dokter", type=int)
    hari = request.form.get("hari", "")
    jam_mulai = request.form.get("jam_mulai", "")
    jam_selesai = request.form.get("jam_selesai", "")
    status_jadwal = request.form.get("status_jadwal", "aktif")

    if not id_dokter or hari not in VALID_DAYS or not jam_mulai or not jam_selesai or jam_selesai <= jam_mulai:
        flash("Invalid schedule: ensure active doctor, valid day, and End Time > Start Time.", "error")
        return redirect(url_for("admin.index", tab="schedules"))

    execute(
        "INSERT INTO jadwal_dokter (id_dokter, hari, jam_mulai, jam_selesai, status_jadwal) VALUES (%s, %s, %s, %s, %s)",
        (id_dokter, hari, jam_mulai, jam_selesai, status_jadwal),
    )
    flash("Doctor schedule added.", "success")
    return redirect(url_for("admin.index", tab="schedules"))


@admin_bp.route("/admin/schedules/<int:jadwal_id>/update", methods=["POST"])
@role_required("admin")
def update_schedule(jadwal_id: int):
    id_dokter = request.form.get("id_dokter", type=int)
    hari = request.form.get("hari", "")
    jam_mulai = request.form.get("jam_mulai", "")
    jam_selesai = request.form.get("jam_selesai", "")
    status_jadwal = request.form.get("status_jadwal", "aktif")

    if not id_dokter or hari not in VALID_DAYS or not jam_mulai or not jam_selesai or jam_selesai <= jam_mulai:
        flash("Invalid schedule: ensure End Time > Start Time.", "error")
        return redirect(url_for("admin.index", tab="schedules"))

    execute(
        "UPDATE jadwal_dokter SET id_dokter=%s, hari=%s, jam_mulai=%s, jam_selesai=%s, status_jadwal=%s WHERE id_jadwal=%s",
        (id_dokter, hari, jam_mulai, jam_selesai, status_jadwal, jadwal_id),
    )
    flash("Doctor schedule updated.", "success")
    return redirect(url_for("admin.index", tab="schedules"))


@admin_bp.route("/admin/schedules/<int:jadwal_id>/delete", methods=["POST"])
@role_required("admin")
def delete_schedule(jadwal_id: int):
    execute("DELETE FROM jadwal_dokter WHERE id_jadwal=%s", (jadwal_id,))
    flash("Doctor schedule deleted.", "success")
    return redirect(url_for("admin.index", tab="schedules"))


@admin_bp.route("/admin/obat", methods=["POST"])
@role_required("admin")
def store_obat():
    nama = request.form.get("nama_obat", "").strip()
    satuan = request.form.get("satuan", "").strip()
    harga = request.form.get("harga_jual", type=float)
    stok_min = request.form.get("stok_minimal", type=int)
    if not nama or not satuan or harga is None or harga < 0 or stok_min is None or stok_min < 0:
        flash("Please enter valid medicine details.", "error")
        return redirect(url_for("admin.index", tab="medicines"))
    execute(
        "INSERT INTO obat (nama_obat, satuan, harga_jual, stok_minimal) VALUES (%s, %s, %s, %s)",
        (nama, satuan, harga, stok_min),
    )
    flash("Medicine added to master catalog.", "success")
    return redirect(url_for("admin.index", tab="medicines"))


@admin_bp.route("/admin/obat/<int:obat_id>/update", methods=["POST"])
@role_required("admin")
def update_obat(obat_id: int):
    nama = request.form.get("nama_obat", "").strip()
    satuan = request.form.get("satuan", "").strip()
    harga = request.form.get("harga_jual", type=float)
    stok_min = request.form.get("stok_minimal", type=int)
    execute(
        "UPDATE obat SET nama_obat=%s, satuan=%s, harga_jual=%s, stok_minimal=%s WHERE id_obat=%s",
        (nama, satuan, harga, stok_min, obat_id),
    )
    flash("Medicine updated.", "success")
    return redirect(url_for("admin.index", tab="medicines"))


@admin_bp.route("/admin/obat/<int:obat_id>/delete", methods=["POST"])
@role_required("admin")
def delete_obat(obat_id: int):
    in_batch = query_one("SELECT 1 AS c FROM batch_obat WHERE id_obat=%s LIMIT 1", (obat_id,))
    in_resep = query_one("SELECT 1 AS c FROM detail_resep WHERE id_obat=%s LIMIT 1", (obat_id,))
    if in_batch or in_resep:
        flash("Cannot delete medicine: already linked to batch_obat or detail_resep.", "error")
        return redirect(url_for("admin.index", tab="medicines"))
    execute("DELETE FROM obat WHERE id_obat=%s", (obat_id,))
    flash("Medicine deleted.", "success")
    return redirect(url_for("admin.index", tab="medicines"))


@admin_bp.route("/batches", methods=["POST"])
@role_required("admin", "apoteker")
def store_batch():
    id_obat = request.form.get("id_obat", type=int)
    no_batch = request.form.get("no_batch", "").strip()
    tgl_expired = request.form.get("tgl_expired", "").strip()
    stok = request.form.get("stok_tersedia", type=int)

    if not id_obat or not no_batch or not tgl_expired or not stok or stok <= 0:
        flash("Please complete all batch fields with stock > 0.", "error")
        return redirect(request.referrer or url_for("admin.index", tab="batches"))
    if tgl_expired <= date.today().isoformat():
        flash("Expiry date must be strictly after today.", "error")
        return redirect(request.referrer or url_for("admin.index", tab="batches"))

    exists = query_one("SELECT 1 AS c FROM batch_obat WHERE id_obat=%s AND no_batch=%s", (id_obat, no_batch))
    if exists:
        flash("Batch number already exists for this medicine.", "error")
        return redirect(request.referrer or url_for("admin.index", tab="batches"))

    execute(
        "INSERT INTO batch_obat (id_obat, no_batch, tgl_expired, stok_tersedia) VALUES (%s, %s, %s, %s)",
        (id_obat, no_batch, tgl_expired, stok),
    )
    flash("New medicine batch recorded.", "success")
    return redirect(request.referrer or url_for("admin.index", tab="batches"))


@admin_bp.route("/batches/<int:batch_id>/opname", methods=["POST"])
@role_required("admin", "apoteker")
def stock_opname(batch_id: int):
    qty = request.form.get("jumlah_kurang", type=int) or 0
    alasan = request.form.get("alasan", "").strip()
    call_proc("sp_stock_opname", (batch_id, g.user["id_user"], qty, alasan))
    flash("Stock opname recorded (stok_lama & stok_baru saved to stock_opname).", "success")
    return redirect(request.referrer or url_for("admin.index", tab="batches"))
