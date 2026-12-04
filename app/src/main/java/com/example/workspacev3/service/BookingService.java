package com.example.workspacev3.service;

import android.database.sqlite.SQLiteDatabase;
import com.example.workspacev3.BookingRules;
import com.example.workspacev3.database.DatabaseHelper;
import com.example.workspacev3.model.Booking;
import com.example.workspacev3.model.BookingHistory;
import com.example.workspacev3.model.Request;
import com.example.workspacev3.model.Room;
import com.example.workspacev3.model.UserReference;
import com.example.workspacev3.repository.*;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Transactional local booking workflows. All calls belong on the database worker.
 * Actor IDs must come from an authenticated application session; these checks are
 * local application controls, not server-side authorisation.
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class BookingService {
    private final DatabaseHelper helper;
    private final RoomRepository rooms;
    private final UserReferenceRepository users;
    private final BookingRepository bookings;
    private final RequestRepository requests;
    private final BookingHistoryRepository history;

    public BookingService(DatabaseHelper helper) {
        this.helper = helper;
        rooms = new RoomRepository(helper);
        users = new UserReferenceRepository(helper);
        bookings = new BookingRepository(helper);
        requests = new RequestRepository(helper);
        history = new BookingHistoryRepository(helper);
    }

    private <T> T transaction(Supplier<T> operation) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            T result = operation.get();
            db.setTransactionSuccessful();
            return result;
        } finally { db.endTransaction(); }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new BookingServiceException(message);
    }

    private UserReference actor(long id) {
        UserReference user = users.findByLocalId(id);
        check(user != null, "User reference is unavailable.");
        return user;
    }

    private UserReference manager(long id) {
        UserReference user = actor(id);
        check(user.isManager(), "Manager access is required.");
        return user;
    }

    private Booking booking(String id) {
        Booking value = bookings.findById(id);
        check(value != null, "Booking not found.");
        return value;
    }

    private Request pending(String id) {
        Request value = requests.findById(id);
        check(value != null && value.isPending(), "This request is no longer pending.");
        return value;
    }

    private static void future(Booking value) {
        check(BookingRules.futureSlot(value.getBookingDate(), value.getStartTime(), LocalDateTime.now()),
                "This booking has already started.");
    }

    private Room availableRoom(int id, long owner, LocalDate date, LocalTime start,
                               LocalTime end, String excludedId) {
        Room room = rooms.findById(id);
        check(room != null && room.isActive(), "Choose an active room.");
        check(BookingRules.validTimes(start, end), "Select a time between 08:00 and 18:00 in 30-minute steps.");
        check(BookingRules.futureSlot(date, start, LocalDateTime.now()), "Select a future time.");
        check(!bookings.hasRoomConflict(id, date, start, end, excludedId), "This room is unavailable.");
        check(!bookings.hasOwnerConflict(owner, date, start, end, excludedId),
                "You or the selected employee already have a booking at this time.");
        return room;
    }

    private static boolean special(Room room, LocalTime start, LocalTime end) {
        return room.isSeminar() || Duration.between(start, end).toMinutes() > 120;
    }

    private static String id(String prefix) { return prefix + UUID.randomUUID(); }

    /** Expire pending requests at their booking start; cancellation expiry preserves the booking. */
    private boolean expireInsideTransaction() {
        boolean changed = false;
        LocalDateTime now = LocalDateTime.now();
        for (Request request : requests.getPendingRequests()) {
            Booking value = booking(request.getBookingId());
            if (value.getBookingDate().atTime(value.getStartTime()).isAfter(now)) continue;
            check(requests.resolveRequest(request.getRequestId(), Request.STATUS_EXPIRED, null), "Request state changed.");
            if (request.isSpecialRequest() && value.isPending()) {
                check(bookings.updateStatus(value.getBookingId(), Booking.STATUS_EXPIRED), "Booking state changed.");
            }
            changed = true;
        }
        return changed;
    }

    public boolean processExpiries() { return transaction(this::expireInsideTransaction); }

    public Booking submit(long actorId, long ownerId, int roomId, LocalDate date,
                          LocalTime start, LocalTime end) {
        return transaction(() -> {
            expireInsideTransaction();
            UserReference caller = actor(actorId);
            UserReference owner = actor(ownerId);
            check(caller.isManager() || (caller.isEmployee() && actorId == ownerId), "You cannot book for this user.");
            check(actorId == ownerId || owner.isEmployee(), "Select an employee for a proxy booking.");
            Room room = availableRoom(roomId, ownerId, date, start, end, null);
            boolean special = special(room, start, end);
            boolean needsApproval = caller.isEmployee() && special;
            Booking value = bookings.createBooking(id("BK-"), roomId, ownerId, actorId, date, start, end,
                    needsApproval ? Booking.STATUS_PENDING : Booking.STATUS_CONFIRMED, special);
            if (needsApproval) requests.createRequest(id("RQ-"), value.getBookingId(), actorId, Request.TYPE_SPECIAL);
            history.recordChange(actorId, BookingHistory.ACTION_CREATE, null, value, null);
            return value;
        });
    }

    public void requestCancellation(long actorId, String bookingId) {
        transaction(() -> {
            expireInsideTransaction();
            UserReference caller = actor(actorId);
            Booking value = booking(bookingId);
            check(caller.isEmployee() && value.getOwnerUserId() == actorId && value.isConfirmed(),
                    "This booking cannot be cancelled here.");
            future(value);
            check(!requests.hasPendingRequest(bookingId, Request.TYPE_CANCELLATION), "Cancellation already pending.");
            requests.createRequest(id("RQ-"), bookingId, actorId, Request.TYPE_CANCELLATION);
            return null;
        });
    }

    public void withdraw(long actorId, String requestId) {
        transaction(() -> {
            expireInsideTransaction();
            UserReference caller = actor(actorId);
            Request request = pending(requestId);
            Booking before = booking(request.getBookingId());
            check(caller.isEmployee() && request.getRequestedByUserId() == actorId && before.getOwnerUserId() == actorId,
                    "You cannot withdraw this request.");
            future(before);
            check(request.isSpecialRequest() ? before.isPending() : before.isConfirmed(), "Booking state changed.");
            check(requests.resolveRequest(requestId, Request.STATUS_WITHDRAWN, actorId), "Request state changed.");
            if (request.isSpecialRequest()) check(bookings.updateStatus(before.getBookingId(), Booking.STATUS_WITHDRAWN), "Booking state changed.");
            history.recordChange(actorId, BookingHistory.ACTION_WITHDRAW, before, booking(before.getBookingId()), request.getRequestType());
            return null;
        });
    }

    public void decide(long actorId, String requestId, boolean approve) {
        transaction(() -> {
            manager(actorId);
            expireInsideTransaction();
            Request request = pending(requestId);
            Booking before = booking(request.getBookingId());
            future(before);
            check(request.isSpecialRequest() ? before.isPending() : before.isConfirmed(), "Booking state changed.");
            if (approve && request.isSpecialRequest()) {
                availableRoom(before.getRoomId(), before.getOwnerUserId(), before.getBookingDate(),
                        before.getStartTime(), before.getEndTime(), before.getBookingId());
            }
            String next = request.isSpecialRequest() ? (approve ? Booking.STATUS_CONFIRMED : Booking.STATUS_REJECTED)
                    : (approve ? Booking.STATUS_CANCELLED : Booking.STATUS_CONFIRMED);
            check(bookings.updateStatus(before.getBookingId(), next), "Booking state changed.");
            check(requests.resolveRequest(requestId, approve ? Request.STATUS_APPROVED : Request.STATUS_REJECTED, actorId), "Request state changed.");
            history.recordChange(actorId, approve ? BookingHistory.ACTION_APPROVE : BookingHistory.ACTION_REJECT,
                    before, booking(before.getBookingId()), request.getRequestType());
            return null;
        });
    }

    public void edit(long actorId, String bookingId, int roomId, LocalDate date,
                     LocalTime start, LocalTime end, String reason) {
        transaction(() -> {
            manager(actorId);
            expireInsideTransaction();
            Booking before = booking(bookingId);
            future(before);
            check(before.occupiesSlot(), "This booking cannot be edited.");
            check(!requests.hasPendingRequest(bookingId, Request.TYPE_CANCELLATION), "Resolve the cancellation request first.");
            // The previous UI permitted an optional reason. Record an explicit default rather than inventing a reason.
            String auditReason = reason == null || reason.trim().isEmpty() ? "No reason supplied" : reason.trim();
            Room room = availableRoom(roomId, before.getOwnerUserId(), date, start, end, bookingId);
            check(bookings.updateBooking(bookingId, roomId, date, start, end, Booking.STATUS_CONFIRMED,
                    special(room, start, end)), "Booking state changed.");
            Request pending = requests.findPendingRequest(bookingId, Request.TYPE_SPECIAL);
            if (pending != null) check(requests.resolveRequest(pending.getRequestId(), Request.STATUS_APPROVED, actorId), "Request state changed.");
            history.recordChange(actorId, BookingHistory.ACTION_EDIT, before, booking(bookingId), auditReason);
            return null;
        });
    }

    public void cancel(long actorId, String bookingId) {
        transaction(() -> {
            manager(actorId);
            expireInsideTransaction();
            Booking before = booking(bookingId);
            future(before);
            check(before.occupiesSlot(), "Booking cannot be cancelled.");
            check(bookings.updateStatus(bookingId, Booking.STATUS_CANCELLED), "Booking state changed.");
            for (Request request : requests.getRequestsByBooking(bookingId)) {
                if (request.isPending()) check(requests.resolveRequest(request.getRequestId(), Request.STATUS_SUPERSEDED, actorId), "Request state changed.");
            }
            history.recordChange(actorId, BookingHistory.ACTION_CANCEL, before, booking(bookingId), null);
            return null;
        });
    }

    /** A consistent snapshot, read within a single transaction on the worker. */
    public Snapshot snapshot(long actorId) {
        return transaction(() -> {
            UserReference caller = actor(actorId);
            expireInsideTransaction();
            return new Snapshot(caller, rooms.getAllRooms(), users.getAllUsers(), bookings.getAllBookings(),
                    caller.isManager() ? requests.getAllRequests() : requests.getRequestsByUser(actorId),
                    caller.isManager() ? history.getAllHistory() : historyForOwner(actorId));
        });
    }

    private List<BookingHistory> historyForOwner(long actorId) {
        java.util.ArrayList<BookingHistory> result = new java.util.ArrayList<>();
        for (Booking b : bookings.getBookingsByOwner(actorId)) result.addAll(history.getHistoryByBooking(b.getBookingId()));
        return result;
    }

    public static final class Snapshot {
        public final UserReference actor;
        public final List<Room> rooms;
        public final List<UserReference> users;
        public final List<Booking> bookings;
        public final List<Request> requests;
        public final List<BookingHistory> history;
        Snapshot(UserReference actor, List<Room> rooms, List<UserReference> users, List<Booking> bookings,
                 List<Request> requests, List<BookingHistory> history) {
            this.actor=actor; this.rooms=rooms; this.users=users; this.bookings=bookings; this.requests=requests; this.history=history;
        }
    }
}
