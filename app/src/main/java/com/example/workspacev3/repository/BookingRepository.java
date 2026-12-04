
package com.example.workspacev3.repository;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.workspacev3.database.DatabaseContract.BookingTable;
import com.example.workspacev3.database.DatabaseHelper;
import com.example.workspacev3.model.Booking;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Provides CRUD and conflict detection operations for SQLite bookings.
 *
 * Authorisation, status transitions and transactional business rules
 * must be enforced by the service layer.
 *
 * Database operations must be called from a worker thread.
 *
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class BookingRepository {

    private final DatabaseHelper databaseHelper;

    private static final LocalTime OPEN_TIME =
            LocalTime.of(8, 0);

    private static final LocalTime CLOSE_TIME =
            LocalTime.of(18, 0);

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);

    private static final String[] PROJECTION = {
            BookingTable.BOOKING_ID,
            BookingTable.ROOM_ID,
            BookingTable.OWNER_USER_ID,
            BookingTable.CREATED_BY_USER_ID,
            BookingTable.BOOKING_DATE,
            BookingTable.START_TIME,
            BookingTable.END_TIME,
            BookingTable.STATUS,
            BookingTable.IS_SPECIAL,
            BookingTable.CREATED_AT,
            BookingTable.UPDATED_AT
    };

    private static final String SORT_ORDER =
            BookingTable.BOOKING_DATE + " ASC, "
                    + BookingTable.START_TIME + " ASC, "
                    + BookingTable.BOOKING_ID + " ASC";

    public BookingRepository(DatabaseHelper databaseHelper) {
        this.databaseHelper = Objects.requireNonNull(
                databaseHelper,
                "DatabaseHelper is required"
        );
    }

    // CREATE

    /**
     * Creates a new booking record.
     * The service must validate permissions and conflicts first.
     */
    public Booking createBooking(
            String bookingId,
            int roomId,
            long ownerUserId,
            long createdByUserId,
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime,
            String status,
            boolean special
    ) {
        String id = requireBookingId(bookingId);

        validateRoomId(roomId);
        validateUserId(ownerUserId);
        validateUserId(createdByUserId);
        validateSlot(bookingDate, startTime, endTime);
        validateStatus(status);

        String timestamp = Instant.now().toString();

        ContentValues values = new ContentValues();

        values.put(BookingTable.BOOKING_ID, id);
        values.put(BookingTable.ROOM_ID, roomId);
        values.put(BookingTable.OWNER_USER_ID, ownerUserId);
        values.put(
                BookingTable.CREATED_BY_USER_ID,
                createdByUserId
        );

        values.put(
                BookingTable.BOOKING_DATE,
                bookingDate.toString()
        );

        values.put(
                BookingTable.START_TIME,
                startTime.format(TIME_FORMAT)
        );

        values.put(
                BookingTable.END_TIME,
                endTime.format(TIME_FORMAT)
        );

        values.put(BookingTable.STATUS, status);
        values.put(BookingTable.IS_SPECIAL, special ? 1 : 0);
        values.put(BookingTable.CREATED_AT, timestamp);
        values.put(BookingTable.UPDATED_AT, timestamp);

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        db.insertOrThrow(
                BookingTable.TABLE_NAME,
                null,
                values
        );

        return new Booking(
                id,
                roomId,
                ownerUserId,
                createdByUserId,
                bookingDate,
                startTime,
                endTime,
                status,
                special,
                timestamp,
                timestamp
        );
    }

    // READ

    /**
     * Finds a booking by its unique identifier.
     */
    public Booking findById(String bookingId) {

        if (bookingId == null
                || bookingId.trim().isEmpty()) {
            return null;
        }

        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        try (Cursor cursor = db.query(
                BookingTable.TABLE_NAME,
                PROJECTION,
                BookingTable.BOOKING_ID + " = ?",
                new String[]{bookingId.trim()},
                null,
                null,
                null,
                "1"
        )) {
            if (cursor.moveToFirst()) {
                return mapBooking(cursor);
            }

            return null;
        }
    }

    /**
     * Returns all bookings, including historical records.
     */
    public List<Booking> getAllBookings() {
        return queryBookings(null, null);
    }

    /**
     * Returns all bookings belonging to a particular user.
     */
    public List<Booking> getBookingsByOwner(long ownerUserId) {

        validateUserId(ownerUserId);

        return queryBookings(
                BookingTable.OWNER_USER_ID + " = ?",
                new String[]{String.valueOf(ownerUserId)}
        );
    }

    /**
     * Returns bookings for a selected date.
     */
    public List<Booking> getBookingsByDate(
            LocalDate bookingDate
    ) {
        validateDate(bookingDate);

        return queryBookings(
                BookingTable.BOOKING_DATE + " = ?",
                new String[]{bookingDate.toString()}
        );
    }

    /**
     * Returns bookings for a selected room and date.
     */
    public List<Booking> getBookingsByRoomAndDate(
            int roomId,
            LocalDate bookingDate
    ) {
        validateRoomId(roomId);
        validateDate(bookingDate);

        return queryBookings(
                BookingTable.ROOM_ID + " = ? AND "
                        + BookingTable.BOOKING_DATE + " = ?",
                new String[]{
                        String.valueOf(roomId),
                        bookingDate.toString()
                }
        );
    }

    /**
     * Returns bookings with a particular status.
     */
    public List<Booking> getBookingsByStatus(String status) {

        validateStatus(status);

        return queryBookings(
                BookingTable.STATUS + " = ?",
                new String[]{status}
        );
    }

    // UPDATE

    /**
     * Updates booking details while preserving the original
     * owner, creator, booking identifier and creation timestamp.
     */
    public boolean updateBooking(
            String bookingId,
            int roomId,
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime,
            String status,
            boolean special
    ) {
        String id = requireBookingId(bookingId);

        validateRoomId(roomId);
        validateSlot(bookingDate, startTime, endTime);
        validateStatus(status);

        ContentValues values = new ContentValues();

        values.put(BookingTable.ROOM_ID, roomId);

        values.put(
                BookingTable.BOOKING_DATE,
                bookingDate.toString()
        );

        values.put(
                BookingTable.START_TIME,
                startTime.format(TIME_FORMAT)
        );

        values.put(
                BookingTable.END_TIME,
                endTime.format(TIME_FORMAT)
        );

        values.put(BookingTable.STATUS, status);
        values.put(BookingTable.IS_SPECIAL, special ? 1 : 0);

        values.put(
                BookingTable.UPDATED_AT,
                Instant.now().toString()
        );

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        int affectedRows = db.update(
                BookingTable.TABLE_NAME,
                values,
                BookingTable.BOOKING_ID + " = ?",
                new String[]{id}
        );

        return affectedRows == 1;
    }

    /**
     * Updates only the booking status and modification timestamp.
     * The service must validate the requested status transition.
     */
    public boolean updateStatus(
            String bookingId,
            String status
    ) {
        String id = requireBookingId(bookingId);

        validateStatus(status);

        ContentValues values = new ContentValues();

        values.put(BookingTable.STATUS, status);

        values.put(
                BookingTable.UPDATED_AT,
                Instant.now().toString()
        );

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        int affectedRows = db.update(
                BookingTable.TABLE_NAME,
                values,
                BookingTable.BOOKING_ID + " = ?",
                new String[]{id}
        );

        return affectedRows == 1;
    }

    // DELETE

    /**
     * Permanently deletes an unreferenced booking record.
     *
     * Foreign key constraints prevent deletion when dependent
     * requests or history records exist.
     *
     * Normal booking cancellation must use a status update instead.
     */
    public boolean deleteUnreferencedBooking(
            String bookingId
    ) {
        String id = requireBookingId(bookingId);

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        int affectedRows = db.delete(
                BookingTable.TABLE_NAME,
                BookingTable.BOOKING_ID + " = ?",
                new String[]{id}
        );

        return affectedRows == 1;
    }

    // CONFLICT DETECTION

    /**
     * Checks whether a room already contains an overlapping
     * pending or confirmed booking.
     */
    public boolean hasRoomConflict(
            int roomId,
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime,
            String excludedBookingId
    ) {
        validateRoomId(roomId);

        return hasConflict(
                BookingTable.ROOM_ID,
                String.valueOf(roomId),
                bookingDate,
                startTime,
                endTime,
                excludedBookingId
        );
    }

    /**
     * Checks whether a user already has an overlapping
     * pending or confirmed booking.
     */
    public boolean hasOwnerConflict(
            long ownerUserId,
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime,
            String excludedBookingId
    ) {
        validateUserId(ownerUserId);

        return hasConflict(
                BookingTable.OWNER_USER_ID,
                String.valueOf(ownerUserId),
                bookingDate,
                startTime,
                endTime,
                excludedBookingId
        );
    }

    /**
     * Checks overlapping half-open time intervals.
     *
     * Existing start < requested end
     * Existing end > requested start
     */
    private boolean hasConflict(
            String targetColumn,
            String targetValue,
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime,
            String excludedBookingId
    ) {
        validateSlot(bookingDate, startTime, endTime);

        StringBuilder selection = new StringBuilder();

        selection.append(targetColumn)
                .append(" = ? AND ")
                .append(BookingTable.BOOKING_DATE)
                .append(" = ? AND ")
                .append(BookingTable.STATUS)
                .append(" IN (?, ?) AND ")
                .append(BookingTable.START_TIME)
                .append(" < ? AND ")
                .append(BookingTable.END_TIME)
                .append(" > ?");

        List<String> arguments = new ArrayList<>();

        arguments.add(targetValue);
        arguments.add(bookingDate.toString());
        arguments.add(Booking.STATUS_PENDING);
        arguments.add(Booking.STATUS_CONFIRMED);
        arguments.add(endTime.format(TIME_FORMAT));
        arguments.add(startTime.format(TIME_FORMAT));

        if (excludedBookingId != null
                && !excludedBookingId.trim().isEmpty()) {

            selection.append(" AND ")
                    .append(BookingTable.BOOKING_ID)
                    .append(" != ?");

            arguments.add(excludedBookingId.trim());
        }

        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        try (Cursor cursor = db.query(
                BookingTable.TABLE_NAME,
                new String[]{BookingTable.BOOKING_ID},
                selection.toString(),
                arguments.toArray(new String[0]),
                null,
                null,
                null,
                "1"
        )) {
            return cursor.moveToFirst();
        }
    }

    // QUERY HELPERS

    private List<Booking> queryBookings(
            String selection,
            String[] selectionArgs
    ) {
        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        List<Booking> bookings = new ArrayList<>();

        try (Cursor cursor = db.query(
                BookingTable.TABLE_NAME,
                PROJECTION,
                selection,
                selectionArgs,
                null,
                null,
                SORT_ORDER
        )) {
            while (cursor.moveToNext()) {
                bookings.add(mapBooking(cursor));
            }
        }

        return bookings;
    }

    private Booking mapBooking(Cursor cursor) {

        return new Booking(
                readString(
                        cursor,
                        BookingTable.BOOKING_ID
                ),

                cursor.getInt(
                        cursor.getColumnIndexOrThrow(
                                BookingTable.ROOM_ID
                        )
                ),

                cursor.getLong(
                        cursor.getColumnIndexOrThrow(
                                BookingTable.OWNER_USER_ID
                        )
                ),

                cursor.getLong(
                        cursor.getColumnIndexOrThrow(
                                BookingTable.CREATED_BY_USER_ID
                        )
                ),

                LocalDate.parse(
                        readString(
                                cursor,
                                BookingTable.BOOKING_DATE
                        )
                ),

                LocalTime.parse(
                        readString(
                                cursor,
                                BookingTable.START_TIME
                        )
                ),

                LocalTime.parse(
                        readString(
                                cursor,
                                BookingTable.END_TIME
                        )
                ),

                readString(
                        cursor,
                        BookingTable.STATUS
                ),

                cursor.getInt(
                        cursor.getColumnIndexOrThrow(
                                BookingTable.IS_SPECIAL
                        )
                ) == 1,

                readString(
                        cursor,
                        BookingTable.CREATED_AT
                ),

                readString(
                        cursor,
                        BookingTable.UPDATED_AT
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

    // DATA VALIDATION

    private static String requireBookingId(
            String bookingId
    ) {
        if (bookingId == null
                || bookingId.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "Booking ID is required"
            );
        }

        return bookingId.trim();
    }

    private static void validateRoomId(int roomId) {

        if (roomId <= 0) {
            throw new IllegalArgumentException(
                    "A positive room ID is required"
            );
        }
    }

    private static void validateUserId(long userId) {

        if (userId <= 0) {
            throw new IllegalArgumentException(
                    "A positive user ID is required"
            );
        }
    }

    private static void validateDate(LocalDate bookingDate) {

        if (bookingDate == null) {
            throw new IllegalArgumentException(
                    "Booking date is required"
            );
        }

        if (bookingDate.getYear() < 1
                || bookingDate.getYear() > 9999) {

            throw new IllegalArgumentException(
                    "Booking date is outside the supported range"
            );
        }
    }

    private static void validateSlot(
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime
    ) {
        validateDate(bookingDate);

        if (startTime == null || endTime == null) {
            throw new IllegalArgumentException(
                    "Start time and end time are required"
            );
        }

        if (!startTime.isBefore(endTime)) {
            throw new IllegalArgumentException(
                    "Start time must be before end time"
            );
        }

        if (startTime.isBefore(OPEN_TIME)
                || endTime.isAfter(CLOSE_TIME)) {

            throw new IllegalArgumentException(
                    "Booking must be within operating hours"
            );
        }

        if (!isHalfHourBoundary(startTime)
                || !isHalfHourBoundary(endTime)) {

            throw new IllegalArgumentException(
                    "Booking times must use 30-minute intervals"
            );
        }
    }

    private static boolean isHalfHourBoundary(
            LocalTime time
    ) {
        return time.getMinute() % 30 == 0
                && time.getSecond() == 0
                && time.getNano() == 0;
    }

    private static void validateStatus(String status) {

        if (!Booking.STATUS_PENDING.equals(status)
                && !Booking.STATUS_CONFIRMED.equals(status)
                && !Booking.STATUS_CANCELLED.equals(status)
                && !Booking.STATUS_REJECTED.equals(status)
                && !Booking.STATUS_WITHDRAWN.equals(status)
                && !Booking.STATUS_EXPIRED.equals(status)) {

            throw new IllegalArgumentException(
                    "Unsupported booking status"
            );
        }
    }
}
