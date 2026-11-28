# Workspace V4.1 — Shared Office Space Booking Application

MAL2017 Assessment 1 | Native Android application (Java and XML)

Workspace is a high-fidelity coursework implementation of a shared office booking interface for Employees and Managers. It demonstrates room availability, reservations, approval workflows, conflict prevention and responsive navigation for five meeting rooms and two seminar rooms.

This is a standalone local demonstration. Accounts, bookings and approvals use local application data; there is no production authentication, company email verification, shared booking server or cross-device synchronisation.

## 1. Requirements

- Android Studio
- JDK 17 (recommended) or JDK 21
- Android SDK Platform 35 and required build tools
- Gradle 8.9 and Android Gradle Plugin 8.7.3
- An Android device or emulator
- Internet access for initial dependency downloads

## 2. Download and run

Clone the repository:

```bash
git clone https://github.com/jitthongteh-afk/MAL2017-Workspace-Booking.git
cd MAL2017-Workspace-Booking
```

Alternatively, extract the submitted source ZIP and open the project directory containing `settings.gradle` and `app/`.

1. Open the project in Android Studio.
2. Set the Gradle JDK to 17 (recommended) or 21.
3. Sync Gradle and install any requested SDK components.
4. Build the debug application using `:app:assembleDebug` or the Windows command below.
5. Select the `app` run configuration and run on a device or emulator.

```bat
gradlew.bat :app:assembleDebug
```

The installed application is **Workspace V4.1**, with application ID `com.example.workspacev41`. It uses separate demo storage and does not migrate data from previous versions.

**Gradle wrapper note:** The included wrapper JAR is a checksum-verifying bootstrap rather than the official Gradle wrapper JAR. Its source is included in `tools/bootstrap-src`. The official wrapper was not accessible in the original preparation environment. If necessary, configure Android Studio to use an existing local Gradle 8.9 distribution.

## 3. Demo accounts

| Role | Email | Password |
| --- | --- | --- |
| Employee | `employee@workspace.demo` | `Employee123!` |
| Manager | `manager@workspace.demo` | `Manager123!` |

These credentials are for the local coursework demonstration only. The sign-in and registration interfaces include password visibility controls. Employee registration is local and does not verify company email ownership.

## 4. Main features

### Employee

- Search available rooms by date, time, duration and room type.
- View room details, illustrative facilities and selectable availability slots.
- Review bookings and receive immediate confirmation or a pending approval status.
- View personal reservations, the next booking and booking history.
- Request cancellation and withdraw an outstanding cancellation request.

### Manager

- View day and week room schedules with booked, vacant and held states.
- Create bookings for the manager or on behalf of an employee.
- Check availability and review, approve or reject employee requests.
- Edit eligible future bookings and retain the previous and updated booking details.
- Manage and cancel existing reservations.

### Responsive interface

The application uses a dark glass-style interface, labelled booking states, confirmation dialogs and transient feedback messages. Narrow screens use overlay navigation; wider screens use a collapsible navigation rail. The weekly schedule adapts to the available screen width. Seven room photographs and the listed facilities are illustrative demonstration assets.

## 5. Booking rules

| Rule | Behaviour |
| --- | --- |
| Booking hours | 08:00–18:00, with 30-minute intervals. |
| Standard employee booking | Meeting room reservations of up to two hours are confirmed immediately after validation. |
| Special employee booking | Seminar rooms and meeting room reservations longer than two hours require manager approval. |
| Conflict prevention | Overlapping reservations for the same room or beneficiary are rejected. Adjacent time intervals are permitted. |
| Pending approval | The requested room is temporarily held until the request is resolved or expires. |
| Cancellation | The room remains reserved while cancellation is awaiting approval. The employee may withdraw the request before a decision. |
| Manager booking | Managers can directly confirm valid bookings for themselves or employees. |
| Manager editing | Eligible future confirmed or pending bookings may be edited without changing the beneficiary. Outstanding cancellation requests must be resolved first. Successful edits confirm the updated reservation and retain a change record. |

## 6. Suggested demonstration

Use a future date with available time slots. Existing local demo data may affect availability.

1. Sign in as Employee and search for a meeting room for one hour. Review and confirm the booking, then check My Bookings.
2. Request an available seminar room and check that the result shows Pending Approval.
3. Request cancellation of an eligible confirmed booking and demonstrate the pending state or withdrawal action.
4. Try an overlapping booking and inspect the conflict feedback.
5. Sign out and sign in as Manager on the same installation. Review the employee request, inspect the schedule, create a proxy booking and edit an eligible booking.
6. Rotate the device between portrait and landscape to inspect the responsive layout.

## 7. Project structure

```text
app/
  src/main/java/com/example/workspacev3/   Java activities and booking logic
  src/main/res/                           XML layouts, icons, styles and room images
  src/androidTest/                        Android layout smoke-test source
gradle/wrapper/                           Gradle bootstrap and configuration
tools/bootstrap-src/                      Bootstrap Java source
tools/jvm-tests/                          JVM booking-rule test source
README.md                                 Project overview and run instructions
VERIFICATION.md                           Development verification notes
```

The Java source namespace retains `com.example.workspacev3`; the application ID is `com.example.workspacev41`.

## 8. Verification and limitations

See [VERIFICATION.md](VERIFICATION.md) for the original development verification record and its test scope. The coursework report contains subsequent device screenshots of representative employee and manager interactions, including portrait and landscape views. These screenshots are not an exhaustive automated test report.

Request expiry and the schedule's current-time marker are evaluated when screens render; there is no background booking server. Data is not synchronised between devices. This application is intended for coursework demonstration, not operational workplace deployment.

## 9. Repository

[GitHub — MAL2017-Workspace-Booking](https://github.com/jitthongteh-afk/MAL2017-Workspace-Booking)

The repository contains the Android Studio project and supporting build and test source. If repository access is restricted, use the submitted source ZIP or request access from the repository owner.
