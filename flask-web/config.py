import os
from contextlib import contextmanager
import pymysql
from pymysql.cursors import DictCursor


class BusinessRuleError(Exception):
    """Raised when a MySQL trigger or stored procedure signals SQLSTATE 45000 (errno 1644)."""


class Config:
    SECRET_KEY = os.environ.get("FLASK_SECRET_KEY", "klinik-pratama-sehat-bersama-mvc-2026")
    DB_HOST = os.environ.get("DB_HOST", "127.0.0.1")
    DB_PORT = int(os.environ.get("DB_PORT", "3306"))
    DB_USER = os.environ.get("DB_USER", "root")
    DB_PASS = os.environ.get("DB_PASS", "")
    DB_NAME = os.environ.get("DB_NAME", "klinik_sehat_bersama")


def get_connection():
    return pymysql.connect(
        host=Config.DB_HOST,
        port=Config.DB_PORT,
        user=Config.DB_USER,
        password=Config.DB_PASS,
        database=Config.DB_NAME,
        charset="utf8mb4",
        cursorclass=DictCursor,
        autocommit=False,
    )


def _handle_mysql_error(exc: pymysql.MySQLError):
    code = exc.args[0] if exc.args else None
    msg = exc.args[1] if len(exc.args) > 1 else str(exc)
    if code == 1644:
        raise BusinessRuleError(msg) from exc
    if code == 1062:
        raise BusinessRuleError(f"Data duplikat: {msg}") from exc
    if code in (1451, 1452):
        raise BusinessRuleError("Data tidak dapat diubah/dihapus karena masih terhubung dengan tabel lain.") from exc
    raise exc


@contextmanager
def db_transaction():
    conn = get_connection()
    try:
        with conn.cursor() as cur:
            yield cur
        conn.commit()
    except pymysql.MySQLError as exc:
        conn.rollback()
        _handle_mysql_error(exc)
    except Exception:
        conn.rollback()
        raise
    finally:
        conn.close()


def query_all(sql: str, params=None) -> list[dict]:
    conn = get_connection()
    try:
        with conn.cursor() as cur:
            cur.execute(sql, params or ())
            return list(cur.fetchall())
    except pymysql.MySQLError as exc:
        _handle_mysql_error(exc)
    finally:
        conn.close()


def query_one(sql: str, params=None) -> dict | None:
    conn = get_connection()
    try:
        with conn.cursor() as cur:
            cur.execute(sql, params or ())
            return cur.fetchone()
    except pymysql.MySQLError as exc:
        _handle_mysql_error(exc)
    finally:
        conn.close()


def execute(sql: str, params=None, return_last_id: bool = False) -> int:
    with db_transaction() as cur:
        cur.execute(sql, params or ())
        return cur.lastrowid if return_last_id else cur.rowcount


def call_proc(proc_name: str, args=()):
    with db_transaction() as cur:
        cur.callproc(proc_name, args)
        return cur.fetchall()
