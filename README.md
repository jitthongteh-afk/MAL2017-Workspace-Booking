# Workspace V5.0 - Shared Office Space Booking Application

MAL2017 - Software Engineering 2 | Assessment 2

## Overview

Workspace V5.0 extends the Assessment 1 interface design into an Android room booking application for employees and managers. It combines local SQLite booking management, role-based application control, and a coursework REST API client. The application connects to the live university account API and retains a separate loopback-only FastAPI server for reproducible local integration testing.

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

1. On Windows, open `local_api` and double-click `start_local_api.cmd`. Python with the `py` launcher is required; the script creates a private virtual environment and installs dependencies when needed. Keep the server window open. If port 8000 is occupied, check the health endpoint before starting another instance. If the existing service reports `status: ok` and `environment: local-test-only`, reuse it; otherwise identify the listener and stop only your own conflicting development server normally.
2. Check `http://127.0.0.1:8000/comp2000/coursework/health`. Swagger documentation is available at `http://127.0.0.1:8000/comp2000/coursework/docs` (Swagger assets may require Internet access).
3. Connect one physical Android tablet by USB and double-click `connect_tablet.cmd`. The script uses `adb -d reverse tcp:8000 tcp:8000`; ensure the SDK platform-tools are on PATH if the script's default SDK location does not exist. Repeat the forwarding after reconnecting if necessary.
4. Launch the app. Select **Coursework API (test accounts)** and **Switch to Local REST API (USB)**. Verify the environment label before signing in.

| Student ID | API user ID | Disposable password | Workspace role |
|---|---|---|---|
| LOCAL-DEMO | manager-demo | LocalManager123! | Manager |
| LOCAL-DEMO | employee-demo | LocalEmployee123! | Employee |

The startup script prepares these synthetic accounts without overwriting existing records. If a test password was changed, use the changed password. New local test emails must end in `.invalid`.

For a CRUD demonstration, open Manager Settings / User Management, create an unused synthetic employee, read the user list and specific profile, update the profile, and delete the disposable employee. Import the seeded employee into the local directory before demonstrating a proxy booking. Do not import or sign in as the disposable account intended for deletion. The employee can sign in separately to read their profile and local bookings.

### Mode C: University REST API (Direct)

The university service became accessible through the University of Plymouth Student VPN on 7 December 2026. Use only an assigned student namespace and lecturer-approved disposable test credentials. Never enter a university account password into the coursework API.

- Base URL: `http://10.240.72.28/comp2000/coursework/`
- Swagger: `http://10.240.72.28/comp2000/coursework/docs`
- Sign-in: select **University REST API (Direct)** and enter the Student ID, API username and test password.

The Android device must itself have an authorised route to the university network. A VPN on the computer does not automatically provide connectivity to a USB-connected tablet. Direct HTTP requests from the Windows computer were verified; the physical tablet's direct connection timed out. The USB method below was verified on the tablet instead.

### Mode D: University REST API (USB)

This mode connects to the same live university service through a computer connected to the authorised VPN. It is not the local FastAPI test server. Use USB forwarding only where permitted by university network policy; otherwise use the university-supported device VPN or network connection.

1. Connect the Windows computer to the university VPN and confirm the live endpoint is accessible:

   ```powershell
   Test-NetConnection 10.240.72.28 -Port 80
   ```

2. In an administrator PowerShell window, check that port 8002 is available and that no conflicting forwarding rule exists. Do not overwrite an existing rule belonging to another service. If the required rule already exists, reuse it.

   ```powershell
   Get-NetTCPConnection -LocalPort 8002 -State Listen -ErrorAction SilentlyContinue
   netsh interface portproxy show all
   netsh interface portproxy add v4tov4 listenaddress=127.0.0.1 listenport=8002 connectaddress=10.240.72.28 connectport=80 protocol=tcp
   netsh interface portproxy show all
   ```

   The listener is restricted to the computer's loopback interface. Check forwarding with the original HTTP Host header required by the university nginx service:

   ```powershell
   curl.exe -sS -o NUL -w "HTTP Status: %{http_code}\n" --noproxy "*" --connect-timeout 10 --max-time 20 -H "Host: 10.240.72.28" "http://127.0.0.1:8002/comp2000/coursework/docs"
   ```

   Expected status: HTTP 200. A request with the loopback Host header may return HTTP 404.

3. Connect one authorised physical Android device via USB. With Android SDK platform-tools on PATH, run:

   ```powershell
   adb devices
   adb -d reverse tcp:8002 tcp:8002
   adb -d reverse --list
   ```

   Keep the VPN and USB connection active. Restore the ADB forwarding after reconnecting the device or restarting ADB. Port 8000 remains reserved for the independent local REST API.

4. Open the app, select **Coursework API (test accounts)**, then **University REST API (USB)**. Enter your assigned student namespace and the appropriate approved test account username and password. The app uses `http://127.0.0.1:8002/comp2000/coursework/` and sets `Host: 10.240.72.28` for university requests. A normal browser opening the loopback URL without the required Host header is not a reliable connectivity test.

5. For the coursework demonstration, use the prepared Manager and Employee test accounts in the assigned student namespace. The demonstration usernames are `workspace_manager` and `workspace_employee`; university test passwords and the student namespace must be supplied separately through an approved private assessment channel if required. Do not publish them in the repository. For a different assigned namespace, initialise it only if required and use its own approved test accounts. Do not reinitialise an existing student database.

6. Manager: open Settings / User Management, read the user list, create an unused synthetic employee, retrieve its profile, edit it, verify the changed fields and delete the temporary account. Read the list again to verify removal. Do not import or sign in as the account intended for deletion. Employee: sign in separately, read the personal profile, create a regular meeting-room booking and verify that it remains visible after reopening the application and signing in again.

When finished, remove only the forwarding rules created for this demonstration (the Windows command requires administrator privileges):

```powershell
adb -d reverse --remove tcp:8002
netsh interface portproxy delete v4tov4 listenaddress=127.0.0.1 listenport=8002 protocol=tcp
```

## API contract and security limitations

Both account services use the following operations relative to their coursework base URL. The live university service differs from the original local test contract in its individual-user path key.

| Method | University endpoint | Local test endpoint |
|---|---|---|
| POST | `/create_student/{student_id}` | Same |
| POST | `/create_user/{student_id}` | Same |
| GET | `/read_all_users/{student_id}` | Same |
| GET | `/read_user/{student_id}/{username}` | `/read_user/{student_id}/{user_id}` |
| PUT | `/update_user/{student_id}/{username}` | `/update_user/{student_id}/{user_id}` |
| DELETE | `/delete_user/{student_id}/{username}` | `/delete_user/{student_id}/{user_id}` |

POST and PUT send `username`, `password`, `firstname`, `lastname`, `email`, `contact` and `usertype` as JSON. The live service returns a `users` array or a `user` object and provides a database-generated `_id`. University requests use `username` as the route key, while `_id` is retained as the stable identity for verification and local user references. Creation returns a success message; subsequent retrieval obtains the account record. Updating a disposable account and reading it back verified that the `_id` remained unchanged. A student database must be initialised before creating users; an empty list alone does not establish that the namespace has been initialised. The local server retains its `user_id` contract and separate validation assumptions.

The supplied service returns passwords and does not expose a dedicated login or token endpoint. The client compares disposable credentials and maps `admin` to Manager and `staff` or `student` to Employee; unsupported roles are rejected. This is test-only client-side verification, not server-enforced authentication or authorisation. The local server intentionally stores and returns synthetic plaintext passwords for contract compatibility. HTTP remains unencrypted at the application protocol level even when accessed through a VPN. Never expose the local server on a LAN or public network, use real credentials or personal data, or publish password-bearing responses. Production use requires HTTPS, secure password storage, and server-side authentication and authorisation.

## Architecture and local storage

| Layer | Responsibility |
|---|---|
| Presentation | Activities, dashboards, account screens and navigation |
| Service | Booking rules, role checks, transactional workflows |
| Repository | SQLite data access and parameterised queries |
| Model | User references, rooms, bookings, requests and history |
| API | HTTP requests, response handling and test account verification |
| Utility | Background execution and UI-thread result delivery |

Database and network operations use worker threads. Booking records are stored on the device rather than sent to the account API. Local Demo, Local REST API and University API use separate booking databases; API databases are also separated by student namespace. University Direct and University USB use the same university namespace database because they connect to the same account service.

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
| SQLite Foundation | 44/44 checks passed | Final combined build on physical Android tablet, 8 December 2026 |
| Booking Workflow | 25/25 checks passed | Final combined build on physical Android tablet, 8 December 2026 |
| Local HTTP contract | 35/35 checks passed | Local FastAPI server, 5 December 2026 |
| Live University API | 12/12 checks passed | PowerShell via university VPN, 7 December 2026 |
| Total | 116/116 recorded checks passed | Across the separate recorded suites and environments |

The final 69 Android checks cover schema creation, local CRUD, repositories, conflicts, role permissions, approval and cancellation, audit records, transaction rollback and persistence. Both suites were rerun successfully after the two university API adaptations. The local HTTP suite covers the six documented operations, response structure, invalid input, duplicates, namespace isolation, update read-back and deletion, using a temporary database and test port. The live university checks cover successful user listing, creation, retrieval, credential and account-type verification, generated identity, update read-back, stable identity and deletion cleanup. Student database initialisation was separately verified before the live regression run. The combined count is a summary of recorded checks, not a measurement of code coverage or proof of complete server-side security.

### Reproduce Android regression checks

Build the debug application and instrumentation APKs using the Gradle wrapper (`:app:assembleDebug :app:assembleDebugAndroidTest`). Install both APKs on the selected Android device, approving installation on the device. Do not clear application data. With exactly one authorised physical device connected, execute:

```bash
adb -d shell am instrument -w -r com.example.workspacev50.test/com.example.workspacev3.LayoutSmokeRunner
```

The expected successful output includes `PASS: 2/2 SQLite regression suites passed.`; the runner may also report `INSTRUMENTATION_CODE: -1` in raw output. The suites use isolated temporary SQLite databases.

### Reproduce local HTTP checks

After initial setup, run `local_api/run_http_tests.cmd`. Expected successful output: `PASS: 35/35 local HTTP contract checks passed.` The test process releases its resources before cleaning the temporary directory. The regular demonstration server and tablet data are unaffected.

### Reproduce live university checks

With the university VPN connected, use the live Swagger interface or a PowerShell HTTP client in your own assigned student namespace. Initialise the namespace only if required. Create a uniquely named disposable synthetic staff account, read its profile and list membership, record its `_id` without exposing its password, update its name and contact, read back the changed values and unchanged `_id`, then delete only that temporary account. Verify absence in the list. Do not run destructive operations against existing demonstration accounts or other student namespaces. These checks require authorised access to the university service; the local HTTP test script does not execute them.

### Device integration and database inspection

On 5 December 2026, the physical tablet accessed the local REST API in Manager and Employee modes. On 8 December 2026, both roles successfully signed in through University REST API (USB). Manager testing included account listing, creation, retrieval, editing, update read-back with unchanged database identity, deletion and list verification. Employee testing included personal profile retrieval and role-specific account navigation. A regular meeting-room booking was created for the university employee and remained visible after reopening the app and signing in again. Local REST API Manager sign-in and user listing were also checked after the updates, confirming the tested backward-compatible workflow. These manual checks complement the automated suites; they do not establish that every possible failure case or the tablet's direct university connection has been tested.

Android Studio Database Inspector on 4 December 2026 displayed the five application tables and successful integrity checks (`PRAGMA integrity_check` returned `ok`; `PRAGMA foreign_key_check` returned no rows). Restart persistence was also checked. Booking records remain on the Android device and are not stored in the university account service.

### Usability evaluation

A small task-based evaluation compared the final Assessment 1 Figma prototype with Workspace V5.0 on 4 December 2026, covering both roles. Findings and anonymised written observations are discussed in the report. The evaluation preceded the Local REST API update and did not test API account screens. No satisfaction questionnaire results were collected. Participants declined photography and recording.

## Version control and known limitations

- `main` retains the Assessment 1 implementation; `assessment-2` contains the Assessment 2 work.
- Live university CRUD and account verification were demonstrated on the tablet through USB forwarding and the authorised computer VPN. Direct tablet access was not verified; the local server remains a separate test environment.
- Test account verification and the supplied HTTP contract are not production security mechanisms. Production use requires HTTPS, server-side authentication and authorisation, and secure credential storage.
- Booking data is device-local. The manager's change-history entry could be made more discoverable. A larger usability evaluation would be needed for generalisation.
- Keep `local_api/.venv`, `local_api/data`, generated databases, logs, personal evaluation records, downloaded university specifications unless redistribution is permitted, and secrets out of version control. The supplied `local_api/.gitignore` excludes the server's main generated artifacts.

## Development assistance

Generative AI assistance was used in development, debugging, testing and documentation. Review the generated implementation and acknowledge the actual assistance in accordance with the module's academic integrity and generative AI requirements.
