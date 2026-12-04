
package com.example.workspacev3.model;

/**
 * Represents a local reference to a user account.
 * This model does not contain passwords or authentication tokens.
 *
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class UserReference {

    public static final String ROLE_EMPLOYEE = "EMPLOYEE";
    public static final String ROLE_MANAGER = "MANAGER";

    private final long localUserId;
    private final String remoteUserId;
    private final String displayName;
    private final String email;
    private final String role;

    public UserReference(
            long localUserId,
            String remoteUserId,
            String displayName,
            String email,
            String role
    ) {
        this.localUserId = localUserId;
        this.remoteUserId = remoteUserId;
        this.displayName = displayName;
        this.email = email;
        this.role = role;
    }

    public long getLocalUserId() {
        return localUserId;
    }

    public String getRemoteUserId() {
        return remoteUserId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getEmail() {
        return email;
    }

    public String getRole() {
        return role;
    }

    public boolean isEmployee() {
        return ROLE_EMPLOYEE.equals(role);
    }

    public boolean isManager() {
        return ROLE_MANAGER.equals(role);
    }

    public boolean hasRemoteReference() {
        return remoteUserId != null
                && !remoteUserId.isEmpty();
    }

    @Override
    public String toString() {
        return displayName;
    }
}
