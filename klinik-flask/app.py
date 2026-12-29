import os
from flask import Flask, flash, g, redirect, request, url_for
from auth_helpers import load_current_user, role_home_endpoint
from db import BusinessRuleError
from i18n import current_lang, format_rupiah, status_class, status_label, t
from routes.admin import admin_bp
from routes.auth import auth_bp
from routes.cashier import cashier_bp
from routes.doctor import doctor_bp
from routes.owner import owner_bp
from routes.pharmacy import pharmacy_bp
from routes.registration import registration_bp


def create_app() -> Flask:
    app = Flask(__name__)
    app.secret_key = os.environ.get("FLASK_SECRET_KEY", "klinik-pratama-sehat-bersama-flask-secret-2026")
    app.config["TEMPLATES_AUTO_RELOAD"] = True

    app.register_blueprint(auth_bp)
    app.register_blueprint(admin_bp)
    app.register_blueprint(registration_bp)
    app.register_blueprint(doctor_bp)
    app.register_blueprint(pharmacy_bp)
    app.register_blueprint(cashier_bp)
    app.register_blueprint(owner_bp)

    @app.before_request
    def _load_user():
        load_current_user()

    @app.errorhandler(BusinessRuleError)
    def handle_business_error(err: BusinessRuleError):
        flash(str(err), "error")
        return redirect(request.referrer or url_for("auth.login"))

    @app.route("/")
    def root():
        if g.get("user"):
            return redirect(url_for(role_home_endpoint(g.user["role"])))
        return redirect(url_for("auth.login"))

    @app.context_processor
    def inject_globals():
        user = g.get("user")
        role = user["role"] if user else ""
        role_label = {
            "admin": "Administrator",
            "pendaftaran": "Registration",
            "dokter": "Doctor",
            "apoteker": "Pharmacist",
            "kasir": "Cashier",
            "pemilik": "Clinic Owner",
        }.get(role, role.capitalize())

        nav_map = {
            "admin": [
                {"tab": "staff", "label": t("StaffAccounts"), "url": url_for("admin.index", tab="staff")},
                {"tab": "schedules", "label": t("DoctorSchedules"), "url": url_for("admin.index", tab="schedules")},
                {"tab": "medicines", "label": t("Medicines"), "url": url_for("admin.index", tab="medicines")},
                {"tab": "batches", "label": t("BatchesOpname"), "url": url_for("admin.index", tab="batches")},
                {"tab": "logs", "label": t("SystemLogs"), "url": url_for("admin.index", tab="logs")},
            ],
            "pendaftaran": [
                {"tab": "patients", "label": t("Patients"), "url": url_for("registration.index", tab="patients")},
                {"tab": "visits", "label": t("VisitsQueue"), "url": url_for("registration.index", tab="visits")},
                {"tab": "schedules", "label": t("DoctorSchedules"), "url": url_for("registration.index", tab="schedules")},
            ],
            "dokter": [
                {"tab": "queue", "label": t("ActiveQueue"), "url": url_for("doctor.index", tab="queue")},
                {"tab": "completed", "label": t("CompletedVisits"), "url": url_for("doctor.index", tab="completed")},
            ],
            "apoteker": [
                {"tab": "prescriptions", "label": t("Prescriptions"), "url": url_for("pharmacy.index", tab="prescriptions")},
                {"tab": "batches", "label": t("BatchesOpname"), "url": url_for("pharmacy.index", tab="batches")},
            ],
            "kasir": [
                {"tab": "billing", "label": t("BillingPayments"), "url": url_for("cashier.index")},
            ],
            "pemilik": [
                {"tab": "finance", "label": t("FinanceReport"), "url": url_for("owner.index", tab="finance")},
                {"tab": "stock", "label": t("StockExpiry"), "url": url_for("owner.index", tab="stock")},
                {"tab": "audit", "label": t("AuditRm"), "url": url_for("owner.index", tab="audit")},
            ],
        }
        nav_items = nav_map.get(role, [])
        current_tab = request.args.get("tab") or (nav_items[0]["tab"] if nav_items else "")

        return {
            "current_user": user,
            "role_label": role_label,
            "nav_items": nav_items,
            "active_tab": current_tab,
            "lang": current_lang(),
            "t": t,
            "status_label": status_label,
            "status_class": status_class,
            "rupiah": format_rupiah,
        }

    return app


app = create_app()

if __name__ == "__main__":
    app.run(host="127.0.0.1", port=5000, debug=False)
