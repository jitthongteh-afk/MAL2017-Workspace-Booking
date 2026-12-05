package com.example.workspacev3;

import android.content.Context;
import com.example.workspacev3.api.RemoteSession;
import com.example.workspacev3.database.RemoteWorkspaceDatabase;
import android.database.sqlite.SQLiteDatabase;
import com.example.workspacev3.database.DatabaseHelper;
import com.example.workspacev3.model.Booking;
import com.example.workspacev3.model.BookingHistory;
import com.example.workspacev3.model.Request;
import com.example.workspacev3.model.Room;
import com.example.workspacev3.model.UserReference;
import com.example.workspacev3.repository.*;
import com.example.workspacev3.service.BookingService;
import com.example.workspacev3.service.BookingServiceException;
import com.example.workspacev3.util.AppExecutors;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Compatibility adapter for the existing V4.1 screens. SQLite is authoritative;
 * the UI reads a cached snapshot and all database writes run on the worker.
 * BookingStore's nested classes are retained solely as presentation models.
 * Local demo and coursework account workspaces use separate SQLite databases.
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
final class SqliteWorkspaceStore {
    private final BookingService service;
    private final DatabaseHelper helper;
    private final long actorId;
    private final RemoteSession remoteSession;
    private volatile ViewState state;

    /** Read-only projection of a real direct-cancellation audit event. */
    static final class DirectCancellation {
        final BookingHistory audit;
        final String employeeName, roomName, managerName;
        DirectCancellation(BookingHistory audit, String employeeName,
                           String roomName, String managerName) {
            this.audit = audit;
            this.employeeName = employeeName;
            this.roomName = roomName;
            this.managerName = managerName;
        }
    }

    private static final class ViewState {
        final boolean manager;
        final List<BookingStore.Room> rooms;
        final List<BookingStore.Booking> bookings;
        final List<BookingStore.Request> requests;
        final List<DirectCancellation> directCancellations;
        final Map<String, String> employees;
        final Map<String, Long> userIds;
        final Map<String, Integer> roomIds;
        ViewState(boolean manager, List<BookingStore.Room> rooms, List<BookingStore.Booking> bookings,
                  List<BookingStore.Request> requests, Map<String, String> employees,
                  Map<String, Long> userIds, Map<String, Integer> roomIds,
                  List<DirectCancellation> directCancellations) {
            this.manager=manager;
            this.rooms=Collections.unmodifiableList(rooms);
            this.bookings=Collections.unmodifiableList(bookings);
            this.requests=Collections.unmodifiableList(requests);
            this.directCancellations=Collections.unmodifiableList(directCancellations);
            this.employees=Collections.unmodifiableMap(employees);
            this.userIds=Collections.unmodifiableMap(userIds);
            this.roomIds=Collections.unmodifiableMap(roomIds);
        }
    }

    /** Call only after the existing local demo login succeeds, on the database worker. */
    SqliteWorkspaceStore(Context context, String email, String name) {
        this(context,email,name,false);
    }

    SqliteWorkspaceStore(Context context, String email, String name, boolean remote) {
        remoteSession=remote?RemoteSession.current():null;
        if(remote) {
            if(remoteSession==null || !remoteSession.active() || !remoteSession.account.email.equalsIgnoreCase(email))
                throw new BookingServiceException("Coursework session expired. Sign in again.");
            helper=RemoteWorkspaceDatabase.helper(context,remoteSession.studentId,remoteSession.environment);
            actorId=RemoteWorkspaceDatabase.sync(helper,remoteSession.account);
        } else {
            helper=AppExecutors.helper(context);
            actorId=prepareLocalIdentity(context,email,name);
        }
        service=new BookingService(helper);
        reload();
    }

    private long prepareLocalIdentity(Context context, String email, String name) {
        if (email == null || email.trim().isEmpty()) throw new BookingServiceException("Sign in first.");
        String normalEmail = email.trim().toLowerCase(java.util.Locale.ROOT);
        UserReferenceRepository users = new UserReferenceRepository(helper);
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            boolean fresh = users.getAllUsers().isEmpty();
            long employee = ensureDemoUser(users, BookingStore.DEMO_EMPLOYEE, "Employee Demo", UserReference.ROLE_EMPLOYEE);
            long manager = ensureDemoUser(users, BookingStore.DEMO_MANAGER, "Manager Demo", UserReference.ROLE_MANAGER);
            long alex = ensureDemoUser(users, "alex@workspace.demo", "Alex Tan", UserReference.ROLE_EMPLOYEE);
            ensureDemoUser(users, "sarah@workspace.demo", "Sarah Lee", UserReference.ROLE_EMPLOYEE);
            // Import local account references, never passwords, into the local employee directory.
            for (Map.Entry<String, ?> entry : context.getSharedPreferences("demo_accounts", Context.MODE_PRIVATE).getAll().entrySet()) {
                String key = entry.getKey();
                if (!key.endsWith(":name") || !(entry.getValue() instanceof String)) continue;
                String address = key.substring(0, key.length()-5);
                String display = (String) entry.getValue();
                if (address.isEmpty() || display.trim().isEmpty() || address.endsWith("@workspace.demo")) continue;
                ensureDemoUser(users, address, display, UserReference.ROLE_EMPLOYEE);
            }
            if (fresh) seed(employee, manager, alex);
            UserReference identity = users.findByEmail(normalEmail);
            if (identity == null || identity.hasRemoteReference()) throw new BookingServiceException("Local account unavailable. Sign in again.");
            boolean expectedManager = BookingStore.DEMO_MANAGER.equals(normalEmail);
            if (identity.isManager() != expectedManager) throw new BookingServiceException("Local account role mismatch.");
            db.setTransactionSuccessful();
            return identity.getLocalUserId();
        } finally { db.endTransaction(); }
    }

    private static long ensureDemoUser(UserReferenceRepository users, String email, String name, String role) {
        UserReference existing = users.findByEmail(email);
        if (existing != null) {
            if (existing.hasRemoteReference() || !role.equals(existing.getRole()))
                throw new BookingServiceException("Local account identity conflict.");
            return existing.getLocalUserId();
        }
        return users.createUserReference(null, name, email, role);
    }

    private void seed(long employee, long manager, long alex) {
        BookingRepository bookings = new BookingRepository(helper);
        RequestRepository requests = new RequestRepository(helper);
        BookingHistoryRepository history = new BookingHistoryRepository(helper);
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        Booking a = bookings.createBooking("BK-1001", 1, employee, employee, tomorrow,
                LocalTime.of(9,0), LocalTime.of(10,0), Booking.STATUS_CONFIRMED, false);
        Booking b = bookings.createBooking("BK-1002", 6, employee, employee, tomorrow,
                LocalTime.of(14,0), LocalTime.of(15,0), Booking.STATUS_PENDING, true);
        requests.createRequest("RQ-2001", b.getBookingId(), employee, Request.TYPE_SPECIAL);
        Booking c = bookings.createBooking("BK-1003", 3, alex, manager, tomorrow,
                LocalTime.of(11,0), LocalTime.of(12,0), Booking.STATUS_CONFIRMED, false);
        history.recordChange(employee, BookingHistory.ACTION_CREATE, null, a, "Initial demo record");
        history.recordChange(employee, BookingHistory.ACTION_CREATE, null, b, "Initial demo record");
        history.recordChange(manager, BookingHistory.ACTION_CREATE, null, c, "Initial demo record");
    }

    /** Load a consistent snapshot on the worker and publish it in one assignment. */
    private void requireSession() {
        if(remoteSession!=null && !remoteSession.active()) throw new BookingServiceException("Coursework session expired. Sign in again.");
    }

    void reload() {
        requireSession();
        BookingService.Snapshot data = service.snapshot(actorId);
        boolean manager = data.actor.isManager();
        Map<Long, UserReference> users = new HashMap<>();
        Map<String, String> employees = new LinkedHashMap<>();
        Map<String, Long> userIds = new HashMap<>();
        for (UserReference user : data.users) {
            users.put(user.getLocalUserId(), user);
            if (manager || user.getLocalUserId() == actorId) userIds.put(user.getEmail(), user.getLocalUserId());
            if (manager && user.isEmployee()) employees.put(user.getEmail(), user.getDisplayName());
        }
        Map<Integer, Room> byRoom = new HashMap<>();
        Map<String, Integer> roomIds = new HashMap<>();
        List<BookingStore.Room> rooms = new ArrayList<>();
        for (Room room : data.rooms) {
            byRoom.put(room.getId(), room);
            if (!room.isActive()) continue;
            roomIds.put(room.getName(), room.getId());
            rooms.add(new BookingStore.Room(room.getName(), room.getCapacity()));
        }
        Map<String, List<BookingHistory>> byBooking = new HashMap<>();
        for (BookingHistory h : data.history) byBooking.computeIfAbsent(h.getBookingId(), key -> new ArrayList<>()).add(h);
        List<BookingStore.Booking> bookings = new ArrayList<>();
        for (Booking b : data.bookings) {
            UserReference owner = users.get(b.getOwnerUserId());
            UserReference creator = users.get(b.getCreatedByUserId());
            boolean visible = manager || b.getOwnerUserId() == actorId;
            Room room = byRoom.get(b.getRoomId());
            BookingStore.Booking row = new BookingStore.Booking(b.getBookingId(), room.getName(),
                    visible ? owner.getEmail() : "", visible ? owner.getDisplayName() : "Reserved",
                    b.getBookingDate(), b.getStartTime(), b.getEndTime(), b.getStatus(), b.isSpecial(),
                    visible && creator.isManager() ? "Manager" : "Employee");
            if (visible) {
                List<BookingHistory> entries = byBooking.get(b.getBookingId());
                if (entries != null) {
                    entries.sort(java.util.Comparator.comparingLong(BookingHistory::getHistoryId));
                    StringBuilder changes = new StringBuilder();
                    for (BookingHistory h : entries) {
                        if (!h.isEdit()) continue;
                        if (changes.length() > 0) changes.append("\n\n");
                        Room oldRoom = byRoom.get(h.getOldRoomId());
                        Room newRoom = byRoom.get(h.getNewRoomId());
                        changes.append(h.getChangedAt()).append("\n")
                                .append(oldRoom == null ? "Unknown room" : oldRoom.getName()).append(" | ")
                                .append(h.getOldDate()).append(" | ").append(h.getOldStartTime()).append(" - ").append(h.getOldEndTime())
                                .append(" (").append(h.getOldStatus()).append(")\nTo: ")
                                .append(newRoom == null ? "Unknown room" : newRoom.getName()).append(" | ")
                                .append(h.getNewDate()).append(" | ").append(h.getNewStartTime()).append(" - ").append(h.getNewEndTime())
                                .append(" (").append(h.getNewStatus()).append(")");
                        if (h.getReason() != null) changes.append("\nReason: ").append(h.getReason());
                    }
                    row.changeHistory = changes.toString();
                }
            }
            bookings.add(row);
        }
        List<BookingStore.Request> requests = new ArrayList<>();
        for (Request r : data.requests) {
            UserReference owner = users.get(r.getRequestedByUserId());
            requests.add(new BookingStore.Request(r.getRequestId(), r.getBookingId(), r.getRequestType(),
                    r.getStatus(), owner.getEmail()));
        }
        // Direct cancellation is an audit event, not an employee request.
        // Build this manager-only list from persisted history, including older events.
        List<DirectCancellation> directCancellations = new ArrayList<>();
        if (manager) {
            Map<String, Booking> byId = new HashMap<>();
            for (Booking b : data.bookings) byId.put(b.getBookingId(), b);
            for (BookingHistory h : data.history) {
                if (!BookingHistory.ACTION_CANCEL.equals(h.getActionType())
                        || !Booking.STATUS_CANCELLED.equals(h.getNewStatus())) continue;
                Booking booking = byId.get(h.getBookingId());
                if (booking == null) continue;
                UserReference owner = users.get(booking.getOwnerUserId());
                UserReference actor = users.get(h.getChangedByUserId());
                Room room = byRoom.get(h.getOldRoomId());
                directCancellations.add(new DirectCancellation(h,
                        owner == null ? "Unknown user" : owner.getDisplayName(),
                        room == null ? "Unknown room" : room.getName(),
                        actor == null ? "Unknown user" : actor.getDisplayName()));
            }
            directCancellations.sort(java.util.Comparator.comparingLong(
                    (DirectCancellation event) -> event.audit.getHistoryId()).reversed());
        }
        state = new ViewState(manager, rooms, bookings, requests, employees, userIds, roomIds,
                directCancellations);
    }

    // Snapshot-only reads for the UI. No SQLite calls here.
    boolean isManager() { return state.manager; }
    List<BookingStore.Room> rooms() { return state.rooms; }
    Map<String, String> employees() { return state.employees; }
    List<BookingStore.Booking> bookings() { return state.bookings; }
    List<BookingStore.Request> requests() { return state.requests; }
    List<DirectCancellation> directCancellations() { return state.directCancellations; }
    BookingStore.Room room(String name) { for (BookingStore.Room r : state.rooms) if (r.name.equals(name)) return r; return null; }
    BookingStore.Booking booking(String id) { for (BookingStore.Booking b : state.bookings) if (b.id.equals(id)) return b; return null; }
    BookingStore.Request request(String id) { for (BookingStore.Request r : state.requests) if (r.id.equals(id)) return r; return null; }
    BookingStore.Request pendingRequestFor(String id, String type) {
        for (BookingStore.Request r : state.requests) if (r.bookingId.equals(id) && r.type.equals(type) && "PENDING".equals(r.status)) return r;
        return null;
    }
    boolean isFree(String room, LocalDate date, LocalTime start, LocalTime end) {
        return room(room) != null && BookingRules.validTimes(start,end) && date != null &&
                !BookingRules.conflict(state.bookings, room, date, start, end, "");
    }
    boolean ownerFree(String owner, LocalDate date, LocalTime start, LocalTime end) {
        return BookingRules.validTimes(start,end) && date != null && !BookingRules.ownerConflict(state.bookings, owner, date, start, end, "");
    }
    String validationError(LocalDate date, LocalTime start, LocalTime end) {
        if (!BookingRules.validTimes(start,end)) return "Select a time between 08:00 and 18:00 in 30-minute steps.";
        if (!BookingRules.futureSlot(date,start,LocalDateTime.now())) return "Select a future time.";
        return "";
    }
    boolean canBook(LocalDate date, LocalTime start, LocalTime end) { return validationError(date,start,end).isEmpty(); }
    BookingStore.Booking nextBooking(String owner, LocalDateTime now) {
        BookingStore.Booking next = null;
        for (BookingStore.Booking b : state.bookings) {
            if (!b.ownerEmail.equalsIgnoreCase(owner) || !BookingRules.occupies(b.status) || !b.date.atTime(b.end).isAfter(now)) continue;
            if (next == null || b.date.atTime(b.start).isBefore(next.date.atTime(next.start))) next = b;
        }
        return next;
    }
    boolean canEdit(BookingStore.Booking b) {
        return isManager() && b != null && BookingRules.occupies(b.status) && BookingRules.futureSlot(b.date,b.start,LocalDateTime.now())
                && pendingRequestFor(b.id,"CANCELLATION") == null;
    }
    boolean editAvailable(BookingStore.Booking b,String room,LocalDate date,LocalTime start,LocalTime end) {
        return canEdit(b) && room(room)!=null && canBook(date,start,end)
                && !BookingRules.conflict(state.bookings,room,date,start,end,b.id)
                && !BookingRules.ownerConflict(state.bookings,b.ownerEmail,date,start,end,b.id);
    }
    private int roomId(String name) {
        Integer id = state.roomIds.get(name);
        if (id == null) throw new BookingServiceException("Choose an active room.");
        return id;
    }
    private long userId(String email) {
        Long id = state.userIds.get(email.toLowerCase(java.util.Locale.ROOT));
        if (id == null) throw new BookingServiceException("Selected user is unavailable.");
        return id;
    }

    // Worker-only mutations. The service rechecks rules against the actual database.
    String submit(String room,String owner,LocalDate date,LocalTime start,LocalTime end) {
        requireSession();
        Booking booking = service.submit(actorId,userId(owner),roomId(room),date,start,end);
        reload();
        return booking.getBookingId();
    }
    void requestCancellation(String id) { requireSession(); service.requestCancellation(actorId,id); reload(); }
    void withdraw(String id) { requireSession(); service.withdraw(actorId,id); reload(); }
    void decide(String id,boolean approve) { requireSession(); service.decide(actorId,id,approve); reload(); }
    void managerEdit(String id,String room,LocalDate date,LocalTime start,LocalTime end,String reason) {
        requireSession();
        service.edit(actorId,id,roomId(room),date,start,end,reason); reload();
    }
    void managerCancel(String id) { requireSession(); service.cancel(actorId,id); reload(); }
}
