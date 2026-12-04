
package com.example.workspacev3.repository;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.workspacev3.database.DatabaseContract.UserTable;
import com.example.workspacev3.database.DatabaseHelper;
import com.example.workspacev3.model.UserReference;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Provides CRUD operations for local user references.
 * This repository does not perform authentication or remote authorisation.
 * Database operations must be called from a worker thread.
 *
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class UserReferenceRepository {

    private final DatabaseHelper databaseHelper;

    private static final String[] PROJECTION = {
            UserTable.LOCAL_USER_ID,
            UserTable.REMOTE_USER_ID,
            UserTable.DISPLAY_NAME,
            UserTable.EMAIL,
            UserTable.ROLE
    };

    public UserReferenceRepository(DatabaseHelper databaseHelper) {
        this.databaseHelper = Objects.requireNonNull(
                databaseHelper,
                "DatabaseHelper is required"
        );
    }

    /**
     * Creates a local user reference.
     * The caller must provide a validated user identity and role.
     */
    public long createUserReference(
            String remoteUserId,
            String displayName,
            String email,
            String role
    ) {
        ContentValues values = new ContentValues();

        String remoteId = normaliseRemoteId(remoteUserId);

        if (remoteId == null) {
            values.putNull(UserTable.REMOTE_USER_ID);
        } else {
            values.put(UserTable.REMOTE_USER_ID, remoteId);
        }

        values.put(
                UserTable.DISPLAY_NAME,
                requireText(displayName, "Display name")
        );

        values.put(
                UserTable.EMAIL,
                normaliseEmail(email)
        );

        values.put(
                UserTable.ROLE,
                validateRole(role)
        );

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        return db.insertOrThrow(
                UserTable.TABLE_NAME,
                null,
                values
        );
    }

    /**
     * Finds a user by the local database identifier.
     */
    public UserReference findByLocalId(long localUserId) {

        if (localUserId <= 0) {
            return null;
        }

        return findUser(
                UserTable.LOCAL_USER_ID + " = ?",
                new String[]{String.valueOf(localUserId)}
        );
    }

    /**
     * Finds a user by a remote account identifier.
     */
    public UserReference findByRemoteId(String remoteUserId) {

        String value = normaliseRemoteId(remoteUserId);

        if (value == null) {
            return null;
        }

        return findUser(
                UserTable.REMOTE_USER_ID + " = ?",
                new String[]{value}
        );
    }

    /**
     * Finds a user by a normalised email address.
     */
    public UserReference findByEmail(String email) {

        if (email == null || email.trim().isEmpty()) {
            return null;
        }

        return findUser(
                UserTable.EMAIL + " = ?",
                new String[]{
                        email.trim().toLowerCase(Locale.ROOT)
                }
        );
    }

    /**
     * Returns all local user references.
     */
    public List<UserReference> getAllUsers() {
        return queryUsers(null, null);
    }

    /**
     * Returns local employee references.
     * Intended for authorised manager workflows.
     */
    public List<UserReference> getEmployees() {
        return queryUsers(
                UserTable.ROLE + " = ?",
                new String[]{
                        UserReference.ROLE_EMPLOYEE
                }
        );
    }

    /**
     * Updates profile details without modifying the user's role
     * or local and remote identifiers.
     */
    public boolean updateProfile(
            long localUserId,
            String displayName,
            String email
    ) {
        if (localUserId <= 0) {
            return false;
        }

        ContentValues values = new ContentValues();

        values.put(
                UserTable.DISPLAY_NAME,
                requireText(displayName, "Display name")
        );

        values.put(
                UserTable.EMAIL,
                normaliseEmail(email)
        );

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        int affectedRows = db.update(
                UserTable.TABLE_NAME,
                values,
                UserTable.LOCAL_USER_ID + " = ?",
                new String[]{String.valueOf(localUserId)}
        );

        return affectedRows == 1;
    }

    /**
     * Deletes an unreferenced local user record.
     * Foreign key constraints prevent deletion of referenced users.
     * This does not delete the corresponding remote account.
     */
    public boolean deleteUnreferencedUser(long localUserId) {

        if (localUserId <= 0) {
            return false;
        }

        SQLiteDatabase db =
                databaseHelper.getWritableDatabase();

        int affectedRows = db.delete(
                UserTable.TABLE_NAME,
                UserTable.LOCAL_USER_ID + " = ?",
                new String[]{String.valueOf(localUserId)}
        );

        return affectedRows == 1;
    }

    private List<UserReference> queryUsers(
            String selection,
            String[] selectionArgs
    ) {
        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        List<UserReference> users = new ArrayList<>();

        try (Cursor cursor = db.query(
                UserTable.TABLE_NAME,
                PROJECTION,
                selection,
                selectionArgs,
                null,
                null,
                UserTable.DISPLAY_NAME + " COLLATE NOCASE ASC, "
                        + UserTable.LOCAL_USER_ID + " ASC"
        )) {
            while (cursor.moveToNext()) {
                users.add(mapUser(cursor));
            }
        }

        return users;
    }

    private UserReference findUser(
            String selection,
            String[] selectionArgs
    ) {
        SQLiteDatabase db =
                databaseHelper.getReadableDatabase();

        try (Cursor cursor = db.query(
                UserTable.TABLE_NAME,
                PROJECTION,
                selection,
                selectionArgs,
                null,
                null,
                null,
                "1"
        )) {
            if (cursor.moveToFirst()) {
                return mapUser(cursor);
            }

            return null;
        }
    }

    private UserReference mapUser(Cursor cursor) {

        long localId = cursor.getLong(
                cursor.getColumnIndexOrThrow(
                        UserTable.LOCAL_USER_ID
                )
        );

        String remoteId = cursor.getString(
                cursor.getColumnIndexOrThrow(
                        UserTable.REMOTE_USER_ID
                )
        );

        String displayName = cursor.getString(
                cursor.getColumnIndexOrThrow(
                        UserTable.DISPLAY_NAME
                )
        );

        String email = cursor.getString(
                cursor.getColumnIndexOrThrow(
                        UserTable.EMAIL
                )
        );

        String role = cursor.getString(
                cursor.getColumnIndexOrThrow(
                        UserTable.ROLE
                )
        );

        return new UserReference(
                localId,
                remoteId,
                displayName,
                email,
                role
        );
    }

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

    private static String normaliseEmail(String email) {
        return requireText(email, "Email")
                .toLowerCase(Locale.ROOT);
    }

    private static String normaliseRemoteId(String remoteId) {

        if (remoteId == null || remoteId.trim().isEmpty()) {
            return null;
        }

        return remoteId.trim();
    }

    private static String validateRole(String role) {

        String value = requireText(role, "Role")
                .toUpperCase(Locale.ROOT);

        if (!UserReference.ROLE_EMPLOYEE.equals(value)
                && !UserReference.ROLE_MANAGER.equals(value)) {

            throw new IllegalArgumentException(
                    "Unsupported user role"
            );
        }

        return value;
    }
}
