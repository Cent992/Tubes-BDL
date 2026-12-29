from flask import Blueprint, flash, redirect, render_template, request, session, url_for
from auth_helpers import role_home_endpoint, verify_password
from db import query_one

auth_bp = Blueprint("auth", __name__)


@auth_bp.route("/login", methods=["GET", "POST"])
def login():
    if request.method == "POST":
        username = request.form.get("username", "").strip()
        password = request.form.get("password", "")
        user = query_one("SELECT * FROM users WHERE username = %s", (username,))
        if not user or not verify_password(password, user["password"]):
            flash("Invalid username or password.", "error")
            return render_template("auth/login.html", old_username=username)
        if user["status_aktif"] != "aktif":
            flash("Your staff account is inactive. Please contact Administrator.", "error")
            return render_template("auth/login.html", old_username=username)

        session.clear()
        session["user_id"] = user["id_user"]
        session["lang"] = "en"
        flash(f"Welcome, {user['nama_lengkap']}!", "success")
        return redirect(url_for(role_home_endpoint(user["role"])))

    return render_template("auth/login.html", old_username="")


@auth_bp.route("/logout", methods=["POST"])
def logout():
    session.clear()
    flash("You have been signed out.", "success")
    return redirect(url_for("auth.login"))


@auth_bp.route("/lang", methods=["POST"])
def switch_lang():
    lang = request.form.get("lang", "en")
    session["lang"] = "id" if lang == "id" else "en"
    return redirect(request.referrer or url_for("root"))
