"""Execute real HTTP checks against an isolated temporary loopback server.
Initial implementation generated with assistance from OpenAI ChatGPT.
No live demonstration database or university server is touched.
"""
import json
import os
import socket
import threading
import tempfile
import time
from pathlib import Path
from urllib.request import Request, urlopen
from urllib.error import HTTPError, URLError

PREFIX = "/comp2000/coursework"
COUNT = 0
EXPECTED_CHECKS = 35


def check(label, condition):
    global COUNT
    if not condition:
        raise AssertionError(label)
    COUNT += 1
    print("PASS | " + label, flush=True)


def run(port):
    root = f"http://127.0.0.1:{port}" + PREFIX

    def request(method, path, payload=None):
        data = json.dumps(payload).encode() if payload is not None else None
        req = Request(root + path, data=data, method=method, headers={"Content-Type": "application/json"})
        try:
            with urlopen(req, timeout=5) as response:
                return response.status, json.load(response)
        except HTTPError as error:
            with error:
                return error.code, json.load(error)

    def expect(method, path, status, payload=None):
        actual, result = request(method, path, payload)
        check(f"{method} {path} -> {status}", actual == status)
        return result

    sid = "HTTP-TEST"
    user = dict(username="temporary", password="Disposable123!", firstname="Test", lastname="User",
                email="temporary@workspace.invalid", contact="0000000000", usertype="staff")
    check("Local health identifies test environment", request("GET", "/health")[1]["environment"] == "local-test-only")
    check("OpenAPI contains all six documented operations", all(PREFIX + path in request("GET", "/openapi.json")[1]["paths"] for path in (
        "/create_student/{student_id}", "/create_user/{student_id}", "/read_all_users/{student_id}",
        "/read_user/{student_id}/{user_id}", "/update_user/{student_id}/{user_id}", "/delete_user/{student_id}/{user_id}")))
    check("Create student response", expect("POST", f"/create_student/{sid}", 200) == {"message": "Student database created successfully"})
    expect("POST", f"/create_student/{sid}", 400)
    check("New database is empty", expect("GET", f"/read_all_users/{sid}", 200) == {"users": []})
    expect("GET", "/read_all_users/DOES-NOT-EXIST", 404)
    expect("POST", f"/create_user/{sid}", 400, {"username": "missing-fields"})
    expect("POST", f"/create_user/{sid}", 400, {**user, "email": "real@example.com"})
    check("Create user response", expect("POST", f"/create_user/{sid}", 200, user) == {"message": "User created successfully"})
    expect("POST", f"/create_user/{sid}", 400, user)
    users = expect("GET", f"/read_all_users/{sid}", 200)["users"]
    check("Read all returns one user and canonical ID", len(users) == 1 and bool(users[0]["user_id"]))
    uid = users[0]["user_id"]
    read_path = f"/read_user/{sid}/{uid}"
    check("Read specific response matches coursework fields", expect("GET", read_path, 200)["user"] == {"user_id": uid, **user})
    # Verify the server data used by Android's documented client-side credential comparison.
    check("Synthetic password and role returned for client verification", users[0]["password"] == user["password"] and users[0]["usertype"] == "staff")
    changed = {**user, "firstname": "Updated", "contact": "1111111111"}
    check("Update user response", expect("PUT", f"/update_user/{sid}/{uid}", 200, changed) == {"message": "User updated successfully"})
    check("Updated fields and stable ID verified by read-back", expect("GET", read_path, 200)["user"] == {"user_id": uid, **changed})
    expect("POST", "/create_student/OTHER-TEST", 200)
    expect("GET", f"/read_user/OTHER-TEST/{uid}", 404)
    check("Seeded manager remains available in separate namespace", expect("GET", "/read_user/LOCAL-DEMO/manager-demo", 200)["user"]["usertype"] == "admin")
    check("Seeded employee remains available", expect("GET", "/read_user/LOCAL-DEMO/employee-demo", 200)["user"]["usertype"] == "staff")
    check("Delete user response", expect("DELETE", f"/delete_user/{sid}/{uid}", 200) == {"message": "User deleted successfully"})
    expect("GET", read_path, 404)
    expect("PUT", f"/update_user/{sid}/{uid}", 404, changed)
    expect("DELETE", f"/delete_user/{sid}/{uid}", 404)
    check("Deleted user is absent from list", expect("GET", f"/read_all_users/{sid}", 200) == {"users": []})


def main():
    # Run Uvicorn in a managed thread, not a child process that may retain
    # an inherited log handle on Windows. The database is still isolated.
    import uvicorn

    global COUNT
    COUNT = 0
    previous_db = os.environ.get("WORKSPACE_TEST_DB")
    try:
        with tempfile.TemporaryDirectory(prefix="workspace-api-test-") as tmp:
            test_db = Path(tmp) / "test.sqlite3"
            os.environ["WORKSPACE_TEST_DB"] = str(test_db)
            import server as api

            if api.DB.resolve() != test_db.resolve():
                raise RuntimeError("Refusing to run against a non-test database")
            api.seed()
            with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
                sock.bind(("127.0.0.1", 0))
                port = sock.getsockname()[1]
                config = uvicorn.Config(api.app, host="127.0.0.1", port=port,
                                        access_log=False, log_level="warning",
                                        timeout_graceful_shutdown=5)
                test_server = uvicorn.Server(config)
                errors = []

                def serve():
                    try:
                        test_server.run(sockets=[sock])
                    except BaseException as exc:
                        errors.append(exc)

                worker = threading.Thread(target=serve, name="workspace-http-test-server", daemon=True)
                worker.start()
                try:
                    for _ in range(100):
                        if not worker.is_alive():
                            raise RuntimeError("Local test server stopped during startup")
                        try:
                            with urlopen(f"http://127.0.0.1:{port}" + PREFIX + "/health", timeout=0.5):
                                break
                        except (URLError, TimeoutError):
                            time.sleep(0.1)
                    else:
                        raise RuntimeError("Local test server did not start")
                    run(port)
                    if COUNT != EXPECTED_CHECKS:
                        raise AssertionError(f"Expected {EXPECTED_CHECKS} checks, executed {COUNT}")
                finally:
                    test_server.should_exit = True
                    worker.join(timeout=15)
                    if worker.is_alive():
                        test_server.force_exit = True
                        worker.join(timeout=5)
                    if worker.is_alive():
                        raise RuntimeError("Test server failed to stop")
                    if errors:
                        raise RuntimeError("Test server failed") from errors[0]
        # Report success only after server shutdown and temporary DB cleanup.
        print(f"PASS: {COUNT}/{EXPECTED_CHECKS} local HTTP contract checks passed.", flush=True)
    finally:
        if previous_db is None:
            os.environ.pop("WORKSPACE_TEST_DB", None)
        else:
            os.environ["WORKSPACE_TEST_DB"] = previous_db


if __name__ == "__main__":
    main()
