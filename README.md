# Workspace Glass V4.1 — independent Android Studio project

Java/XML coursework demonstration for Employee and Manager. Extract the entire `WorkspaceGlassV41` folder and open it in Android Studio. No previous project is needed. All accounts, reservations and approvals are local simulations; no real company authentication, email or booking server is provided.

## Build and launch

1. Open the project directory containing `settings.gradle` and `app/`.
2. Set Gradle JDK to 17 (recommended) or 21, not 25. Use Gradle 8.9 and AGP 8.7.3.
3. Sync and install SDK Platform 35 / requested build tools if needed. Initial downloads require internet access. The provided wrapper JAR is a checksum-verifying bootstrap, not the official Gradle wrapper JAR; its source is included in `tools/bootstrap-src`. The official download was not accessible in the preparation environment. A local Gradle 8.9 distribution can also be selected in Android Studio if already installed.
4. Run `:app:assembleDebug`, then select the `app` run configuration and a device. The installed app is **Workspace V4.1**, application ID `com.example.workspacev41` (separate demo storage; no old data migration).

## Demo sign-in

| Role | Email | Password |
|---|---|---|
| Employee | employee@workspace.demo | Employee123! |
| Manager | manager@workspace.demo | Manager123! |

## V4.1 changes

- Static native Canvas background, black base and three radial blue/purple light spots, no background photo. Seven illustrative room photos remain. 5% white glass fills (95% transparent), fine borders and darker navigation/modal surfaces. This simulates glass; no live backdrop blur.
- Employee Next Booking displays one ongoing or nearest future occupying booking. Room card photo left, details middle, outlined Book at right. Room details show illustrative facilities and a selectable daily availability grid. If only a shorter continuous interval is available, the employee must accept before duration is changed.
- Booking result remains an independent native XML Activity for confirmed and pending outcomes. Booking date/duration/start/end remain linked. Duration has +/- controls plus a direct list; time uses a 30-minute wheel; date uses a monthly calendar, Today/Tomorrow and Apply.
- Manager Day and Week schedules show continuous booked/held blocks with owner names, fixed room-name column and header within the table viewport, date jump, Today, time marker at render time, room-type filter. Phone Week selects one day; wide/landscape Week scrolls across all 140 half-hour columns. Tap vacant to create a 30-minute booking, booked to view details, held to review the request.
- Manager edit allows future Confirmed and Pending Approval bookings without an outstanding cancellation request. Room/date/time can change; owner cannot. Successful edit immediately confirms the booking, closes a pending special request, releases the old slot, and stores the prior/new details and optional reason. Failed edits leave the original reservation intact. To change owner, cancel and make a separate new booking.
- New grouped Employee/Manager menus: overlay on phones and fixed collapsible navigation on wide/landscape windows. Requests show dynamic counts. Searchable employee selector supports demo employees and locally registered employee accounts.
- Shared dark confirmation panels and selection sheets, darker than ordinary glass. Phone selections open at bottom; wide selections and confirmations open centrally. Bottom transient status messages, light button hover/press feedback and page transitions; red outline cancellation entry and solid red confirmation.

The booking rules, hold, cancellation withdrawal and expiration behavior remain unchanged except for the new manager edit workflow. Expiry and the current-time marker are evaluated when screens render; there is no background server. Room facilities and images are demonstration assets.

See VERIFICATION.md for exactly what has and has not been tested.
