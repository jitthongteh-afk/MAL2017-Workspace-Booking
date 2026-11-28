# V4.1 verification

## Completed in preparation environment

- JDK compiler syntax parsing for app, instrumentation and bootstrap Java sources (not Android API type checking).
- 33 resource XML files parsed, manifest parsed, Java/XML application resource references checked (no missing reference detected). Seven room JPEG files included; old ambient JPEG removed.
- 51 JVM business assertions passed using actual BookingRules and BookingStore with lightweight test doubles, including owner/room conflict, holds, cancellation, withdrawal, request approval, manager edit of pending/confirmed bookings, failed edit preserving previous data, owner immutability, edit history reload and next booking selection.
- ZIP integrity and required project file presence checked.

## Not verified

No Android SDK is installed here, so Android Gradle Sync, APK compilation, install, device tests, actual render quality, touch/hover and scrolling behavior have NOT been verified. The official Gradle wrapper JAR download was attempted but network DNS resolution failed. The included first-run bootstrap verifies and downloads the pinned official JAR on the user's machine. It is not an official wrapper binary. The glass is translucent material over procedural ambient spots, not true live background blur. The time marker updates on render, not continuously.

## Local acceptance checks

1. Open WorkspaceGlassV41 and choose Gradle JDK 17 or 21. Sync; build `:app:assembleDebug`; run the app. Confirm the new app label and package.
2. Log in as Employee and Manager in portrait and landscape. Verify visible content, fixed/collapsible rail or phone drawer, role-specific menu links.
3. Check black background with exactly three static spots, no image background. Verify room photos and right-hand Book buttons.
4. Next Booking: verify current reservation first, otherwise closest future reservation, one only. Cancelled/expired/rejected/ended reservations must not appear.
5. Select Date, Duration, Start and End; test wheel, +/- and calendar Apply. Check 08:00–18:00 and 30-minute increments. Test room details changing time and optional shorter duration confirmation.
6. Submit 1-hour meeting and seminar bookings at non-overlapping future times. Verify visible Confirmed/Pending Approval XML screens and matching saved records. Verify owner/room conflicts and pending hold.
7. Manager: verify seven rooms, day and week, scrolling, date quick jumps, room filter and current marker on today's date during office hours. Click free, booked and held blocks; test create, details and approval.
8. Edit a pending or confirmed future booking; confirm old slot releases only on success, new slot is reserved, employee sees Updated by Manager and reason/history; test rejected conflicting edit and blocked cancellation-pending edit. Reassign by cancelling and creating a separate booking.
9. Test red confirm cancellation, approve/reject, withdraw cancellation and request counts. Confirm history and local storage after logout/reopen.
10. Check every dialog in portrait/landscape, narrow-screen calendar/roller, search and Snackbar. Test on small phone and tablet. These are acceptance checks, not completed device test results.

The existing LayoutSmokeRunner can be run on a disposable emulator using `:app:installDebug` and `:app:installDebugAndroidTest`, then `adb shell am instrument -w com.example.workspacev41.test/com.example.workspacev3.LayoutSmokeRunner`. It tests login, role homes, base rules and both result screens; not executed here. JVM test doubles are not part of the APK.
