package com.example.workspacev3;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/** Pure business logic; deliberately independent of the Android UI. */
public final class BookingRules {
    private BookingRules() { }
    public static final LocalTime OPEN = LocalTime.of(8, 0);
    public static final LocalTime CLOSE = LocalTime.of(18, 0);

    public static boolean validTimes(LocalTime start, LocalTime end) {
        if (start == null || end == null || !start.isBefore(end)) return false;
        if (start.isBefore(OPEN) || end.isAfter(CLOSE)) return false;
        return start.getMinute() % 30 == 0 && end.getMinute() % 30 == 0
                && start.getSecond() == 0 && end.getSecond() == 0 && start.getNano() == 0 && end.getNano() == 0;
    }

    public static boolean futureSlot(LocalDate date, LocalTime start, LocalDateTime now) {
        return date != null && start != null && date.atTime(start).isAfter(now);
    }

    public static boolean isSpecial(String roomName, LocalTime start, LocalTime end) {
        return roomName != null && (roomName.startsWith("Seminar Room")
                || java.time.Duration.between(start, end).toMinutes() > 120);
    }

    public static boolean overlaps(LocalTime aStart, LocalTime aEnd, LocalTime bStart, LocalTime bEnd) {
        return aStart.isBefore(bEnd) && bStart.isBefore(aEnd);
    }

    public static boolean occupies(String status) {
        return "CONFIRMED".equals(status) || "PENDING".equals(status);
    }

    public static boolean conflict(List<BookingStore.Booking> bookings, String room, LocalDate date,
                                   LocalTime start, LocalTime end, String excludeId) {
        for (BookingStore.Booking b : bookings) {
            if (!b.id.equals(excludeId) && b.room.equals(room) && b.date.equals(date)
                    && occupies(b.status) && overlaps(start, end, b.start, b.end)) return true;
        }
        return false;
    }
    public static boolean ownerConflict(List<BookingStore.Booking> bookings, String owner, LocalDate date,
                                        LocalTime start, LocalTime end, String excludeId) {
        if (owner == null) return false;
        for (BookingStore.Booking b : bookings) {
            if (!b.id.equals(excludeId) && owner.equalsIgnoreCase(b.ownerEmail) && b.date.equals(date)
                    && occupies(b.status) && overlaps(start, end, b.start, b.end)) return true;
        }
        return false;
    }
}
