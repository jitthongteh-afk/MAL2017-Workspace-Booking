package com.example.workspacev3.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import com.example.workspacev3.model.Booking;
import com.example.workspacev3.model.BookingHistory;
import com.example.workspacev3.model.Request;
import com.example.workspacev3.model.UserReference;
import com.example.workspacev3.repository.BookingHistoryRepository;
import com.example.workspacev3.repository.BookingRepository;
import com.example.workspacev3.repository.RequestRepository;
import com.example.workspacev3.repository.UserReferenceRepository;
import com.example.workspacev3.service.BookingService;
import com.example.workspacev3.service.BookingServiceException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Isolated workflow tests. Generated with assistance from OpenAI ChatGPT. */
public final class BookingWorkflowSmokeTest {
    private BookingWorkflowSmokeTest() { }
    private static LocalTime t(int hour) { return LocalTime.of(hour, 0); }
    private static void check(boolean passed, String label, StringBuilder report) {
        if (!passed) throw new AssertionError(label);
        report.append("PASS | ").append(label).append('\n');
    }
    private static void checkDenial(Runnable work, String message, String label,
                                    StringBuilder report) {
        try {
            work.run();
        } catch (BookingServiceException denial) {
            if (!message.equals(denial.getMessage())) {
                throw new AssertionError(label + ": unexpected denial: " + denial.getMessage(), denial);
            }
            report.append("PASS | ").append(label).append('\n');
            return;
        }
        throw new AssertionError(label + ": operation succeeded");
    }

    public static String run(Context context) {
        String name = "workspace_workflow_" + UUID.randomUUID() + ".db";
        DatabaseHelper helper = new DatabaseHelper(context, name);
        StringBuilder report = new StringBuilder();
        try {
            UserReferenceRepository users = new UserReferenceRepository(helper);
            BookingRepository bookings = new BookingRepository(helper);
            RequestRepository requests = new RequestRepository(helper);
            BookingHistoryRepository history = new BookingHistoryRepository(helper);
            BookingService service = new BookingService(helper);
            long employee = users.createUserReference(null,"Employee Test","e@example.com",UserReference.ROLE_EMPLOYEE);
            long manager = users.createUserReference(null,"Manager Test","m@example.com",UserReference.ROLE_MANAGER);
            long second = users.createUserReference(null,"Second Employee","s@example.com",UserReference.ROLE_EMPLOYEE);
            LocalDate date = LocalDate.now().plusDays(3);
            Booking regular = service.submit(employee,employee,1,date,t(9),t(10));
            check(regular.isConfirmed() && bookings.findById(regular.getBookingId()).isConfirmed(),"Employee regular booking confirmed",report);
            checkDenial(() -> service.submit(second, second, 1, date, t(9), t(10)),
                    "This room is unavailable.", "Room overlap rejected", report);
            checkDenial(() -> service.submit(employee, employee, 2, date, t(9), t(10)),
                    "You or the selected employee already have a booking at this time.",
                    "Owner overlap rejected", report);
            Booking adjacent = service.submit(employee,employee,1,date,t(10),t(11));
            check(adjacent.isConfirmed(),"Adjacent booking accepted",report);
            checkDenial(() -> service.submit(employee, second, 3, date, t(12), t(13)),
                    "You cannot book for this user.", "Employee proxy booking denied", report);
            Booking special = service.submit(employee,employee,6,date,t(14),t(15));
            Request approval = requests.findPendingRequest(special.getBookingId(),Request.TYPE_SPECIAL);
            check(special.isPending() && approval != null,"Special booking creates pending request",report);
            checkDenial(() -> service.decide(employee, approval.getRequestId(), true),
                    "Manager access is required.", "Employee approval denied", report);
            service.decide(manager,approval.getRequestId(),true);
            check(bookings.findById(special.getBookingId()).isConfirmed() && requests.findById(approval.getRequestId()).isApproved(),"Manager approval updates both records",report);
            checkDenial(() -> service.decide(manager, approval.getRequestId(), true),
                    "This request is no longer pending.", "Duplicate approval denied", report);
            service.requestCancellation(employee,regular.getBookingId());
            Request cancellation = requests.findPendingRequest(regular.getBookingId(),Request.TYPE_CANCELLATION);
            check(cancellation != null && bookings.hasRoomConflict(1,date,t(9),t(10),null),"Pending cancellation preserves room hold",report);
            checkDenial(() -> service.requestCancellation(employee, regular.getBookingId()),
                    "Cancellation already pending.", "Duplicate cancellation denied", report);
            final String firstCancellationId = cancellation.getRequestId();
            checkDenial(() -> service.withdraw(second, firstCancellationId),
                    "You cannot withdraw this request.", "Other employee cannot withdraw request", report);
            service.withdraw(employee,cancellation.getRequestId());
            check(bookings.findById(regular.getBookingId()).isConfirmed() && Request.STATUS_WITHDRAWN.equals(requests.findById(cancellation.getRequestId()).getStatus()),"Cancellation withdrawal preserves booking",report);
            service.requestCancellation(employee,regular.getBookingId());
            Request rejectedCancellation = requests.findPendingRequest(
                    regular.getBookingId(), Request.TYPE_CANCELLATION);
            check(rejectedCancellation != null, "Cancellation can be requested again after withdrawal", report);
            service.decide(manager, rejectedCancellation.getRequestId(), false);
            check(requests.findById(rejectedCancellation.getRequestId()).isRejected()
                            && bookings.findById(regular.getBookingId()).isConfirmed()
                            && bookings.hasRoomConflict(1, date, t(9), t(10), null),
                    "Rejected cancellation preserves the booking and room hold", report);

            service.requestCancellation(employee, regular.getBookingId());
            Request approvedCancellation = requests.findPendingRequest(
                    regular.getBookingId(), Request.TYPE_CANCELLATION);
            check(approvedCancellation != null, "Cancellation can be requested again after rejection", report);
            service.decide(manager, approvedCancellation.getRequestId(), true);
            check(bookings.findById(regular.getBookingId()).isCancelled() && !bookings.hasRoomConflict(1,date,t(9),t(10),null),"Approved cancellation releases room",report);
            Booking proxy = service.submit(manager,second,3,date,t(11),t(12));
            Booking savedProxy = bookings.findById(proxy.getBookingId());
            check(savedProxy != null && savedProxy.isConfirmed() && savedProxy.getOwnerUserId() == second
                            && savedProxy.getCreatedByUserId() == manager,
                    "Manager proxy booking preserves owner and creator", report);
            checkDenial(() -> service.edit(employee, proxy.getBookingId(), 4, date, t(12), t(13), "Denied"),
                    "Manager access is required.", "Employee edit denied", report);
            service.edit(manager,proxy.getBookingId(),4,date,t(12),t(13),"Room maintenance");
            Booking edited = bookings.findById(proxy.getBookingId());
            List<BookingHistory> changes = history.getHistoryByBooking(proxy.getBookingId());
            check(edited.getRoomId() == 4 && edited.getOwnerUserId() == second
                            && edited.getCreatedByUserId() == manager && !changes.isEmpty(),
                    "Manager edit preserves identity and writes audit", report);
            BookingHistory change = changes.get(0);
            check(change.isEdit() && Integer.valueOf(3).equals(change.getOldRoomId())
                            && Integer.valueOf(4).equals(change.getNewRoomId())
                            && change.getChangedByUserId() == manager
                            && "Room maintenance".equals(change.getReason()),
                    "Edit audit records the manager, both rooms and reason", report);
            checkDenial(() -> service.cancel(second, proxy.getBookingId()),
                    "Manager access is required.", "Employee direct cancellation denied", report);
            service.cancel(manager,proxy.getBookingId());
            check(bookings.findById(proxy.getBookingId()).isCancelled(),"Manager cancellation recorded",report);
            // A special booking inserts both the booking and the request before writing its audit.
            SQLiteDatabase db = helper.getWritableDatabase();
            int bookingCount = bookings.getAllBookings().size();
            int requestCount = requests.getAllRequests().size();
            int historyCount = history.getAllHistory().size();
            db.execSQL("CREATE TRIGGER test_history_failure BEFORE INSERT ON booking_history BEGIN SELECT RAISE(ABORT, 'Test audit failure'); END");
            boolean failed = false;
            try { service.submit(employee, employee, 7, date, t(16), t(17)); }
            catch (SQLiteException failure) {
                if (failure.getMessage() == null || !failure.getMessage().contains("Test audit failure")) {
                    throw failure;
                }
                failed = true;
            }
            finally { db.execSQL("DROP TRIGGER test_history_failure"); }
            check(failed && bookings.getAllBookings().size() == bookingCount
                            && requests.getAllRequests().size() == requestCount
                            && history.getAllHistory().size() == historyCount,
                    "Audit failure rolls back both the booking and its special request", report);

            helper.close();
            helper = new DatabaseHelper(context, name);
            Booking reopenedBooking = new BookingRepository(helper).findById(regular.getBookingId());
            Request reopenedRequest = new RequestRepository(helper).findById(approvedCancellation.getRequestId());
            List<BookingHistory> reopenedAudit =
                    new BookingHistoryRepository(helper).getHistoryByBooking(proxy.getBookingId());
            check(reopenedBooking != null && reopenedBooking.isCancelled()
                            && reopenedRequest != null && reopenedRequest.isApproved()
                            && !reopenedAudit.isEmpty() && reopenedAudit.get(0).isCancellation()
                            && reopenedAudit.get(0).getChangedByUserId() == manager,
                    "Cancelled booking, approval and manager audit persist after reopening", report);
            report.append("PASS: All SQLite workflow checks passed.\n");
            return report.toString();
        } finally { helper.close(); context.deleteDatabase(name); }
    }
}
