
package com.example.workspacev3.model;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Represents an immutable audit record of a booking change.
 *
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class BookingHistory {

    public static final String ACTION_CREATE = "CREATE";
    public static final String ACTION_EDIT = "EDIT";
    public static final String ACTION_CANCEL = "CANCEL";
    public static final String ACTION_APPROVE = "APPROVE";
    public static final String ACTION_REJECT = "REJECT";
    public static final String ACTION_WITHDRAW = "WITHDRAW";

    private final long historyId;
    private final String bookingId;
    private final long changedByUserId;
    private final String actionType;

    private final Integer oldRoomId;
    private final Integer newRoomId;

    private final LocalDate oldDate;
    private final LocalDate newDate;

    private final LocalTime oldStartTime;
    private final LocalTime oldEndTime;

    private final LocalTime newStartTime;
    private final LocalTime newEndTime;

    private final String oldStatus;
    private final String newStatus;

    private final String reason;
    private final String changedAt;

    public BookingHistory(
            long historyId,
            String bookingId,
            long changedByUserId,
            String actionType,
            Integer oldRoomId,
            Integer newRoomId,
            LocalDate oldDate,
            LocalDate newDate,
            LocalTime oldStartTime,
            LocalTime oldEndTime,
            LocalTime newStartTime,
            LocalTime newEndTime,
            String oldStatus,
            String newStatus,
            String reason,
            String changedAt
    ) {
        this.historyId = historyId;
        this.bookingId = bookingId;
        this.changedByUserId = changedByUserId;
        this.actionType = actionType;

        this.oldRoomId = oldRoomId;
        this.newRoomId = newRoomId;

        this.oldDate = oldDate;
        this.newDate = newDate;

        this.oldStartTime = oldStartTime;
        this.oldEndTime = oldEndTime;

        this.newStartTime = newStartTime;
        this.newEndTime = newEndTime;

        this.oldStatus = oldStatus;
        this.newStatus = newStatus;

        this.reason = reason;
        this.changedAt = changedAt;
    }

    public long getHistoryId() {
        return historyId;
    }

    public String getBookingId() {
        return bookingId;
    }

    public long getChangedByUserId() {
        return changedByUserId;
    }

    public String getActionType() {
        return actionType;
    }

    public Integer getOldRoomId() {
        return oldRoomId;
    }

    public Integer getNewRoomId() {
        return newRoomId;
    }

    public LocalDate getOldDate() {
        return oldDate;
    }

    public LocalDate getNewDate() {
        return newDate;
    }

    public LocalTime getOldStartTime() {
        return oldStartTime;
    }

    public LocalTime getOldEndTime() {
        return oldEndTime;
    }

    public LocalTime getNewStartTime() {
        return newStartTime;
    }

    public LocalTime getNewEndTime() {
        return newEndTime;
    }

    public String getOldStatus() {
        return oldStatus;
    }

    public String getNewStatus() {
        return newStatus;
    }

    public String getReason() {
        return reason;
    }

    public String getChangedAt() {
        return changedAt;
    }

    public boolean isCreation() {
        return ACTION_CREATE.equals(actionType);
    }

    public boolean isEdit() {
        return ACTION_EDIT.equals(actionType);
    }

    public boolean isCancellation() {
        return ACTION_CANCEL.equals(actionType);
    }

    @Override
    public String toString() {
        return bookingId + " - "
                + actionType + " - " + changedAt;
    }
}
