package com.example.workspacev3;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Persistent, local demo repository. This is not a server, nor real authentication.
 * Booking and request state is shared by Employee and Manager demo sessions.
 */
public final class BookingStore {
    public static final String DEMO_EMPLOYEE = "employee@workspace.demo";
    public static final String DEMO_MANAGER = "manager@workspace.demo";
    public static final String EMPLOYEE_PASSWORD = "Employee123!";
    public static final String MANAGER_PASSWORD = "Manager123!";

    public static final class Room {
        public final String name;
        public final int capacity;
        public Room(String name, int capacity) { this.name = name; this.capacity = capacity; }
        public boolean seminar() { return name.startsWith("Seminar"); }
    }

    public static final List<Room> ROOMS = Collections.unmodifiableList(Arrays.asList(
            new Room("Meeting Room 1", 8), new Room("Meeting Room 2", 6),
            new Room("Meeting Room 3", 10), new Room("Meeting Room 4", 8),
            new Room("Meeting Room 5", 6), new Room("Seminar Room 1", 24),
            new Room("Seminar Room 2", 30)));

    public static final class Booking {
        public String id, room, ownerEmail, ownerName, dateString, status, createdBy;
        public LocalDate date;
        public LocalTime start, end;
        public boolean special;
        public String changeHistory="";
        Booking(String id, String room, String ownerEmail, String ownerName, LocalDate date,
                LocalTime start, LocalTime end, String status, boolean special, String createdBy) {
            this.id=id; this.room=room; this.ownerEmail=ownerEmail; this.ownerName=ownerName;
            this.date=date; this.dateString=date.toString(); this.start=start; this.end=end;
            this.status=status; this.special=special; this.createdBy=createdBy;
        }
    }

    public static final class Request {
        public String id, bookingId, type, status, ownerEmail;
        Request(String id, String bookingId, String type, String status, String ownerEmail) {
            this.id=id; this.bookingId=bookingId; this.type=type;
            this.status=status; this.ownerEmail=ownerEmail;
        }
    }

    private final SharedPreferences prefs;
    private final ArrayList<Booking> bookings = new ArrayList<>();
    private final ArrayList<Request> requests = new ArrayList<>();
    private int sequence = 3000;
    private String lastError = "";

    public BookingStore(Context context) {
        prefs = context.getSharedPreferences("workspace_v3_demo", Context.MODE_PRIVATE);
        load();
        if (!prefs.getBoolean("initialized", false)) seed();
        processExpiries();
    }

    public String error() { return lastError; }
    public List<Booking> bookings() { return Collections.unmodifiableList(bookings); }
    public List<Request> requests() { return Collections.unmodifiableList(requests); }

    public Room room(String name) {
        for (Room r : ROOMS) if (r.name.equals(name)) return r;
        return null;
    }
    public Booking booking(String id) {
        for (Booking b : bookings) if (b.id.equals(id)) return b;
        return null;
    }
    public Request request(String id) {
        for (Request r : requests) if (r.id.equals(id)) return r;
        return null;
    }
    public Request pendingRequestFor(String bookingId, String type) {
        for (Request r : requests) if (r.bookingId.equals(bookingId)
                && r.type.equals(type) && "PENDING".equals(r.status)) return r;
        return null;
    }

    public boolean isFree(String room, LocalDate day, LocalTime start, LocalTime end) {
        return !BookingRules.conflict(bookings, room, day, start, end, "");
    }
    public boolean ownerFree(String owner, LocalDate day, LocalTime start, LocalTime end) {
        return !BookingRules.ownerConflict(bookings, owner, day, start, end, "");
    }
    public boolean canBook(LocalDate day, LocalTime start, LocalTime end) {
        if (!BookingRules.validTimes(start, end)) { lastError = "Select a time between 08:00 and 18:00 in 30-minute steps."; return false; }
        if (!BookingRules.futureSlot(day, start, LocalDateTime.now())) { lastError = "Select a future time."; return false; }
        return true;
    }

    public Booking submit(String roomName, String ownerEmail, String ownerName, LocalDate day,
                          LocalTime start, LocalTime end, boolean manager, String createdBy) {
        processExpiries();
        if (room(roomName) == null) { lastError = "Choose a room."; return null; }
        if (!canBook(day, start, end)) return null;
        if (!isFree(roomName, day, start, end)) { lastError = "This time slot is unavailable."; return null; }
        if (!ownerFree(ownerEmail, day, start, end)) { lastError = "You or the selected employee already have a booking at this time."; return null; }
        boolean special = !manager && BookingRules.isSpecial(roomName, start, end);
        Booking b = new Booking("BK-" + (++sequence), roomName, ownerEmail, ownerName,
                day, start, end, special ? "PENDING" : "CONFIRMED", special, createdBy);
        bookings.add(b);
        if (special) requests.add(new Request("RQ-" + (++sequence), b.id, "SPECIAL", "PENDING", ownerEmail));
        save();
        return b;
    }

    public boolean requestCancellation(String id, String ownerEmail) {
        processExpiries();
        Booking b = booking(id);
        if (b == null || !b.ownerEmail.equals(ownerEmail) || !"CONFIRMED".equals(b.status)) {
            lastError = "This booking cannot be cancelled here."; return false;
        }
        if (!BookingRules.futureSlot(b.date, b.start, LocalDateTime.now())) {
            lastError = "Cancellation requests must be made before the booking starts."; return false;
        }
        if (pendingRequestFor(id, "CANCELLATION") != null) {
            lastError = "Cancellation already pending."; return false;
        }
        requests.add(new Request("RQ-" + (++sequence), id, "CANCELLATION", "PENDING", b.ownerEmail));
        save();
        return true;
    }

    public boolean withdraw(String requestId, String ownerEmail) {
        processExpiries();
        Request r = request(requestId);
        Booking b = r == null ? null : booking(r.bookingId);
        if (r == null || b == null || !r.ownerEmail.equals(ownerEmail) || !"PENDING".equals(r.status)
                || !BookingRules.futureSlot(b.date, b.start, LocalDateTime.now())) {
            lastError = "This request can no longer be withdrawn."; return false;
        }
        r.status = "WITHDRAWN";
        if ("SPECIAL".equals(r.type)) b.status = "WITHDRAWN";
        // Cancellation withdrawal never changes the underlying confirmed booking.
        save();
        return true;
    }

    public boolean decide(String requestId, boolean approve) {
        processExpiries();
        Request r = request(requestId);
        Booking b = r == null ? null : booking(r.bookingId);
        if (r == null || b == null || !"PENDING".equals(r.status)
                || !BookingRules.futureSlot(b.date, b.start, LocalDateTime.now())) {
            lastError = "This request is no longer pending."; return false;
        }
        if ("SPECIAL".equals(r.type)) {
            if (!"PENDING".equals(b.status)) { lastError = "Booking state has changed."; return false; }
            b.status = approve ? "CONFIRMED" : "REJECTED";
        } else {
            if (!"CONFIRMED".equals(b.status)) { lastError = "Booking state has changed."; return false; }
            if (approve) b.status = "CANCELLED";
        }
        r.status = approve ? "APPROVED" : "REJECTED";
        save();
        return true;
    }

    public Booking nextBooking(String owner, LocalDateTime now){
        Booking next=null;for(Booking b:bookings){if(!b.ownerEmail.equalsIgnoreCase(owner)||!BookingRules.occupies(b.status)||!b.date.atTime(b.end).isAfter(now))continue;if(next==null||b.date.atTime(b.start).isBefore(next.date.atTime(next.start)))next=b;}return next;
    }
    public boolean canEdit(Booking b){return b!=null&&BookingRules.occupies(b.status)&&BookingRules.futureSlot(b.date,b.start,LocalDateTime.now())&&pendingRequestFor(b.id,"CANCELLATION")==null;}
    public boolean editAvailable(Booking b,String newRoom,LocalDate date,LocalTime start,LocalTime end){return canEdit(b)&&room(newRoom)!=null&&BookingRules.validTimes(start,end)&&BookingRules.futureSlot(date,start,LocalDateTime.now())&&!BookingRules.conflict(bookings,newRoom,date,start,end,b.id)&&!BookingRules.ownerConflict(bookings,b.ownerEmail,date,start,end,b.id);}
    public boolean managerEdit(String id,String newRoom,LocalDate date,LocalTime start,LocalTime end,String reason){
        processExpiries();Booking b=booking(id);if(!editAvailable(b,newRoom,date,start,end)){lastError="Booking cannot be changed: check status, time and conflicts.";return false;}
        String entry=b.room+" · "+b.date+" · "+b.start+"–"+b.end+" ("+b.status+")\n→ "+newRoom+" · "+date+" · "+start+"–"+end+" (CONFIRMED)";if(reason!=null&&!reason.trim().isEmpty())entry+="\nReason: "+reason.trim();b.changeHistory+=(b.changeHistory.isEmpty()?"":"\n\n")+LocalDateTime.now().withSecond(0).withNano(0)+"\n"+entry;
        b.room=newRoom;b.date=date;b.dateString=date.toString();b.start=start;b.end=end;b.status="CONFIRMED";b.special=BookingRules.isSpecial(newRoom,start,end);
        for(Request r:requests)if(r.bookingId.equals(id)&&r.status.equals("PENDING")&&r.type.equals("SPECIAL"))r.status="APPROVED";save();return true;
    }
    public boolean managerCancel(String id) {
        processExpiries();
        Booking b = booking(id);
        if (b == null || !BookingRules.occupies(b.status)) { lastError = "Booking cannot be cancelled."; return false; }
        if (!BookingRules.futureSlot(b.date, b.start, LocalDateTime.now())) {
            lastError = "This booking has already started."; return false;
        }
        b.status = "CANCELLED";
        for (Request r : requests) if (r.bookingId.equals(id) && "PENDING".equals(r.status)) r.status = "SUPERSEDED";
        save();
        return true;
    }

    public boolean processExpiries() {
        boolean changed = false;
        LocalDateTime now = LocalDateTime.now();
        for (Request r : requests) {
            if (!"PENDING".equals(r.status)) continue;
            Booking b = booking(r.bookingId);
            if (b != null && !b.date.atTime(b.start).isAfter(now)) {
                r.status = "EXPIRED";
                if ("SPECIAL".equals(r.type) && "PENDING".equals(b.status)) b.status = "EXPIRED";
                changed = true;
            }
        }
        if (changed) save();
        return changed;
    }

    private void seed() {
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        // Seed with future demo records, avoiding immediately-expired hardcoded dates.
        bookings.add(new Booking("BK-1001", "Meeting Room 1", DEMO_EMPLOYEE, "Employee Demo",
                tomorrow, LocalTime.of(9, 0), LocalTime.of(10, 0), "CONFIRMED", false, "Employee"));
        bookings.add(new Booking("BK-1002", "Seminar Room 1", DEMO_EMPLOYEE, "Employee Demo",
                tomorrow, LocalTime.of(14, 0), LocalTime.of(15, 0), "PENDING", true, "Employee"));
        requests.add(new Request("RQ-2001", "BK-1002", "SPECIAL", "PENDING", DEMO_EMPLOYEE));
        bookings.add(new Booking("BK-1003", "Meeting Room 3", "alex@workspace.demo", "Alex Tan",
                tomorrow, LocalTime.of(11, 0), LocalTime.of(12, 0), "CONFIRMED", false, "Manager"));
        save();
    }

    public void resetDemo() {
        bookings.clear(); requests.clear(); sequence = 3000;
        prefs.edit().clear().apply(); seed();
    }

    private void save() {
        JSONArray bookingArr = new JSONArray();
        JSONArray requestArr = new JSONArray();
        try {
            for (Booking b : bookings) {
                JSONObject j = new JSONObject();
                j.put("id",b.id); j.put("room",b.room); j.put("ownerEmail",b.ownerEmail);
                j.put("ownerName",b.ownerName); j.put("date",b.date.toString());
                j.put("start",b.start.toString()); j.put("end",b.end.toString());
                j.put("changeHistory",b.changeHistory);j.put("status",b.status); j.put("special",b.special); j.put("createdBy",b.createdBy);
                bookingArr.put(j);
            }
            for (Request r : requests) {
                JSONObject j = new JSONObject();
                j.put("id",r.id); j.put("bookingId",r.bookingId); j.put("type",r.type);
                j.put("status",r.status); j.put("ownerEmail",r.ownerEmail);
                requestArr.put(j);
            }
        } catch (Exception ignored) { }
        prefs.edit().putString("bookings", bookingArr.toString())
                .putString("requests", requestArr.toString())
                .putInt("sequence", sequence).putBoolean("initialized", true).apply();
    }

    private void load() {
        sequence = prefs.getInt("sequence", 3000);
        try {
            JSONArray arr = new JSONArray(prefs.getString("bookings", "[]"));
            for (int i=0;i<arr.length();i++) {
                JSONObject j = arr.getJSONObject(i);
                bookings.add(new Booking(j.getString("id"),j.getString("room"),j.getString("ownerEmail"),
                        j.getString("ownerName"),LocalDate.parse(j.getString("date")),
                        LocalTime.parse(j.getString("start")),LocalTime.parse(j.getString("end")),
                        j.getString("status"),j.optBoolean("special",false),j.optString("createdBy","Employee")));
                bookings.get(bookings.size()-1).changeHistory=j.optString("changeHistory","");
            }
            arr = new JSONArray(prefs.getString("requests", "[]"));
            for (int i=0;i<arr.length();i++) {
                JSONObject j=arr.getJSONObject(i);
                requests.add(new Request(j.getString("id"),j.getString("bookingId"),j.getString("type"),
                        j.getString("status"),j.getString("ownerEmail")));
            }
        } catch (Exception e) {
            bookings.clear(); requests.clear();
        }
    }
}
