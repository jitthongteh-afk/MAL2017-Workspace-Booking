
package com.example.workspacev3.repository;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.workspacev3.database.DatabaseContract.HistoryTable;
import com.example.workspacev3.database.DatabaseHelper;
import com.example.workspacev3.model.Booking;
import com.example.workspacev3.model.BookingHistory;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Provides append-only access to booking audit history.
 *
 * History records must be created within the same database
 * transaction as the corresponding booking modification.
 *
 * The service layer must enforce authorisation and supply
 * accurate before and after booking snapshots.
 *
 * Database operations must be called from a worker thread.
 *
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class BookingHistoryRepository {

    private final DatabaseHelper databaseHelper;

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern(
                    "HH:mm",
                    Locale.ROOT
            );

    private static final String[] PROJECTION = {
            HistoryTable.HISTORY_ID,
            HistoryTable.BOOKING_ID,
            HistoryTable.CHANGED_BY_USER_ID,
            HistoryTable.ACTION_TYPE,
            HistoryTable.OLD_ROOM_ID,
            HistoryTable.NEW_ROOM_ID,
            HistoryTable.OLD_DATE,
            HistoryTable.NEW_DATE,
            HistoryTable.OLD_START_TIME,
            HistoryTable.OLD_END_TIME,
            HistoryTable.NEW_START_TIME,
            HistoryTable.NEW_END_TIME,
            HistoryTable.OLD_STATUS,
            HistoryTable.NEW_STATUS,
            HistoryTable.REASON,
            HistoryTable.CHANGED_AT
    };

    private static final String SORT_ORDER =
            HistoryTable.HISTORY_ID + " DESC";

    public BookingHistoryRepository(
            DatabaseHelper databaseHelper
    ) {
        this.databaseHelper = Objects.requireNonNull(
                databaseHelper,
                "DatabaseHelper is required"
        );
    }

    // CREATE

    /**
     * Records a booking change using immutable before
     * and after snapshots.
     *
     * The before snapshot may be null when recording
     * the creation of a new booking.
     */
    public long recordChange(
            long changedByUserId,
            String actionType,
            Booking before,
            Booking after,
            String reason
    ) {
        validateUserId(changedByUserId);
        validateActionType(actionType);

        Objects.requireNonNull(
                after,
                "The updated booking is required"
        );

        String bookingId = requireText(
                after.getBookingId(),
                "Booking ID"
        );

        boolean creation =
                BookingHistory.ACTION_CREATE.equals(
                        actionType
                );

        if (creation && before != null) {
            throw new IllegalArgumentException(
                    "A new booking cannot have a previous state"
            );
        }

        if (!creation && before == null) {
            throw new IllegalArgumentException(
                    "The previous booking state is required"
            );
        }

        if (before != null
                && !bookingId.equals(before.getBookingId())) {

            throw new IllegalArgumentException(
                    "Booking snapshots must have the same ID"
            );
        }

        if (BookingHistory.ACTION_EDIT.equals(actionType)
                && (reason == null
                || reason.trim().isEmpty())) {

            throw new IllegalArgumentException(
                    "A reason is required when editing a booking"
            );
        }

        ContentValues values = new ContentValues();

        values.put(
                HistoryTable.BOOKING_ID,
                bookingId
        );

        values.put(
                HistoryTable.CHANGED_BY_USER_ID,
                changedByUserId
        );

        values.put(
                HistoryTable.ACTION_TYPE,
                actionType
        );

        // Previous booking state

        if (before == null) {

            values.putNull(HistoryTable.OLD_ROOM_ID);
            values.putNull(HistoryTable.OLD_DATE);
            values.putNull(HistoryTable.OLD_START_TIME);
            values.putNull(HistoryTable.OLD_END_TIME);
            values.putNull(HistoryTable.OLD_STATUS);

        } else {

            values.put(
                    HistoryTable.OLD_ROOM_ID,
                    before.getRoomId()
            );

            values.put(
                    HistoryTable.OLD_DATE,
                    before.getBookingDate().toString()
            );

            values.put(
                    HistoryTable.OLD_START_TIME,
                    before.getStartTime().format(TIME_FORMAT)
            );

            values.put(
                    HistoryTable.OLD_END_TIME,
                    before.getEndTime().format(TIME_FORMAT)
            );

            values.put(
                    HistoryTable.OLD_STATUS,
                    before.getStatus()
            );
        }

        // Updated booking state

        values.put(
                HistoryTable.NEW_ROOM_ID,
                after.getRoomId()
        );

        values.put(
                HistoryTable.NEW_DATE,
                after.getBookingDate().toString()
        );

        values.put(
                HistoryTable.NEW_START_TIME,
                after.getStartTime().format(TIME_FORMAT)
        );

        values.put(
                HistoryTable.NEW_END_TIME,
                after.getEndTime().format(TIME_FORMAT)
        );

        values.put(
                HistoryTable.NEW_STATUS,
                after.getStatus()
        );

        // Audit metadata

        if (reason == null || reason.trim().isEmpty()) {

            values.putNull(HistoryTable.REASON);

        } else {

            values.put(
                    HistoryTable.REASON,
                    reason.trim()
            );
        }

        values.put(
                HistoryTable.CHANGED_AT,
                Instant.now().toString()
        );

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        return db.insertOrThrow(
                HistoryTable.TABLE_NAME,
                null,
                values
        );
    }

    // READ

    /**
     * Finds a history record by its unique identifier.
     */
    public BookingHistory findById(long historyId) {

        if (historyId <= 0) {
            return null;
        }

        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        try (Cursor cursor = db.query(
                HistoryTable.TABLE_NAME,
                PROJECTION,
                HistoryTable.HISTORY_ID + " = ?",
                new String[]{String.valueOf(historyId)},
                null,
                null,
                null,
                "1"
        )) {
            if (cursor.moveToFirst()) {
                return mapHistory(cursor);
            }

            return null;
        }
    }

    /**
     * Returns the complete booking history, newest first.
     * Intended for authorised management workflows.
     */
    public List<BookingHistory> getAllHistory() {
        return queryHistory(null, null);
    }

    /**
     * Returns the change history of a particular booking.
     */
    public List<BookingHistory> getHistoryByBooking(
            String bookingId
    ) {
        String id = requireText(
                bookingId,
                "Booking ID"
        );

        return queryHistory(
                HistoryTable.BOOKING_ID + " = ?",
                new String[]{id}
        );
    }

    /**
     * Returns changes performed by a particular user.
     */
    public List<BookingHistory> getHistoryByUser(
            long userId
    ) {
        validateUserId(userId);

        return queryHistory(
                HistoryTable.CHANGED_BY_USER_ID + " = ?",
                new String[]{String.valueOf(userId)}
        );
    }

    /**
     * Returns history records of a specified action type.
     */
    public List<BookingHistory> getHistoryByAction(
            String actionType
    ) {
        validateActionType(actionType);

        return queryHistory(
                HistoryTable.ACTION_TYPE + " = ?",
                new String[]{actionType}
        );
    }

    // QUERY HELPERS

    private List<BookingHistory> queryHistory(
            String selection,
            String[] selectionArgs
    ) {
        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        List<BookingHistory> history =
                new ArrayList<>();

        try (Cursor cursor = db.query(
                HistoryTable.TABLE_NAME,
                PROJECTION,
                selection,
                selectionArgs,
                null,
                null,
                SORT_ORDER
        )) {

            while (cursor.moveToNext()) {
                history.add(mapHistory(cursor));
            }
        }

        return history;
    }

    /**
     * Converts a SQLite row into an immutable history model.
     */
    private BookingHistory mapHistory(Cursor cursor) {

        return new BookingHistory(
                cursor.getLong(
                        cursor.getColumnIndexOrThrow(
                                HistoryTable.HISTORY_ID
                        )
                ),

                readString(
                        cursor,
                        HistoryTable.BOOKING_ID
                ),

                cursor.getLong(
                        cursor.getColumnIndexOrThrow(
                                HistoryTable.CHANGED_BY_USER_ID
                        )
                ),

                readString(
                        cursor,
                        HistoryTable.ACTION_TYPE
                ),

                readNullableInteger(
                        cursor,
                        HistoryTable.OLD_ROOM_ID
                ),

                readNullableInteger(
                        cursor,
                        HistoryTable.NEW_ROOM_ID
                ),

                readNullableDate(
                        cursor,
                        HistoryTable.OLD_DATE
                ),

                readNullableDate(
                        cursor,
                        HistoryTable.NEW_DATE
                ),

                readNullableTime(
                        cursor,
                        HistoryTable.OLD_START_TIME
                ),

                readNullableTime(
                        cursor,
                        HistoryTable.OLD_END_TIME
                ),

                readNullableTime(
                        cursor,
                        HistoryTable.NEW_START_TIME
                ),

                readNullableTime(
                        cursor,
                        HistoryTable.NEW_END_TIME
                ),

                readString(
                        cursor,
                        HistoryTable.OLD_STATUS
                ),

                readString(
                        cursor,
                        HistoryTable.NEW_STATUS
                ),

                readString(
                        cursor,
                        HistoryTable.REASON
                ),

                readString(
                        cursor,
                        HistoryTable.CHANGED_AT
                )
        );
    }

    private static String readString(
            Cursor cursor,
            String column
    ) {
        return cursor.getString(
                cursor.getColumnIndexOrThrow(column)
        );
    }

    private static Integer readNullableInteger(
            Cursor cursor,
            String column
    ) {
        int index =
                cursor.getColumnIndexOrThrow(column);

        return cursor.isNull(index)
                ? null
                : cursor.getInt(index);
    }

    private static LocalDate readNullableDate(
            Cursor cursor,
            String column
    ) {
        String value = readString(cursor, column);

        return value == null
                ? null
                : LocalDate.parse(value);
    }

    private static LocalTime readNullableTime(
            Cursor cursor,
            String column
    ) {
        String value = readString(cursor, column);

        return value == null
                ? null
                : LocalTime.parse(value);
    }

    // DATA VALIDATION

    private static String requireText(
            String value,
            String field
    ) {
        if (value == null || value.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    field + " is required"
            );
        }

        return value.trim();
    }

    private static void validateUserId(long userId) {

        if (userId <= 0) {

            throw new IllegalArgumentException(
                    "A positive user ID is required"
            );
        }
    }

    private static void validateActionType(
            String actionType
    ) {
        if (!BookingHistory.ACTION_CREATE.equals(actionType)
                && !BookingHistory.ACTION_EDIT.equals(actionType)
                && !BookingHistory.ACTION_CANCEL.equals(actionType)
                && !BookingHistory.ACTION_APPROVE.equals(actionType)
                && !BookingHistory.ACTION_REJECT.equals(actionType)
                && !BookingHistory.ACTION_WITHDRAW.equals(actionType)) {

            throw new IllegalArgumentException(
                    "Unsupported booking history action"
            );
        }
    }
}
