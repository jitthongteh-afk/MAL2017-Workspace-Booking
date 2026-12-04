
package com.example.workspacev3.model;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Represents an immutable booking record stored in SQLite.
 *
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class Booking {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_CONFIRMED = "CONFIRMED";
    public static final String STATUS_CANCELLED = "CANCELLED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_WITHDRAWN = "WITHDRAWN";
    public static final String STATUS_EXPIRED = "EXPIRED";

    private final String bookingId;
    private final int roomId;
    private final long ownerUserId;
    private final long createdByUserId;

    private final LocalDate bookingDate;
    private final LocalTime startTime;
    private final LocalTime endTime;

    private final String status;
    private final boolean special;

    private final String createdAt;
    private final String updatedAt;

    public Booking(
            String bookingId,
            int roomId,
            long ownerUserId,
            long createdByUserId,
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime,
            String status,
            boolean special,
            String createdAt,
            String updatedAt
    ) {
        this.bookingId = bookingId;
        this.roomId = roomId;
        this.ownerUserId = ownerUserId;
        this.createdByUserId = createdByUserId;
        this.bookingDate = bookingDate;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.special = special;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getBookingId() {
        return bookingId;
    }

    public int getRoomId() {
        return roomId;
    }

    public long getOwnerUserId() {
        return ownerUserId;
    }

    public long getCreatedByUserId() {
        return createdByUserId;
    }

    public LocalDate getBookingDate() {
        return bookingDate;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public String getStatus() {
        return status;
    }

    public boolean isSpecial() {
        return special;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getUpdatedAt() {
        return updatedAt;
    }

    public boolean isPending() {
        return STATUS_PENDING.equals(status);
    }

    public boolean isConfirmed() {
        return STATUS_CONFIRMED.equals(status);
    }

    public boolean isCancelled() {
        return STATUS_CANCELLED.equals(status);
    }

    public boolean occupiesSlot() {
        return isPending() || isConfirmed();
    }

    public boolean isProxyBooking() {
        return ownerUserId != createdByUserId;
    }

    @Override
    public String toString() {
        return bookingId + " - " + status;
    }
}
