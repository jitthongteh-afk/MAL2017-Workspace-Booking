"""Synthetic, loopback-only coursework API contract test double.
Initial implementation generated with assistance from OpenAI ChatGPT.
Never use real accounts or expose this server to a network.
"""
import argparse
import os
import re
import sqlite3
import uuid
from contextlib import contextmanager
from pathlib import Path

from fastapi import FastAPI, HTTPException, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import BaseModel, StrictStr

PREFIX = "/comp2000/coursework"
DB = Path(os.environ.get("WORKSPACE_TEST_DB", str(Path(__file__).parent / "data" / "workspace_test_api.sqlite3")))
FIELDS = ("username", "password", "firstname", "lastname", "email", "contact", "usertype")
app = FastAPI(title="Workspace Local REST API - SYNTHETIC TEST ONLY", version="1.0",
              docs_url=PREFIX + "/docs", openapi_url=PREFIX + "/openapi.json", redoc_url=None)


class UserData(BaseModel):
    username: StrictStr
    password: StrictStr
    firstname: StrictStr
    lastname: StrictStr
    email: StrictStr
    contact: StrictStr
    usertype: StrictStr


@app.exception_handler(RequestValidationError)
async def invalid_input(request: Request, exc: RequestValidationError):
    # Never echo submitted passwords or validation inputs.
    return JSONResponse(status_code=400, content={"detail": "Invalid user data"})


def fail(status, detail):
    raise HTTPException(status_code=status, detail=detail)


def identifier(value):
    if not re.fullmatch(r"[A-Za-z0-9_.@-]{1,128}", value) or value in (".", ".."):
        fail(400, "Invalid identifier")
    return value


@contextmanager
def database():
    DB.parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(DB, timeout=5)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON")
    try:
        with conn:
            conn.execute("CREATE TABLE IF NOT EXISTS students (student_id TEXT PRIMARY KEY)")
            conn.execute("""CREATE TABLE IF NOT EXISTS users (
                student_id TEXT NOT NULL REFERENCES students(student_id),
                user_id TEXT NOT NULL, username TEXT NOT NULL COLLATE NOCASE,
                password TEXT NOT NULL, firstname TEXT NOT NULL, lastname TEXT NOT NULL,
                email TEXT NOT NULL COLLATE NOCASE, contact TEXT NOT NULL,
                usertype TEXT NOT NULL CHECK(usertype IN ('admin','staff','student')),
                PRIMARY KEY(student_id,user_id), UNIQUE(student_id,username), UNIQUE(student_id,email))""")
            yield conn
    finally:
        conn.close()


def student(conn, sid):
    identifier(sid)
    if conn.execute("SELECT 1 FROM students WHERE student_id=?", (sid,)).fetchone() is None:
        fail(404, "Student database not found")


def values(user):
    data = user.model_dump()
    for key in FIELDS:
        if key != "password":
            data[key] = data[key].strip()
        if not data[key].strip() or len(data[key]) > 256:
            fail(400, "Invalid user data")
    data["email"] = data["email"].lower()
    # Local-only safety restriction: synthetic emails exclusively.
    if not re.fullmatch(r"[^\s@]+@[^\s@]+\.invalid", data["email"]):
        fail(400, "Use a synthetic .invalid email address")
    if data["usertype"] not in ("admin", "staff", "student"):
        fail(400, "Invalid user type")
    return tuple(data[k] for k in FIELDS)


def insert(conn, sid, uid, data):
    try:
        conn.execute("INSERT INTO users VALUES (?,?,?,?,?,?,?,?,?)", (sid, uid, *values(data)))
    except sqlite3.IntegrityError:
        fail(400, "Invalid user data or duplicate identity")


def public(row):
    # Password is returned only for compatibility with the coursework contract.
    # These accounts are synthetic; this is not a secure authentication service.
    return {k: row[k] for k in ("user_id", *FIELDS)}


@app.get(PREFIX + "/health")
def health():
    return {"status": "ok", "environment": "local-test-only"}


@app.post(PREFIX + "/create_student/{student_id}")
def create_student(student_id: str):
    identifier(student_id)
    with database() as conn:
        try:
            conn.execute("INSERT INTO students VALUES (?)", (student_id,))
        except sqlite3.IntegrityError:
            fail(400, "Student database already exists")
    return {"message": "Student database created successfully"}


@app.post(PREFIX + "/create_user/{student_id}")
def create_user(student_id: str, user: UserData):
    with database() as conn:
        student(conn, student_id)
        insert(conn, student_id, "user_" + uuid.uuid4().hex, user)
    return {"message": "User created successfully"}


@app.get(PREFIX + "/read_all_users/{student_id}")
def read_all_users(student_id: str):
    with database() as conn:
        student(conn, student_id)
        rows = conn.execute("SELECT * FROM users WHERE student_id=? ORDER BY user_id", (student_id,)).fetchall()
        return {"users": [public(r) for r in rows]}


@app.get(PREFIX + "/read_user/{student_id}/{user_id}")
def read_user(student_id: str, user_id: str):
    identifier(user_id)
    with database() as conn:
        student(conn, student_id)
        row = conn.execute("SELECT * FROM users WHERE student_id=? AND user_id=?", (student_id, user_id)).fetchone()
        if row is None:
            fail(404, "User not found")
        return {"user": public(row)}


@app.put(PREFIX + "/update_user/{student_id}/{user_id}")
def update_user(student_id: str, user_id: str, user: UserData):
    identifier(user_id)
    with database() as conn:
        student(conn, student_id)
        try:
            result = conn.execute("""UPDATE users SET username=?, password=?, firstname=?, lastname=?,
                email=?, contact=?, usertype=? WHERE student_id=? AND user_id=?""",
                (*values(user), student_id, user_id))
        except sqlite3.IntegrityError:
            fail(400, "Invalid user data or duplicate identity")
        if result.rowcount != 1:
            fail(404, "User not found")
    return {"message": "User updated successfully"}


@app.delete(PREFIX + "/delete_user/{student_id}/{user_id}")
def delete_user(student_id: str, user_id: str):
    identifier(user_id)
    with database() as conn:
        student(conn, student_id)
        result = conn.execute("DELETE FROM users WHERE student_id=? AND user_id=?", (student_id, user_id))
        if result.rowcount != 1:
            fail(404, "User not found")
    return {"message": "User deleted successfully"}


def seed():
    """Explicit first-run provisioning. Never overwrite an existing account."""
    with database() as conn:
        conn.execute("INSERT OR IGNORE INTO students VALUES ('LOCAL-DEMO')")
        for uid, name, role, pw in (("manager-demo", "Manager", "admin", "LocalManager123!"),
                                    ("employee-demo", "Employee", "staff", "LocalEmployee123!")):
            if conn.execute("SELECT 1 FROM users WHERE student_id=? AND user_id=?", ("LOCAL-DEMO", uid)).fetchone() is None:
                insert(conn, "LOCAL-DEMO", uid, UserData(username=uid,password=pw,firstname=name,
                    lastname="Test",email=uid+"@workspace.invalid",contact="0000000000",usertype=role))
    print("Local synthetic accounts prepared. Existing accounts were not overwritten.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--seed", action="store_true", help="Create synthetic manager and employee if missing")
    args = parser.parse_args()
    if args.seed:
        seed()
    import uvicorn
    uvicorn.run(app, host="127.0.0.1", port=8000, access_log=True)
