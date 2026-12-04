
package com.example.workspacev3.repository;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.workspacev3.database.DatabaseContract.RoomTable;
import com.example.workspacev3.database.DatabaseHelper;
import com.example.workspacev3.model.Room;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Provides read access to room records stored in SQLite.
 * Database operations must be called from a worker thread.
 *
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class RoomRepository {

    private final DatabaseHelper databaseHelper;

    private static final String[] PROJECTION = {
            RoomTable.ROOM_ID,
            RoomTable.ROOM_NAME,
            RoomTable.ROOM_TYPE,
            RoomTable.CAPACITY,
            RoomTable.IS_ACTIVE
    };

    public RoomRepository(DatabaseHelper databaseHelper) {
        this.databaseHelper = Objects.requireNonNull(
                databaseHelper,
                "DatabaseHelper is required"
        );
    }

    /**
     * Returns all room records ordered by room ID.
     */
    public List<Room> getAllRooms() {
        return queryRooms(null, null);
    }

    /**
     * Returns rooms currently enabled for booking.
     */
    public List<Room> getActiveRooms() {
        return queryRooms(
                RoomTable.IS_ACTIVE + " = ?",
                new String[]{"1"}
        );
    }

    /**
     * Finds a room by its unique database identifier.
     * Returns null when the room does not exist.
     */
    public Room findById(int roomId) {
        return findRoom(
                RoomTable.ROOM_ID + " = ?",
                new String[]{String.valueOf(roomId)}
        );
    }

    /**
     * Finds a room by its exact name.
     * Returns null when the room does not exist.
     */
    public Room findByName(String roomName) {

        if (roomName == null || roomName.trim().isEmpty()) {
            return null;
        }

        return findRoom(
                RoomTable.ROOM_NAME + " = ?",
                new String[]{roomName.trim()}
        );
    }

    /**
     * Executes a room query and converts rows into model objects.
     */
    private List<Room> queryRooms(
            String selection,
            String[] selectionArgs
    ) {
        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        List<Room> rooms = new ArrayList<>();

        try (Cursor cursor = db.query(
                RoomTable.TABLE_NAME,
                PROJECTION,
                selection,
                selectionArgs,
                null,
                null,
                RoomTable.ROOM_ID + " ASC"
        )) {

            while (cursor.moveToNext()) {
                rooms.add(mapRoom(cursor));
            }
        }

        return rooms;
    }

    /**
     * Returns the first matching room or null.
     */
    private Room findRoom(
            String selection,
            String[] selectionArgs
    ) {
        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        try (Cursor cursor = db.query(
                RoomTable.TABLE_NAME,
                PROJECTION,
                selection,
                selectionArgs,
                null,
                null,
                null,
                "1"
        )) {

            if (cursor.moveToFirst()) {
                return mapRoom(cursor);
            }

            return null;
        }
    }

    /**
     * Maps a SQLite row to an immutable Room object.
     */
    private Room mapRoom(Cursor cursor) {

        int id = cursor.getInt(
                cursor.getColumnIndexOrThrow(
                        RoomTable.ROOM_ID
                )
        );

        String name = cursor.getString(
                cursor.getColumnIndexOrThrow(
                        RoomTable.ROOM_NAME
                )
        );

        String type = cursor.getString(
                cursor.getColumnIndexOrThrow(
                        RoomTable.ROOM_TYPE
                )
        );

        int capacity = cursor.getInt(
                cursor.getColumnIndexOrThrow(
                        RoomTable.CAPACITY
                )
        );

        boolean active = cursor.getInt(
                cursor.getColumnIndexOrThrow(
                        RoomTable.IS_ACTIVE
                )
        ) == 1;

        return new Room(
                id,
                name,
                type,
                capacity,
                active
        );
    }
}
