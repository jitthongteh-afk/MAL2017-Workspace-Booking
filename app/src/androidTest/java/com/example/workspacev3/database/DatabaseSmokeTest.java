
package com.example.workspacev3.database;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import android.database.DatabaseUtils;
import com.example.workspacev3.model.Room;
import com.example.workspacev3.repository.RoomRepository;
import com.example.workspacev3.model.UserReference;
import com.example.workspacev3.repository.UserReferenceRepository;

import java.util.List;
import java.util.UUID;

/**
 * Verifies the SQLite schema using an isolated Android database.
 * Tests relational constraints, CRUD, persistence and transactions.
 *
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class DatabaseSmokeTest {

    private DatabaseSmokeTest() {
    }

    private static void require(
            boolean condition,
            String description,
            StringBuilder report
    ) {
        if (!condition) {
            throw new AssertionError(description);
        }

        report.append("PASS | ")
                .append(description)
                .append("\n");
    }

    private static long scalar(SQLiteDatabase db, String sql) {
        return DatabaseUtils.longForQuery(db, sql, null);
    }

    private static void expectConstraint(
            SQLiteDatabase db,
            String sql,
            String description,
            StringBuilder report
    ) {
        boolean rejected = false;

        try {
            db.execSQL(sql);
        } catch (SQLiteConstraintException expected) {
            rejected = true;
        }

        require(rejected, description, report);
    }

    public static String run(Context context) {

        String databaseName =
                "workspace_test_" + UUID.randomUUID() + ".db";

        StringBuilder report = new StringBuilder();

        DatabaseHelper helper =
                new DatabaseHelper(context, databaseName);

        try {
            SQLiteDatabase db = helper.getWritableDatabase();

            require(
                    db.isOpen(),
                    "Database opened successfully",
                    report
            );

            require(
                    db.getVersion() == 1,
                    "Database version is 1",
                    report
            );

            require(
                    scalar(db, "PRAGMA foreign_keys") == 1,
                    "Foreign key enforcement enabled",
                    report
            );

            require(
                    scalar(db,
                            "SELECT COUNT(*) FROM sqlite_master "
                            + "WHERE type = 'table' AND name IN "
                            + "('user_references', 'rooms', 'bookings', "
                            + "'requests', 'booking_history')") == 5,
                    "All five application tables created",
                    report
            );

            require(
                    scalar(db,
                            "SELECT COUNT(*) FROM sqlite_master "
                            + "WHERE type = 'index' "
                            + "AND name GLOB 'idx_*'") == 6,
                    "All six explicit indexes created",
                    report
            );

            require(
                    scalar(db, "SELECT COUNT(*) FROM rooms") == 7,
                    "Seven initial room records",
                    report
            );

            require(
                    scalar(db,
                            "SELECT COUNT(*) FROM rooms "
                            + "WHERE room_type = 'MEETING'") == 5,
                    "Five meeting rooms",
                    report
            );

            require(
                    scalar(db,
                            "SELECT COUNT(*) FROM rooms "
                            + "WHERE room_type = 'SEMINAR'") == 2,
                    "Two seminar rooms",
                    report
            );

            require(
                    scalar(db,
                            "SELECT SUM(capacity) FROM rooms") == 92,
                    "Initial room capacities verified",
                    report
            );

// Verify the room repository against the isolated SQLite database.
            RoomRepository roomRepository = new RoomRepository(helper);

            List<Room> allRooms = roomRepository.getAllRooms();

            require(
                    allRooms.size() == 7
                            && allRooms.get(0).getId() == 1
                            && allRooms.get(6).getId() == 7,
                    "Repository returns seven rooms in ID order",
                    report
            );

            Room seminarRoom = roomRepository.findById(6);

            require(
                    seminarRoom != null
                            && "Seminar Room 1".equals(seminarRoom.getName())
                            && seminarRoom.getCapacity() == 24
                            && seminarRoom.isSeminar()
                            && seminarRoom.isActive(),
                    "Repository finds room by ID and maps fields",
                    report
            );

            Room meetingRoom =
                    roomRepository.findByName("Meeting Room 1");

            require(
                    meetingRoom != null
                            && meetingRoom.getId() == 1
                            && meetingRoom.getCapacity() == 8
                            && meetingRoom.isMeeting(),
                    "Repository finds room by name",
                    report
            );

            require(
                    roomRepository.findById(999) == null
                            && roomRepository.findByName("Unknown Room") == null
                            && roomRepository.findByName("") == null
                            && roomRepository.findByName(null) == null,
                    "Repository handles missing and invalid room queries",
                    report
            );

// Temporarily deactivate a room to verify active-room filtering.
            db.execSQL(
                    "UPDATE rooms SET is_active = 0 WHERE room_id = 7"
            );

            try {
                List<Room> activeRooms = roomRepository.getActiveRooms();

                require(
                        activeRooms.size() == 6
                                && activeRooms.stream().noneMatch(
                                room -> room.getId() == 7
                        ),
                        "Repository excludes inactive rooms",
                        report
                );

                Room inactiveRoom = roomRepository.findById(7);

                require(
                        inactiveRoom != null
                                && !inactiveRoom.isActive()
                                && roomRepository.getAllRooms().size() == 7,
                        "Inactive room remains accessible in all-room queries",
                        report
                );

            } finally {
                db.execSQL(
                        "UPDATE rooms SET is_active = 1 WHERE room_id = 7"
                );
            }

            require(
                    roomRepository.getActiveRooms().size() == 7,
                    "Repository returns restored active room",
                    report
            );


            expectConstraint(
                    db,
                    "INSERT INTO rooms VALUES "
                    + "(99, 'Invalid Room', 'MEETING', 0, 1)",
                    "Invalid room capacity rejected",
                    report
            );

            expectConstraint(
                    db,
                    "INSERT INTO user_references "
                    + "(local_user_id, display_name, email, role) "
                    + "VALUES (99, 'Invalid User', "
                    + "'invalid@example.com', 'INVALID')",
                    "Invalid user role rejected",
                    report
            );

            db.execSQL(
                    "INSERT INTO user_references "
                    + "(local_user_id, display_name, email, role) "
                    + "VALUES (1, 'Test Employee', "
                    + "'employee@example.com', 'EMPLOYEE')"
            );

            db.execSQL(
                    "INSERT INTO user_references "
                    + "(local_user_id, display_name, email, role) "
                    + "VALUES (2, 'Test Manager', "
                    + "'manager@example.com', 'MANAGER')"
            );

            require(
                    scalar(db,
                            "SELECT COUNT(*) FROM user_references") == 2,
                    "Test user references created",
                    report
            );

            expectConstraint(
                    db,
                    "INSERT INTO user_references "
                    + "(display_name, email, role) "
                    + "VALUES ('Duplicate', "
                    + "'EMPLOYEE@example.com', 'EMPLOYEE')",
                    "Duplicate email rejected",
                    report
            );

// Verify local user repository operations.
            UserReferenceRepository userRepository =
                    new UserReferenceRepository(helper);

            long repositoryUserId =
                    userRepository.createUserReference(
                            "TEST-REMOTE-001",
                            "Repository Employee",
                            "repository@example.com",
                            UserReference.ROLE_EMPLOYEE
                    );

            UserReference repositoryUser =
                    userRepository.findByLocalId(repositoryUserId);

            require(
                    repositoryUserId > 0
                            && repositoryUser != null
                            && repositoryUser.isEmployee()
                            && "Repository Employee".equals(
                            repositoryUser.getDisplayName()
                    ),
                    "User repository creates and reads user reference",
                    report
            );

            UserReference remoteUser =
                    userRepository.findByRemoteId("TEST-REMOTE-001");

            require(
                    remoteUser != null
                            && remoteUser.getLocalUserId()
                            == repositoryUserId
                            && remoteUser.hasRemoteReference(),
                    "User repository finds remote user reference",
                    report
            );

            UserReference emailUser =
                    userRepository.findByEmail(
                            " REPOSITORY@EXAMPLE.COM "
                    );

            require(
                    emailUser != null
                            && emailUser.getLocalUserId()
                            == repositoryUserId,
                    "User repository normalises email lookup",
                    report
            );

            require(
                    userRepository.getAllUsers().size() == 3
                            && userRepository.getEmployees().size() == 2
                            && userRepository.getEmployees()
                            .stream()
                            .allMatch(UserReference::isEmployee),
                    "User repository filters employee records",
                    report
            );

            boolean profileUpdated = userRepository.updateProfile(
                    repositoryUserId,
                    "Updated Employee",
                    "updated@example.com"
            );

            UserReference updatedUser =
                    userRepository.findByLocalId(repositoryUserId);

            require(
                    profileUpdated
                            && updatedUser != null
                            && "Updated Employee".equals(
                            updatedUser.getDisplayName()
                    )
                            && "updated@example.com".equals(
                            updatedUser.getEmail()
                    )
                            && "TEST-REMOTE-001".equals(
                            updatedUser.getRemoteUserId()
                    )
                            && updatedUser.isEmployee()
                            && userRepository.findByEmail(
                            "repository@example.com"
                    ) == null,
                    "User repository updates profile and preserves identity",
                    report
            );

            require(
                    userRepository.findByLocalId(-1) == null
                            && userRepository.findByLocalId(
                            Long.MAX_VALUE
                    ) == null
                            && userRepository.findByEmail(null) == null
                            && userRepository.findByRemoteId(null) == null
                            && !userRepository.updateProfile(
                            Long.MAX_VALUE,
                            "Missing User",
                            "missing@example.com"
                    ),
                    "User repository handles missing user records",
                    report
            );

            boolean duplicateEmailRejected = false;

            try {
                userRepository.createUserReference(
                        "TEST-REMOTE-002",
                        "Duplicate Email",
                        "UPDATED@EXAMPLE.COM",
                        UserReference.ROLE_EMPLOYEE
                );
            } catch (SQLiteConstraintException expected) {
                duplicateEmailRejected = true;
            }

            require(
                    duplicateEmailRejected,
                    "User repository rejects duplicate email",
                    report
            );

            boolean duplicateRemoteIdRejected = false;

            try {
                userRepository.createUserReference(
                        "TEST-REMOTE-001",
                        "Duplicate Remote ID",
                        "duplicate@example.com",
                        UserReference.ROLE_EMPLOYEE
                );
            } catch (SQLiteConstraintException expected) {
                duplicateRemoteIdRejected = true;
            }

            require(
                    duplicateRemoteIdRejected,
                    "User repository rejects duplicate remote identifier",
                    report
            );

            long localOnlyUserId =
                    userRepository.createUserReference(
                            null,
                            "Local Test User",
                            "local@example.com",
                            UserReference.ROLE_EMPLOYEE
                    );

            UserReference localOnlyUser =
                    userRepository.findByLocalId(localOnlyUserId);

            require(
                    localOnlyUser != null
                            && !localOnlyUser.hasRemoteReference()
                            && localOnlyUser.getRemoteUserId() == null,
                    "User repository supports local-only references",
                    report
            );

            boolean firstDeleted =
                    userRepository.deleteUnreferencedUser(
                            repositoryUserId
                    );

            boolean secondDeleted =
                    userRepository.deleteUnreferencedUser(
                            localOnlyUserId
                    );

            require(
                    firstDeleted
                            && secondDeleted
                            && userRepository.findByLocalId(
                            repositoryUserId
                    ) == null
                            && userRepository.findByLocalId(
                            localOnlyUserId
                    ) == null
                            && !userRepository.deleteUnreferencedUser(
                            repositoryUserId
                    )
                            && userRepository.getAllUsers().size() == 2,
                    "User repository deletes disposable user references",
                    report
            );


            String bookingInsert =
                    "INSERT INTO bookings "
                    + "(booking_id, room_id, owner_user_id, "
                    + "created_by_user_id, booking_date, "
                    + "start_time, end_time, status, "
                    + "is_special, created_at, updated_at) ";

            expectConstraint(
                    db,
                    bookingInsert
                    + "VALUES ('INVALID-FK', 999, 1, 1, "
                    + "'2099-01-01', '09:00', '10:00', "
                    + "'CONFIRMED', 0, CURRENT_TIMESTAMP, "
                    + "CURRENT_TIMESTAMP)",
                    "Booking with invalid room rejected",
                    report
            );

            expectConstraint(
                    db,
                    bookingInsert
                    + "VALUES ('INVALID-TIME', 1, 1, 1, "
                    + "'2099-01-01', '09:15', '10:00', "
                    + "'CONFIRMED', 0, CURRENT_TIMESTAMP, "
                    + "CURRENT_TIMESTAMP)",
                    "Invalid time interval rejected",
                    report
            );

            db.execSQL(
                    bookingInsert
                    + "VALUES ('TEST-BK-001', 1, 1, 1, "
                    + "'2099-01-01', '09:00', '10:00', "
                    + "'CONFIRMED', 0, CURRENT_TIMESTAMP, "
                    + "CURRENT_TIMESTAMP)"
            );

            require(
                    scalar(db,
                            "SELECT COUNT(*) FROM bookings "
                            + "WHERE booking_id = 'TEST-BK-001'") == 1,
                    "CREATE booking record",
                    report
            );

            try (Cursor cursor = db.rawQuery(
                    "SELECT room_id, status FROM bookings "
                    + "WHERE booking_id = ?",
                    new String[]{"TEST-BK-001"}
            )) {
                require(
                        cursor.moveToFirst()
                                && cursor.getInt(0) == 1
                                && "CONFIRMED".equals(cursor.getString(1)),
                        "READ booking record",
                        report
                );
            }

            db.execSQL(
                    "UPDATE bookings SET room_id = 2, "
                    + "updated_at = CURRENT_TIMESTAMP "
                    + "WHERE booking_id = 'TEST-BK-001'"
            );

            require(
                    scalar(db,
                            "SELECT room_id FROM bookings "
                            + "WHERE booking_id = 'TEST-BK-001'") == 2,
                    "UPDATE booking record",
                    report
            );

            db.execSQL(
                    "INSERT INTO requests "
                    + "(request_id, booking_id, requested_by_user_id, "
                    + "request_type, status, created_at) "
                    + "VALUES ('TEST-RQ-001', 'TEST-BK-001', 1, "
                    + "'CANCELLATION', 'PENDING', CURRENT_TIMESTAMP)"
            );

            require(
                    scalar(db,
                            "SELECT COUNT(*) FROM requests") == 1,
                    "Cancellation request created",
                    report
            );

            expectConstraint(
                    db,
                    "INSERT INTO requests "
                    + "(request_id, booking_id, requested_by_user_id, "
                    + "request_type, status, created_at) "
                    + "VALUES ('TEST-RQ-002', 'TEST-BK-001', 1, "
                    + "'CANCELLATION', 'PENDING', CURRENT_TIMESTAMP)",
                    "Duplicate pending request rejected",
                    report
            );

            db.execSQL(
                    "INSERT INTO booking_history "
                    + "(booking_id, changed_by_user_id, action_type, "
                    + "old_room_id, new_room_id, reason, changed_at) "
                    + "VALUES ('TEST-BK-001', 2, 'EDIT', 1, 2, "
                    + "'Test room change', CURRENT_TIMESTAMP)"
            );

            require(
                    scalar(db,
                            "SELECT COUNT(*) FROM booking_history") == 1,
                    "Booking history created",
                    report
            );

            expectConstraint(
                    db,
                    "DELETE FROM bookings "
                    + "WHERE booking_id = 'TEST-BK-001'",
                    "Referenced booking deletion restricted",
                    report
            );

            db.beginTransaction();

            try {
                db.execSQL(
                        "UPDATE bookings SET room_id = 3 "
                        + "WHERE booking_id = 'TEST-BK-001'"
                );

                // Intentionally omit setTransactionSuccessful().
            } finally {
                db.endTransaction();
            }

            require(
                    scalar(db,
                            "SELECT room_id FROM bookings "
                            + "WHERE booking_id = 'TEST-BK-001'") == 2,
                    "Transaction rollback verified",
                    report
            );

            helper.close();

            helper = new DatabaseHelper(context, databaseName);
            db = helper.getWritableDatabase();

            require(
                    scalar(db,
                            "SELECT room_id FROM bookings "
                            + "WHERE booking_id = 'TEST-BK-001'") == 2,
                    "Booking persisted after database reopening",
                    report
            );

            require(
                    scalar(db, "SELECT COUNT(*) FROM rooms") == 7,
                    "Room initialisation did not duplicate records",
                    report
            );

            db.execSQL(
                    "DELETE FROM booking_history "
                    + "WHERE booking_id = 'TEST-BK-001'"
            );

            db.execSQL(
                    "DELETE FROM requests "
                    + "WHERE booking_id = 'TEST-BK-001'"
            );

            db.execSQL(
                    "DELETE FROM bookings "
                    + "WHERE booking_id = 'TEST-BK-001'"
            );

            require(
                    scalar(db,
                            "SELECT COUNT(*) FROM bookings "
                            + "WHERE booking_id = 'TEST-BK-001'") == 0,
                    "DELETE booking record",
                    report
            );

            try (Cursor cursor =
                         db.rawQuery("PRAGMA foreign_key_check", null)) {

                require(
                        !cursor.moveToFirst(),
                        "No foreign key violations",
                        report
                );
            }

            report.append("\n")
                    .append("PASS: All SQLite foundation tests passed.")
                    .append("\n");

            return report.toString();

        } finally {
            helper.close();
            context.deleteDatabase(databaseName);
        }
    }
}
