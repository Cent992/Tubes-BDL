import os
from contextlib import contextmanager
import pymysql
from pymysql.cursors import DictCursor


class BusinessRuleError(Exception):
    """Raised when a MySQL trigger or stored procedure signals SQLSTATE 45000 (errno 1644)."""


def create_connection():
    return pymysql.connect(
        host=os.environ.get("DB_HOST", "127.0.0.1"),
        port=int(os.environ.get("DB_PORT", "3306")),
        user=os.environ.get("DB_USER", "root"),
        password=os.environ.get("DB_PASS", ""),
        database=os.environ.get("DB_NAME", "klinik_sehat_bersama"),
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
        raise BusinessRuleError(f"Duplicate entry: {msg}") from exc
    if code in (1451, 1452):
        raise BusinessRuleError("Data cannot be modified or deleted because it is referenced by other records.") from exc
    raise exc


@contextmanager
def db_transaction():
    conn = create_connection()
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
    conn = create_connection()
    try:
        with conn.cursor() as cur:
            cur.execute(sql, params or ())
            return list(cur.fetchall())
    except pymysql.MySQLError as exc:
        _handle_mysql_error(exc)
    finally:
        conn.close()


def query_one(sql: str, params=None) -> dict | None:
    conn = create_connection()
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
