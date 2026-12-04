
package com.example.workspacev3.database;

/**
 * Defines the database configuration, table names and column names.
 * Centralises schema identifiers to improve consistency and maintainability.
 *
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class DatabaseContract {

    public static final String DATABASE_NAME = "workspace_booking.db";
    public static final int DATABASE_VERSION = 1;

    private DatabaseContract() {
    }

    /**
     * Stores local references to user accounts without passwords.
     */
    public static final class UserTable {

        public static final String TABLE_NAME = "user_references";

        public static final String LOCAL_USER_ID = "local_user_id";
        public static final String REMOTE_USER_ID = "remote_user_id";
        public static final String DISPLAY_NAME = "display_name";
        public static final String EMAIL = "email";
        public static final String ROLE = "role";

        private UserTable() {
        }
    }

    /**
     * Stores meeting and seminar room information.
     */
    public static final class RoomTable {

        public static final String TABLE_NAME = "rooms";

        public static final String ROOM_ID = "room_id";
        public static final String ROOM_NAME = "room_name";
        public static final String ROOM_TYPE = "room_type";
        public static final String CAPACITY = "capacity";
        public static final String IS_ACTIVE = "is_active";

        private RoomTable() {
        }
    }

    /**
     * Stores room reservations and their current status.
     */
    public static final class BookingTable {

        public static final String TABLE_NAME = "bookings";

        public static final String BOOKING_ID = "booking_id";
        public static final String ROOM_ID = "room_id";
        public static final String OWNER_USER_ID = "owner_user_id";
        public static final String CREATED_BY_USER_ID = "created_by_user_id";
        public static final String BOOKING_DATE = "booking_date";
        public static final String START_TIME = "start_time";
        public static final String END_TIME = "end_time";
        public static final String STATUS = "status";
        public static final String IS_SPECIAL = "is_special";
        public static final String CREATED_AT = "created_at";
        public static final String UPDATED_AT = "updated_at";

        private BookingTable() {
        }
    }

    /**
     * Stores special booking and cancellation requests.
     */
    public static final class RequestTable {

        public static final String TABLE_NAME = "requests";

        public static final String REQUEST_ID = "request_id";
        public static final String BOOKING_ID = "booking_id";
        public static final String REQUESTED_BY_USER_ID = "requested_by_user_id";
        public static final String REQUEST_TYPE = "request_type";
        public static final String STATUS = "status";
        public static final String CREATED_AT = "created_at";
        public static final String RESOLVED_AT = "resolved_at";
        public static final String RESOLVED_BY_USER_ID = "resolved_by_user_id";

        private RequestTable() {
        }
    }

    /**
     * Stores structured booking changes for audit and history purposes.
     */
    public static final class HistoryTable {

        public static final String TABLE_NAME = "booking_history";

        public static final String HISTORY_ID = "history_id";
        public static final String BOOKING_ID = "booking_id";
        public static final String CHANGED_BY_USER_ID = "changed_by_user_id";
        public static final String ACTION_TYPE = "action_type";

        public static final String OLD_ROOM_ID = "old_room_id";
        public static final String NEW_ROOM_ID = "new_room_id";

        public static final String OLD_DATE = "old_date";
        public static final String NEW_DATE = "new_date";

        public static final String OLD_START_TIME = "old_start_time";
        public static final String OLD_END_TIME = "old_end_time";

        public static final String NEW_START_TIME = "new_start_time";
        public static final String NEW_END_TIME = "new_end_time";

        public static final String OLD_STATUS = "old_status";
        public static final String NEW_STATUS = "new_status";

        public static final String REASON = "reason";
        public static final String CHANGED_AT = "changed_at";

        private HistoryTable() {
        }
    }
}
