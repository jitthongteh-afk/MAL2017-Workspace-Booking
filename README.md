# Workspace V5.0 – Shared Office Space Booking Application

## 1. Project Overview

Workspace V5.0 is an Android application developed for MAL2017 – Software Engineering 2, Assessment 2. It extends the Assessment 1 interface design into a functional room booking application for employees and managers.

The application integrates local SQLite data storage, booking management, role-based application control and a coursework REST API client.

## 2. Application Features

### Employee

- View meeting and seminar room availability.
- Create standard room bookings.
- Submit special booking requests.
- View personal bookings and booking status.
- Submit cancellation requests.
- Withdraw pending requests.
- Receive booking confirmation and conflict feedback.
- Access profile management in Coursework API Mode.

### Manager

- View daily and weekly room schedules.
- View all seven available rooms.
- Create bookings on behalf of employees.
- Approve or reject special booking requests.
- Approve or reject cancellation requests.
- Modify and cancel existing bookings.
- Review booking history and audit records.
- Access remote user management in Coursework API Mode.

## 3. Development Environment

| Component | Technology |
|---|---|
| Programming Language | Java 11 |
| IDE | Android Studio |
| Java Development Kit | JDK 17 |
| Android Gradle Plugin | 8.7.3 |
| Gradle | 8.9 |
| Compile SDK | API 35 |
| Target SDK | API 34 |
| Minimum SDK | API 26 |
| Local Database | SQLite |
| Remote Communication | HTTP REST API |
| Version Control | Git and GitHub |
| Application ID | com.example.workspacev50 |
| Version | 5.0 |

## 4. Installation and Execution

1. Clone the repository or extract the submitted source code archive.
2. Select the `assessment-2` branch when using Git.
3. Open the project root directory in Android Studio.
4. Configure the Android SDK and JDK 17 if required.
5. Synchronise the Gradle project.
6. Connect an Android device or start a compatible Android emulator.
7. Select the `app` run configuration.
8. Click Run to install and launch the application.

The application supports Local Demo Mode without requiring access to the university network.

## 5. Local Demonstration Accounts

| Role | Email | Password |
|---|---|---|
| Employee | employee@workspace.demo | Employee123! |
| Manager | manager@workspace.demo | Manager123! |

These accounts are demonstration credentials and must not be used as production authentication credentials.

## 6. Application Architecture

The application separates presentation, business logic, data access and remote communication responsibilities.

| Layer | Responsibility |
|---|---|
| Presentation | Activities, dashboards, navigation and user interaction |
| Service | Booking rules, role permissions and transactional workflows |
| Repository | SQLite queries and database operations |
| Model | User references, rooms, bookings, requests and audit history |
| API | Remote user operations and coursework account verification |
| Utility | Background execution and thread management |

Database and network operations are executed on worker threads to reduce blocking of the Android user interface.

## 7. Local Database

The application uses SQLite to store booking information.

The local demonstration database is named `workspace_booking.db`.

| Table | Purpose |
|---|---|
| user_references | Local user identities and role information |
| rooms | Meeting and seminar room details |
| bookings | Booking ownership, dates, times and status |
| requests | Special booking and cancellation requests |
| booking_history | Audit records of booking operations |

Primary keys, foreign keys, unique constraints and database transactions support relational integrity and consistent booking operations.

Booking conflicts are checked before reservations are created or modified.

## 8. Coursework REST API

The coursework API is available through the university network.

Base URL:

`http://10.240.72.69/comp2000/coursework/`

Swagger documentation:

`http://10.240.72.69/comp2000/coursework/docs#/`

The application includes client implementations for the following operations:

| Method | Endpoint |
|---|---|
| POST | /create_student/{student_id} |
| POST | /create_user/{student_id} |
| GET | /read_all_users/{student_id} |
| GET | /read_user/{student_id}/{user_id} |
| PUT | /update_user/{student_id}/{user_id} |
| DELETE | /delete_user/{student_id}/{user_id} |

The coursework API does not provide a dedicated token-based authentication endpoint. Coursework account verification is therefore limited to the documented test environment and should not be regarded as production-grade authentication.

Only disposable test credentials should be used because the supplied API uses unencrypted HTTP.

### Current API Testing Limitation

As of 4 December 2026, the University of Plymouth Student VPN connects successfully, but connections to the coursework API server on TCP port 80 time out.

The remote API client has been implemented, but successful live CRUD operations and remote authentication have not yet been verified against the university server.

Local booking functionality remains available independently of the remote API.

## 9. Testing

The application has been tested on a physical Xiaomi Android tablet.

### Automated Regression Testing

| Test Suite | Passed Checks |
|---|---:|
| SQLite Foundation Tests | 44/44 |
| Booking Workflow Tests | 25/25 |
| Total | 69/69 |

The instrumentation tests cover database creation, CRUD operations, foreign key constraints, booking conflicts, role permissions, approval workflows, cancellation, transaction rollback and data persistence.

The tests use isolated temporary databases to avoid modifying existing demonstration booking records.

### Running the Instrumentation Tests

Build the debug application and Android test APKs using Gradle, install both APKs on the selected Android device, and execute:

```bash
adb shell am instrument -w -r com.example.workspacev50.test/com.example.workspacev3.LayoutSmokeRunner
```

The successful regression output includes:

```text
PASS: 2/2 SQLite regression suites passed.
INSTRUMENTATION_CODE: -1
```

### Database Verification

Android Studio Database Inspector was used to examine room, booking, request and audit records.

The SQLite integrity check returned `ok`, and the foreign key check returned no violations.

### Usability Evaluation

A small-scale summative usability evaluation compared the final Assessment 1 prototype with Workspace V5.0 using two participants and tasks covering both user roles.

The anonymised evaluation records and findings are discussed in the implementation report.

## 10. Git Version Control

The repository maintains separate branches for the two assessments.

- `main` – Assessment 1.
- `assessment-2` – Workspace V5.0 implementation.

The Assessment 2 branch records application configuration, SQLite and API implementation, regression testing and supporting documentation.

## 11. Known Limitations and Future Improvements

- Live remote API verification remains dependent on university server accessibility.
- Local booking records are not synchronised across separate devices.
- The coursework authentication mechanism is not suitable for production deployment.
- Booking change history could be made more prominent in the manager interface.
- Further usability testing with a larger participant group is recommended.

## 12. Development Assistance

Generative AI assistance was used during development, debugging, testing and documentation preparation. Relevant assistance must be acknowledged in accordance with the module's academic integrity and generative AI requirements.