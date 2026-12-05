# Workspace V5.0 – Shared Office Space Booking Application

MAL2017 – Software Engineering 2 | Assessment 2

## Overview

Workspace V5.0 extends the Assessment 1 interface design into an Android room booking application for employees and managers. It combines local SQLite booking management, role-based application control, and a coursework REST API client. A separate loopback-only FastAPI test server supports integration testing when the university API is unavailable.

## Features

| Employee | Manager |
|---|---|
| Browse room availability and create standard bookings | View daily and weekly schedules for all seven rooms |
| Submit special booking and cancellation requests | Create proxy bookings for employees |
| Withdraw pending requests and view booking status | Approve or reject booking and cancellation requests |
| View personal bookings and history | Edit and cancel bookings, and review audit history |
| Read and edit own profile in API mode | Manage disposable API accounts and import employee references |

## Development environment

| Component | Version or technology |
|---|---|
| Language | Java 11 |
| IDE / JDK | Android Studio / JDK 17 |
| Android Gradle Plugin / Gradle | 8.7.3 / 8.9 |
| Compile / target / minimum SDK | 35 / 34 / 26 |
| Local data storage | Android SQLite |
| API client | HTTP / JSON |
| Local test server | Python, FastAPI, Uvicorn, SQLite |
| Application ID | `com.example.workspacev50` |
| Application version | 5.0 |

## Installation

1. Clone the repository and select `assessment-2`, or extract the submitted source archive.
2. Open the project root in Android Studio and configure JDK 17 and the Android SDK if needed.
3. Synchronise Gradle. Connect an Android device with USB debugging authorised, or start a compatible emulator for Local Demo Mode.
4. Select the `app` configuration and click Run. Approve any installation prompt on the device.

### Mode A: Local Demo Mode

No VPN or API server is required. Use the original demo sign-in screen.

| Role | Email | Disposable password |
|---|---|---|
| Employee | employee@workspace.demo | Employee123! |
| Manager | manager@workspace.demo | Manager123! |

### Mode B: Local REST API (USB)

This mode sends actual HTTP requests to a separate server on the development computer. Use synthetic data only.

1. On Windows, open `local_api` and double-click `start_local_api.cmd`. Python with the `py` launcher is required; the script creates a private virtual environment and installs dependencies when needed. Keep the server window open. If port 8000 is occupied, stop your own conflicting development server normally.
2. Check `http://127.0.0.1:8000/comp2000/coursework/health`. Swagger documentation is available at `http://127.0.0.1:8000/comp2000/coursework/docs` (Swagger assets may require Internet access).
3. Connect one physical Android tablet by USB and double-click `connect_tablet.cmd`. The script uses `adb -d reverse tcp:8000 tcp:8000`; ensure the SDK platform-tools are on PATH if the script's default SDK location does not exist. Repeat the forwarding after reconnecting if necessary.
4. Launch the app. Select **Coursework API (test accounts)** and **Switch to Local REST API (USB)**. Verify the environment label before signing in.

| Student ID | API user ID | Disposable password | Workspace role |
|---|---|---|---|
| LOCAL-DEMO | manager-demo | LocalManager123! | Manager |
| LOCAL-DEMO | employee-demo | LocalEmployee123! | Employee |

The startup script prepares these synthetic accounts without overwriting existing records. If a test password was changed, use the changed password. New local test emails must end in `.invalid`.

For a CRUD demonstration, open Manager Settings / User Management, create an unused synthetic employee, read the user list and specific profile, update the profile, and delete the disposable employee. Import the seeded employee into the local directory before demonstrating a proxy booking. Do not import or sign in as the disposable account intended for deletion. The employee can sign in separately to read their profile and local bookings.

### Mode C: University REST API

The original university environment is retained. Connect the University of Plymouth Student VPN and select **University REST API** in the API sign-in screen. Use only lecturer-approved disposable test credentials and a valid assigned student namespace. Do not enter a school account password into the coursework API.

- Base URL: `http://10.240.72.69/comp2000/coursework/`
- Swagger: `http://10.240.72.69/comp2000/coursework/docs#/`

University VPN connection was established, but access to the coursework host on TCP port 80 timed out on 4 December 2026. Successful live university CRUD and account verification have not been demonstrated. The local contract-test substitute does not establish equivalence with the university server; its acceptance for assessment requires lecturer confirmation.

## API contract and security limitations

The client and local test server implement the following documented paths relative to the coursework base URL:

| Method | Endpoint |
|---|---|
| POST | `/create_student/{student_id}` |
| POST | `/create_user/{student_id}` |
| GET | `/read_all_users/{student_id}` |
| GET | `/read_user/{student_id}/{user_id}` |
| PUT | `/update_user/{student_id}/{user_id}` |
| DELETE | `/delete_user/{student_id}/{user_id}` |

The local implementation follows the supplied interface documentation and makes additional test assumptions about generated IDs, duplicate handling and validation. These assumptions are not verified university-server behaviour. The documented user response includes a password and does not provide a dedicated login or token endpoint. The client compares disposable credentials and maps the API account type to a Workspace role. This is test-only client-side verification, not server-enforced authentication or authorisation. The local server intentionally stores and returns synthetic plaintext passwords for contract compatibility. Never expose it on a LAN or public network, or use real credentials or personal data. HTTP is unencrypted. Do not publish password-bearing API responses.

## Architecture and local storage

| Layer | Responsibility |
|---|---|
| Presentation | Activities, dashboards, account screens and navigation |
| Service | Booking rules, role checks, transactional workflows |
| Repository | SQLite data access and parameterised queries |
| Model | User references, rooms, bookings, requests and history |
| API | HTTP requests, response handling and test account verification |
| Utility | Background execution and UI-thread result delivery |

Database and network operations use worker threads. Booking records are stored on the device rather than sent to the account API. Local Demo, Local REST API and University API modes use separate booking databases; API databases are also separated by student namespace.

The original demonstration database is `workspace_booking.db`.

| Table | Purpose |
|---|---|
| `user_references` | Local identity and remote user reference |
| `rooms` | Five meeting rooms and two seminar rooms |
| `bookings` | Booking ownership, dates, times and status |
| `requests` | Special booking and cancellation requests |
| `booking_history` | Booking operation audit records |

Foreign keys, uniqueness rules and transactions maintain relational integrity. BookingService checks room and owner conflicts before creating or modifying reservations and protects restricted operations. Audit records distinguish the booking owner from the acting user. Local booking records are not synchronised across devices.

## Testing evidence

| Test suite | Result | Scope |
|---|---|---|
| SQLite Foundation | 44/44 checks passed | Physical Android tablet, 4 December 2026 |
| Booking Workflow | 25/25 checks passed | Physical Android tablet, 4 December 2026 |
| Local HTTP contract | 35/35 checks passed | Local FastAPI server, 5 December 2026 |

The 69 Android checks cover schema creation, local CRUD, repositories, conflicts, role permissions, approval and cancellation, audit records, transaction rollback and persistence. The HTTP suite covers the six documented operations, response structure, invalid input, duplicates, namespace isolation, update read-back, and deletion. It uses a temporary database and test port. These results are separate from live university verification. Android regression checks preceded the Local REST API update; a final-build rerun is recommended if assessing the latest combined build.

### Reproduce Android regression checks

Build the debug application and instrumentation APKs using the Gradle wrapper (`:app:assembleDebug :app:assembleDebugAndroidTest`). Install both APKs on the selected Android device, approving installation on the device. Do not clear application data. With exactly one authorised physical device connected, execute:

```bash
adb -d shell am instrument -w -r com.example.workspacev50.test/com.example.workspacev3.LayoutSmokeRunner
```

The expected successful output includes `PASS: 2/2 SQLite regression suites passed.` and `INSTRUMENTATION_CODE: -1`. The suites use isolated temporary SQLite databases.

### Reproduce local HTTP checks

After initial setup, run `local_api/run_http_tests.cmd`. Expected successful output: `PASS: 35/35 local HTTP contract checks passed.` The test process releases its resources before cleaning the temporary directory. The regular demonstration server and tablet data are unaffected.

### Device integration and database inspection

On 5 December 2026, the Android application successfully accessed the local API in Manager and Employee modes. Server request logs showed HTTP 200 responses for POST, GET, PUT and DELETE user operations. UI evidence shows account creation/list retrieval, update/read-back, deletion, employee profile retrieval and a confirmed booking for an API employee account. Android Studio Database Inspector previously displayed the five application tables and successful integrity checks (`PRAGMA integrity_check` returned `ok`; `PRAGMA foreign_key_check` returned no rows). Restart persistence was also checked.

### Usability evaluation

A small task-based evaluation compared the final Assessment 1 Figma prototype with Workspace V5.0 on 4 December 2026, covering both roles. Findings and anonymised written observations are discussed in the report. The evaluation preceded the Local REST API update and did not test API account screens. No satisfaction questionnaire results were collected. Participants declined photography and recording.

## Version control and known limitations

- `main` retains the Assessment 1 implementation; `assessment-2` contains the Assessment 2 work.
- Live university API verification remains outstanding. The local server is an explicitly labelled testing substitute.
- Test account verification and the supplied HTTP contract are not production security mechanisms. Production use requires HTTPS, server-side authentication and authorisation, and secure credential storage.
- Booking data is device-local. The manager's change-history entry could be made more discoverable. A larger usability evaluation would be needed for generalisation.
- Keep `local_api/.venv`, `local_api/data`, generated databases, logs, personal evaluation records and secrets out of version control. The supplied `local_api/.gitignore` excludes the server's main generated artifacts.

## Development assistance

Generative AI assistance was used in development, debugging, testing and documentation. Review the generated implementation and acknowledge the actual assistance in accordance with the module's academic integrity and generative AI requirements.
