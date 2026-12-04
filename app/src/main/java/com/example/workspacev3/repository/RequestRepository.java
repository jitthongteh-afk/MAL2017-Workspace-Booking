
package com.example.workspacev3.repository;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.workspacev3.database.DatabaseContract.RequestTable;
import com.example.workspacev3.database.DatabaseHelper;
import com.example.workspacev3.model.Request;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Provides SQLite data access for booking requests.
 *
 * The service layer must enforce authorisation, ownership,
 * booking eligibility and transactional state changes.
 *
 * Database operations must be called from a worker thread.
 *
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class RequestRepository {

    private final DatabaseHelper databaseHelper;

    private static final String[] PROJECTION = {
            RequestTable.REQUEST_ID,
            RequestTable.BOOKING_ID,
            RequestTable.REQUESTED_BY_USER_ID,
            RequestTable.REQUEST_TYPE,
            RequestTable.STATUS,
            RequestTable.CREATED_AT,
            RequestTable.RESOLVED_AT,
            RequestTable.RESOLVED_BY_USER_ID
    };

    private static final String SORT_ORDER =
            RequestTable.CREATED_AT + " DESC, "
                    + RequestTable.REQUEST_ID + " DESC";

    public RequestRepository(
            DatabaseHelper databaseHelper
    ) {
        this.databaseHelper = Objects.requireNonNull(
                databaseHelper,
                "DatabaseHelper is required"
        );
    }

    // CREATE

    /**
     * Creates a new pending request.
     */
    public Request createRequest(
            String requestId,
            String bookingId,
            long requestedByUserId,
            String requestType
    ) {
        String id = requireText(requestId, "Request ID");

        String booking = requireText(
                bookingId,
                "Booking ID"
        );

        validateUserId(requestedByUserId);
        validateRequestType(requestType);

        String timestamp = Instant.now().toString();

        ContentValues values = new ContentValues();

        values.put(RequestTable.REQUEST_ID, id);

        values.put(
                RequestTable.BOOKING_ID,
                booking
        );

        values.put(
                RequestTable.REQUESTED_BY_USER_ID,
                requestedByUserId
        );

        values.put(
                RequestTable.REQUEST_TYPE,
                requestType
        );

        values.put(
                RequestTable.STATUS,
                Request.STATUS_PENDING
        );

        values.put(
                RequestTable.CREATED_AT,
                timestamp
        );

        values.putNull(RequestTable.RESOLVED_AT);
        values.putNull(RequestTable.RESOLVED_BY_USER_ID);

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        db.insertOrThrow(
                RequestTable.TABLE_NAME,
                null,
                values
        );

        return new Request(
                id,
                booking,
                requestedByUserId,
                requestType,
                Request.STATUS_PENDING,
                timestamp,
                null,
                null
        );
    }

    // READ

    /**
     * Finds a request by its unique identifier.
     */
    public Request findById(String requestId) {

        if (requestId == null
                || requestId.trim().isEmpty()) {
            return null;
        }

        return findRequest(
                RequestTable.REQUEST_ID + " = ?",
                new String[]{requestId.trim()}
        );
    }

    /**
     * Returns all requests.
     */
    public List<Request> getAllRequests() {
        return queryRequests(null, null);
    }

    /**
     * Returns all requests associated with a booking.
     */
    public List<Request> getRequestsByBooking(
            String bookingId
    ) {
        String id = requireText(
                bookingId,
                "Booking ID"
        );

        return queryRequests(
                RequestTable.BOOKING_ID + " = ?",
                new String[]{id}
        );
    }

    /**
     * Returns requests submitted by a particular user.
     */
    public List<Request> getRequestsByUser(
            long userId
    ) {
        validateUserId(userId);

        return queryRequests(
                RequestTable.REQUESTED_BY_USER_ID + " = ?",
                new String[]{String.valueOf(userId)}
        );
    }

    /**
     * Returns requests with the specified status.
     */
    public List<Request> getRequestsByStatus(
            String status
    ) {
        validateStatus(status);

        return queryRequests(
                RequestTable.STATUS + " = ?",
                new String[]{status}
        );
    }

    /**
     * Returns pending requests for manager review.
     */
    public List<Request> getPendingRequests() {
        return getRequestsByStatus(
                Request.STATUS_PENDING
        );
    }

    /**
     * Finds a pending request of a specific type
     * associated with a booking.
     */
    public Request findPendingRequest(
            String bookingId,
            String requestType
    ) {
        String id = requireText(
                bookingId,
                "Booking ID"
        );

        validateRequestType(requestType);

        return findRequest(
                RequestTable.BOOKING_ID + " = ? AND "
                        + RequestTable.REQUEST_TYPE + " = ? AND "
                        + RequestTable.STATUS + " = ?",
                new String[]{
                        id,
                        requestType,
                        Request.STATUS_PENDING
                }
        );
    }

    /**
     * Checks whether a pending request already exists.
     */
    public boolean hasPendingRequest(
            String bookingId,
            String requestType
    ) {
        return findPendingRequest(
                bookingId,
                requestType
        ) != null;
    }

    // UPDATE

    /**
     * Resolves a pending request.
     *
     * A resolved request cannot be resolved again.
     * A system-generated expiry may have no resolving user.
     */
    public boolean resolveRequest(
            String requestId,
            String newStatus,
            Long resolvedByUserId
    ) {
        String id = requireText(
                requestId,
                "Request ID"
        );

        validateStatus(newStatus);

        if (Request.STATUS_PENDING.equals(newStatus)) {
            throw new IllegalArgumentException(
                    "A resolution status is required"
            );
        }

        if (resolvedByUserId == null) {

            if (!Request.STATUS_EXPIRED.equals(newStatus)) {
                throw new IllegalArgumentException(
                        "A resolving user is required"
                );
            }

        } else {
            validateUserId(resolvedByUserId);
        }

        ContentValues values = new ContentValues();

        values.put(
                RequestTable.STATUS,
                newStatus
        );

        values.put(
                RequestTable.RESOLVED_AT,
                Instant.now().toString()
        );

        if (resolvedByUserId == null) {

            values.putNull(
                    RequestTable.RESOLVED_BY_USER_ID
            );

        } else {

            values.put(
                    RequestTable.RESOLVED_BY_USER_ID,
                    resolvedByUserId
            );
        }

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        int affectedRows = db.update(
                RequestTable.TABLE_NAME,
                values,
                RequestTable.REQUEST_ID + " = ? AND "
                        + RequestTable.STATUS + " = ?",
                new String[]{
                        id,
                        Request.STATUS_PENDING
                }
        );

        return affectedRows == 1;
    }

    // DELETE

    /**
     * Permanently deletes a request record.
     *
     * Reserved for controlled data maintenance.
     * Normal user actions must preserve request history.
     */
    public boolean deleteRequest(String requestId) {

        String id = requireText(
                requestId,
                "Request ID"
        );

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        int affectedRows = db.delete(
                RequestTable.TABLE_NAME,
                RequestTable.REQUEST_ID + " = ?",
                new String[]{id}
        );

        return affectedRows == 1;
    }

    // QUERY HELPERS

    private List<Request> queryRequests(
            String selection,
            String[] selectionArgs
    ) {
        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        List<Request> requests = new ArrayList<>();

        try (Cursor cursor = db.query(
                RequestTable.TABLE_NAME,
                PROJECTION,
                selection,
                selectionArgs,
                null,
                null,
                SORT_ORDER
        )) {

            while (cursor.moveToNext()) {
                requests.add(mapRequest(cursor));
            }
        }

        return requests;
    }

    private Request findRequest(
            String selection,
            String[] selectionArgs
    ) {
        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        try (Cursor cursor = db.query(
                RequestTable.TABLE_NAME,
                PROJECTION,
                selection,
                selectionArgs,
                null,
                null,
                SORT_ORDER,
                "1"
        )) {
            if (cursor.moveToFirst()) {
                return mapRequest(cursor);
            }

            return null;
        }
    }

    private Request mapRequest(Cursor cursor) {

        int resolvedUserIndex =
                cursor.getColumnIndexOrThrow(
                        RequestTable.RESOLVED_BY_USER_ID
                );

        Long resolvedByUserId =
                cursor.isNull(resolvedUserIndex)
                        ? null
                        : cursor.getLong(resolvedUserIndex);

        return new Request(
                readString(
                        cursor,
                        RequestTable.REQUEST_ID
                ),

                readString(
                        cursor,
                        RequestTable.BOOKING_ID
                ),

                cursor.getLong(
                        cursor.getColumnIndexOrThrow(
                                RequestTable.REQUESTED_BY_USER_ID
                        )
                ),

                readString(
                        cursor,
                        RequestTable.REQUEST_TYPE
                ),

                readString(
                        cursor,
                        RequestTable.STATUS
                ),

                readString(
                        cursor,
                        RequestTable.CREATED_AT
                ),

                readString(
                        cursor,
                        RequestTable.RESOLVED_AT
                ),

                resolvedByUserId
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

    private static void validateRequestType(
            String requestType
    ) {
        if (!Request.TYPE_SPECIAL.equals(requestType)
                && !Request.TYPE_CANCELLATION.equals(
                requestType
        )) {

            throw new IllegalArgumentException(
                    "Unsupported request type"
            );
        }
    }

    private static void validateStatus(String status) {

        if (!Request.STATUS_PENDING.equals(status)
                && !Request.STATUS_APPROVED.equals(status)
                && !Request.STATUS_REJECTED.equals(status)
                && !Request.STATUS_WITHDRAWN.equals(status)
                && !Request.STATUS_EXPIRED.equals(status)
                && !Request.STATUS_SUPERSEDED.equals(status)) {

            throw new IllegalArgumentException(
                    "Unsupported request status"
            );
        }
    }
}
