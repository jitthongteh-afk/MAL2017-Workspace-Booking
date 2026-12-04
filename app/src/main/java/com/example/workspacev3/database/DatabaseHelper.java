
package com.example.workspacev3.database;

import android.content.ContentValues;
import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteOpenHelper;

import com.example.workspacev3.database.DatabaseContract.UserTable;
import com.example.workspacev3.database.DatabaseContract.RoomTable;
import com.example.workspacev3.database.DatabaseContract.BookingTable;
import com.example.workspacev3.database.DatabaseContract.RequestTable;
import com.example.workspacev3.database.DatabaseContract.HistoryTable;

/**
 * Creates and manages the local Workspace booking database.
 * Enforces relational integrity and initialises room information.
 *
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class DatabaseHelper extends SQLiteOpenHelper {

    public DatabaseHelper(Context context) {
        this(context, DatabaseContract.DATABASE_NAME);
    }

    DatabaseHelper(Context context, String databaseName) {
        super(
                context.getApplicationContext(),
                databaseName,
                null,
                DatabaseContract.DATABASE_VERSION
        );
    }

    /**
     * Enables foreign key enforcement for every database connection.
     */
    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    /**
     * Creates the database schema when the database is first opened.
     */
    @Override
    public void onCreate(SQLiteDatabase db) {
        createUserTable(db);
        createRoomTable(db);
        createBookingTable(db);
        createRequestTable(db);
        createHistoryTable(db);

        createIndexes(db);
        seedRooms(db);
    }

    /**
     * Requires an explicit migration when the schema version changes.
     * Existing data must not be destroyed automatically.
     */
    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new SQLiteException(
                "Unsupported database migration from version "
                        + oldVersion + " to " + newVersion
        );
    }

    /**
     * Builds a foreign key constraint with restricted deletion.
     */
    private static String foreignKey(
            String column,
            String referencedTable,
            String referencedColumn
    ) {
        return "FOREIGN KEY (" + column + ") REFERENCES "
                + referencedTable + "(" + referencedColumn + ")"
                + " ON DELETE RESTRICT";
    }

    /**
     * Creates local user references without storing credentials.
     */
    private void createUserTable(SQLiteDatabase db) {

        String sql = "CREATE TABLE " + UserTable.TABLE_NAME + " ("

                + UserTable.LOCAL_USER_ID
                + " INTEGER PRIMARY KEY AUTOINCREMENT, "

                + UserTable.REMOTE_USER_ID
                + " TEXT UNIQUE, "

                + UserTable.DISPLAY_NAME
                + " TEXT NOT NULL, "

                + UserTable.EMAIL
                + " TEXT NOT NULL COLLATE NOCASE UNIQUE, "

                + UserTable.ROLE
                + " TEXT NOT NULL CHECK ("
                + UserTable.ROLE
                + " IN ('EMPLOYEE', 'MANAGER'))"

                + ")";

        db.execSQL(sql);
    }

    /**
     * Creates the meeting and seminar room table.
     */
    private void createRoomTable(SQLiteDatabase db) {

        String sql = "CREATE TABLE " + RoomTable.TABLE_NAME + " ("

                + RoomTable.ROOM_ID
                + " INTEGER PRIMARY KEY, "

                + RoomTable.ROOM_NAME
                + " TEXT NOT NULL UNIQUE, "

                + RoomTable.ROOM_TYPE
                + " TEXT NOT NULL CHECK ("
                + RoomTable.ROOM_TYPE
                + " IN ('MEETING', 'SEMINAR')), "

                + RoomTable.CAPACITY
                + " INTEGER NOT NULL CHECK ("
                + RoomTable.CAPACITY + " > 0), "

                + RoomTable.IS_ACTIVE
                + " INTEGER NOT NULL DEFAULT 1 CHECK ("
                + RoomTable.IS_ACTIVE + " IN (0, 1))"

                + ")";

        db.execSQL(sql);
    }

    /**
     * Creates the main booking table and its relational constraints.
     */
    private void createBookingTable(SQLiteDatabase db) {

        String sql = "CREATE TABLE " + BookingTable.TABLE_NAME + " ("

                + BookingTable.BOOKING_ID
                + " TEXT PRIMARY KEY NOT NULL, "

                + BookingTable.ROOM_ID
                + " INTEGER NOT NULL, "

                + BookingTable.OWNER_USER_ID
                + " INTEGER NOT NULL, "

                + BookingTable.CREATED_BY_USER_ID
                + " INTEGER NOT NULL, "

                + BookingTable.BOOKING_DATE
                + " TEXT NOT NULL CHECK ("
                + BookingTable.BOOKING_DATE
                + " GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'), "

                + BookingTable.START_TIME
                + " TEXT NOT NULL, "

                + BookingTable.END_TIME
                + " TEXT NOT NULL, "

                + BookingTable.STATUS
                + " TEXT NOT NULL CHECK ("
                + BookingTable.STATUS
                + " IN ('PENDING', 'CONFIRMED', 'CANCELLED', "
                + "'REJECTED', 'WITHDRAWN', 'EXPIRED')), "

                + BookingTable.IS_SPECIAL
                + " INTEGER NOT NULL DEFAULT 0 CHECK ("
                + BookingTable.IS_SPECIAL + " IN (0, 1)), "

                + BookingTable.CREATED_AT
                + " TEXT NOT NULL, "

                + BookingTable.UPDATED_AT
                + " TEXT NOT NULL, "

                + "CHECK (" + BookingTable.START_TIME
                + " GLOB '[0-2][0-9]:[03]0'), "

                + "CHECK (" + BookingTable.END_TIME
                + " GLOB '[0-2][0-9]:[03]0'), "

                + "CHECK (" + BookingTable.START_TIME
                + " >= '08:00' AND "
                + BookingTable.END_TIME
                + " <= '18:00' AND "
                + BookingTable.START_TIME
                + " < " + BookingTable.END_TIME + "), "

                + foreignKey(
                        BookingTable.ROOM_ID,
                        RoomTable.TABLE_NAME,
                        RoomTable.ROOM_ID
                ) + ", "

                + foreignKey(
                        BookingTable.OWNER_USER_ID,
                        UserTable.TABLE_NAME,
                        UserTable.LOCAL_USER_ID
                ) + ", "

                + foreignKey(
                        BookingTable.CREATED_BY_USER_ID,
                        UserTable.TABLE_NAME,
                        UserTable.LOCAL_USER_ID
                )

                + ")";

        db.execSQL(sql);
    }

    /**
     * Creates the booking approval and cancellation request table.
     */
    private void createRequestTable(SQLiteDatabase db) {

        String sql = "CREATE TABLE " + RequestTable.TABLE_NAME + " ("

                + RequestTable.REQUEST_ID
                + " TEXT PRIMARY KEY NOT NULL, "

                + RequestTable.BOOKING_ID
                + " TEXT NOT NULL, "

                + RequestTable.REQUESTED_BY_USER_ID
                + " INTEGER NOT NULL, "

                + RequestTable.REQUEST_TYPE
                + " TEXT NOT NULL CHECK ("
                + RequestTable.REQUEST_TYPE
                + " IN ('SPECIAL', 'CANCELLATION')), "

                + RequestTable.STATUS
                + " TEXT NOT NULL DEFAULT 'PENDING' CHECK ("
                + RequestTable.STATUS
                + " IN ('PENDING', 'APPROVED', 'REJECTED', "
                + "'WITHDRAWN', 'EXPIRED', 'SUPERSEDED')), "

                + RequestTable.CREATED_AT
                + " TEXT NOT NULL, "

                + RequestTable.RESOLVED_AT
                + " TEXT, "

                + RequestTable.RESOLVED_BY_USER_ID
                + " INTEGER, "

                + foreignKey(
                        RequestTable.BOOKING_ID,
                        BookingTable.TABLE_NAME,
                        BookingTable.BOOKING_ID
                ) + ", "

                + foreignKey(
                        RequestTable.REQUESTED_BY_USER_ID,
                        UserTable.TABLE_NAME,
                        UserTable.LOCAL_USER_ID
                ) + ", "

                + foreignKey(
                        RequestTable.RESOLVED_BY_USER_ID,
                        UserTable.TABLE_NAME,
                        UserTable.LOCAL_USER_ID
                )

                + ")";

        db.execSQL(sql);
    }

    /**
     * Creates structured booking history for user-initiated changes.
     */
    private void createHistoryTable(SQLiteDatabase db) {

        String sql = "CREATE TABLE " + HistoryTable.TABLE_NAME + " ("

                + HistoryTable.HISTORY_ID
                + " INTEGER PRIMARY KEY AUTOINCREMENT, "

                + HistoryTable.BOOKING_ID
                + " TEXT NOT NULL, "

                + HistoryTable.CHANGED_BY_USER_ID
                + " INTEGER NOT NULL, "

                + HistoryTable.ACTION_TYPE
                + " TEXT NOT NULL, "

                + HistoryTable.OLD_ROOM_ID + " INTEGER, "
                + HistoryTable.NEW_ROOM_ID + " INTEGER, "

                + HistoryTable.OLD_DATE + " TEXT, "
                + HistoryTable.NEW_DATE + " TEXT, "

                + HistoryTable.OLD_START_TIME + " TEXT, "
                + HistoryTable.OLD_END_TIME + " TEXT, "

                + HistoryTable.NEW_START_TIME + " TEXT, "
                + HistoryTable.NEW_END_TIME + " TEXT, "

                + HistoryTable.OLD_STATUS + " TEXT, "
                + HistoryTable.NEW_STATUS + " TEXT, "

                + HistoryTable.REASON + " TEXT, "

                + HistoryTable.CHANGED_AT
                + " TEXT NOT NULL, "

                + foreignKey(
                        HistoryTable.BOOKING_ID,
                        BookingTable.TABLE_NAME,
                        BookingTable.BOOKING_ID
                ) + ", "

                + foreignKey(
                        HistoryTable.CHANGED_BY_USER_ID,
                        UserTable.TABLE_NAME,
                        UserTable.LOCAL_USER_ID
                ) + ", "

                + foreignKey(
                        HistoryTable.OLD_ROOM_ID,
                        RoomTable.TABLE_NAME,
                        RoomTable.ROOM_ID
                ) + ", "

                + foreignKey(
                        HistoryTable.NEW_ROOM_ID,
                        RoomTable.TABLE_NAME,
                        RoomTable.ROOM_ID
                )

                + ")";

        db.execSQL(sql);
    }

    /**
     * Creates indexes for common availability and history queries.
     */
    private void createIndexes(SQLiteDatabase db) {

        db.execSQL(
                "CREATE INDEX idx_bookings_room_date "
                        + "ON " + BookingTable.TABLE_NAME + "("
                        + BookingTable.ROOM_ID + ", "
                        + BookingTable.BOOKING_DATE + ", "
                        + BookingTable.STATUS + ", "
                        + BookingTable.START_TIME + ", "
                        + BookingTable.END_TIME + ")"
        );

        db.execSQL(
                "CREATE INDEX idx_bookings_owner_date "
                        + "ON " + BookingTable.TABLE_NAME + "("
                        + BookingTable.OWNER_USER_ID + ", "
                        + BookingTable.BOOKING_DATE + ", "
                        + BookingTable.STATUS + ", "
                        + BookingTable.START_TIME + ", "
                        + BookingTable.END_TIME + ")"
        );

        db.execSQL(
                "CREATE INDEX idx_requests_booking "
                        + "ON " + RequestTable.TABLE_NAME + "("
                        + RequestTable.BOOKING_ID + ", "
                        + RequestTable.STATUS + ")"
        );

        db.execSQL(
                "CREATE INDEX idx_requests_status "
                        + "ON " + RequestTable.TABLE_NAME + "("
                        + RequestTable.STATUS + ", "
                        + RequestTable.REQUEST_TYPE + ")"
        );

        db.execSQL(
                "CREATE UNIQUE INDEX idx_unique_pending_request "
                        + "ON " + RequestTable.TABLE_NAME + "("
                        + RequestTable.BOOKING_ID + ", "
                        + RequestTable.REQUEST_TYPE + ") "
                        + "WHERE " + RequestTable.STATUS
                        + " = 'PENDING'"
        );

        db.execSQL(
                "CREATE INDEX idx_history_booking "
                        + "ON " + HistoryTable.TABLE_NAME + "("
                        + HistoryTable.BOOKING_ID + ", "
                        + HistoryTable.CHANGED_AT + ")"
        );
    }

    /**
     * Inserts the seven rooms defined in the coursework scenario.
     * This method runs only during initial database creation.
     */
    private void seedRooms(SQLiteDatabase db) {

        insertRoom(db, 1, "Meeting Room 1", "MEETING", 8);
        insertRoom(db, 2, "Meeting Room 2", "MEETING", 6);
        insertRoom(db, 3, "Meeting Room 3", "MEETING", 10);
        insertRoom(db, 4, "Meeting Room 4", "MEETING", 8);
        insertRoom(db, 5, "Meeting Room 5", "MEETING", 6);

        insertRoom(db, 6, "Seminar Room 1", "SEMINAR", 24);
        insertRoom(db, 7, "Seminar Room 2", "SEMINAR", 30);
    }

    /**
     * Inserts one initial room using parameterised values.
     */
    private void insertRoom(
            SQLiteDatabase db,
            int roomId,
            String roomName,
            String roomType,
            int capacity
    ) {
        ContentValues values = new ContentValues();

        values.put(RoomTable.ROOM_ID, roomId);
        values.put(RoomTable.ROOM_NAME, roomName);
        values.put(RoomTable.ROOM_TYPE, roomType);
        values.put(RoomTable.CAPACITY, capacity);
        values.put(RoomTable.IS_ACTIVE, 1);

        db.insertOrThrow(
                RoomTable.TABLE_NAME,
                null,
                values
        );
    }
}
