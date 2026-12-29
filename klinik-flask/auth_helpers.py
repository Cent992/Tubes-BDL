from functools import wraps
import bcrypt
from flask import flash, g, redirect, session, url_for
from db import query_one


def verify_password(plain_password: str, stored_hash: str) -> bool:
    if not stored_hash:
        return False
    # Support PHP Laravel $2y$ bcrypt hashes cleanly in Python bcrypt
    normalized = stored_hash.replace("$2y$", "$2b$", 1) if stored_hash.startswith("$2y$") else stored_hash
    try:
        return bcrypt.checkpw(plain_password.encode("utf-8"), normalized.encode("utf-8"))
    except ValueError:
        return False


def hash_password(plain_password: str) -> str:
    return bcrypt.hashpw(plain_password.encode("utf-8"), bcrypt.gensalt()).decode("utf-8")


def role_home_endpoint(role: str) -> str:
    return {
        "admin": "admin.index",
        "pendaftaran": "registration.index",
        "dokter": "doctor.index",
        "apoteker": "pharmacy.index",
        "kasir": "cashier.index",
        "pemilik": "owner.index",
    }.get(role, "auth.login")


def load_current_user():
    uid = session.get("user_id")
    if not uid:
        g.user = None
        return None
    user = query_one("SELECT id_user, username, nama_lengkap, role, spesialisasi, status_aktif FROM users WHERE id_user = %s", (uid,))
    if not user or user["status_aktif"] != "aktif":
        session.clear()
        g.user = None
        return None
    g.user = user
    return user


def login_required(fn):
    @wraps(fn)
    def wrapper(*args, **kwargs):
        if not load_current_user():
            flash("Please sign in to continue.", "error")
            return redirect(url_for("auth.login"))
        return fn(*args, **kwargs)
    return wrapper


def role_required(*allowed_roles):
    def decorator(fn):
        @wraps(fn)
        def wrapper(*args, **kwargs):
            user = load_current_user()
            if not user:
                flash("Please sign in to continue.", "error")
                return redirect(url_for("auth.login"))
            if user["role"] not in allowed_roles:
                flash("Access denied for your assigned role.", "error")
                return redirect(url_for(role_home_endpoint(user["role"])))
            return fn(*args, **kwargs)
        return wrapper
    return decorator
