# Workspace V4.1 - Verification Record

MAL2017 Assessment 1 | Native Android coursework demonstration (Java and XML)

## 1. Preparation-environment checks

The original development verification record reports the following checks:

- JDK compiler syntax parsing of application, instrumentation and bootstrap Java sources. This was not Android API type checking.
- Parsing of 33 resource XML files and the manifest, with no missing Java/XML resource references detected at that stage. Seven room JPEG files were included and the old ambient JPEG was removed.
- 51 JVM business assertions passed using BookingRules and BookingStore with lightweight test doubles. Coverage included owner and room conflicts, temporary holds, cancellation, withdrawal, request approval, manager edits of pending and confirmed bookings, failed edits preserving the original reservation, owner immutability, edit history reload and next-booking selection.
- ZIP integrity and required project file presence were checked for the original package.

These checks relate to the preparation-stage project. They are not a fresh automated test run of the final repository after subsequent changes.

## 2. Local device evidence

Representative screenshots captured on 27 November 2026 show Workspace V4.1 running on an Android device in portrait and landscape orientations. The following observations are supported by the supplied screenshots or the reported local interaction, rather than a new automated test run.

| Feature | Observed evidence |
| --- | --- |
| Sign-in and navigation | Employee and Manager screens and distinct role-specific menus were displayed. |
| Password visibility | The eye control is visible on the sign-in screen; the user reported that the password visibility patch worked. Registration visibility was not separately evidenced by screenshots. |
| Employee room search | Date, time, duration, room-type filtering, available-room cards and a room availability grid were displayed. |
| Instant booking | Meeting Room 1, 28 November, 10:00-11:00: confirmation screen and matching confirmed booking record. |
| Special booking | Seminar Room 1, 28 November, 11:30-13:30: approval-required review, pending result and matching pending booking record. |
| Cancellation request | Seminar Room 1, booking BK-1002: cancellation confirmation dialog and Cancellation Pending status. |
| Cancellation withdrawal | A separate booking, BK-3003 (Meeting Room 2), displayed Confirmed with the feedback message "Cancellation request withdrawn". |
| Employee time conflict | An overlapping personal booking attempt displayed "You already have a booking at this time. Choose another time." |
| Manager scheduling | Day schedule displayed room rows, named booking blocks and the vacant/booked/held legend. |
| Manager proxy booking | Meeting Room 2, 29 November, 08:00-09:00: booking for Employee Demo, confirmation and matching management-list record. |
| Manager booking edit | Booking BK-1003 retained Alex Tan as beneficiary while changing from Meeting Room 3, 11:00-12:00, to Meeting Room 5, 08:00-09:00 on 28 November. The resulting confirmed booking displayed the previous and updated details. |
| Manager requests | Special booking and cancellation request details and approval confirmation dialogs were displayed. Final approval and rejection outcomes were not established for these specific requests by the supplied screenshots. |
| Responsive layout | Actual portrait and landscape screens were captured, including sign-in and role-specific workflows. A separate narrow-phone device test is not established by these screenshots. |

The screenshots demonstrate selected local interactions. They do not establish exhaustive device testing, production authentication, cross-device synchronisation or server-side enforcement.

## 3. Remaining acceptance checks

The following are useful checks for an examiner or future development. They are not claimed as completed final-build device tests:

- Confirm Android Studio Gradle Sync and a clean `:app:assembleDebug` build from a fresh checkout or the final source ZIP. The preparation environment had no Android SDK; the subsequent device screenshots establish that the app ran locally, but no separate clean-build log is included here.
- Test a same-room conflict involving different beneficiaries, temporary room holds, request expiry, adjacent time intervals and all booking-rule boundaries. Room conflicts and holds were covered by the original JVM checks, not independently established by the supplied final device screenshots.
- Verify manager approval and rejection outcomes, including cancellation approval releasing a room, and request counts after each decision.
- Test the complete day/week schedule, date jumps, room filtering, scrolling and time marker; verify all seven room rows.
- Verify calendar and time selectors, duration changes, shorter-slot confirmation, next-booking selection and the 08:00-18:00 operating hours with 30-minute increments.
- Check pending-booking edits, conflicting edits, blocked edits during cancellation review, old-slot release and persistence of booking history after logout and reopening.
- Verify the registration password visibility control and test narrow-phone layouts, dialogs and navigation as well as tablet layouts.

## 4. Build and instrumentation notes

Use Gradle JDK 17 (recommended) or 21, Gradle 8.9, Android Gradle Plugin 8.7.3 and Android SDK Platform 35. See [README.md](README.md) for setup and demonstration accounts.

The original preparation environment could not retrieve the official Gradle wrapper JAR because DNS resolution failed. The included wrapper is a custom checksum-verifying bootstrap, not the official wrapper binary. Its source is included under `tools/bootstrap-src`. Initial dependency downloads require network access.

The existing LayoutSmokeRunner can be executed on a disposable emulator after building and installing the app and instrumentation package:

```bat
gradlew.bat :app:installDebug :app:installDebugAndroidTest
adb shell am instrument -w com.example.workspacev41.test/com.example.workspacev3.LayoutSmokeRunner
```

The runner covers sign-in, role home screens, base rules and booking-result screens. Its execution on the final build is not recorded here. JVM test doubles are not included in the application APK.

## 5. Implementation limitations

- Accounts, room reservations and approvals use local demonstration data, not a production booking service or company authentication system.
- No company email verification or cross-device synchronisation is provided.
- Expiry and the current-time marker are evaluated when relevant screens render; no background server is provided.
- The glass-style material uses translucent surfaces over a procedural ambient background, not real-time backdrop blur. Room images and facilities are illustrative.

See the coursework report for representative device screenshots. This verification record distinguishes preparation-stage checks, observed device interactions and remaining acceptance checks.
