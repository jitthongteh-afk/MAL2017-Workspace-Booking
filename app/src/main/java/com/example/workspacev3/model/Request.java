
package com.example.workspacev3.model;

/**
 * Represents an immutable booking approval or cancellation request.
 *
 * Initial implementation generated with assistance from OpenAI ChatGPT.
 */
public final class Request {

    public static final String TYPE_SPECIAL = "SPECIAL";
    public static final String TYPE_CANCELLATION = "CANCELLATION";

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_WITHDRAWN = "WITHDRAWN";
    public static final String STATUS_EXPIRED = "EXPIRED";
    public static final String STATUS_SUPERSEDED = "SUPERSEDED";

    private final String requestId;
    private final String bookingId;
    private final long requestedByUserId;
    private final String requestType;
    private final String status;
    private final String createdAt;
    private final String resolvedAt;
    private final Long resolvedByUserId;

    public Request(
            String requestId,
            String bookingId,
            long requestedByUserId,
            String requestType,
            String status,
            String createdAt,
            String resolvedAt,
            Long resolvedByUserId
    ) {
        this.requestId = requestId;
        this.bookingId = bookingId;
        this.requestedByUserId = requestedByUserId;
        this.requestType = requestType;
        this.status = status;
        this.createdAt = createdAt;
        this.resolvedAt = resolvedAt;
        this.resolvedByUserId = resolvedByUserId;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getBookingId() {
        return bookingId;
    }

    public long getRequestedByUserId() {
        return requestedByUserId;
    }

    public String getRequestType() {
        return requestType;
    }

    public String getStatus() {
        return status;
    }

    public String getCreatedAt() {
        return createdAt;
    }

    public String getResolvedAt() {
        return resolvedAt;
    }

    public Long getResolvedByUserId() {
        return resolvedByUserId;
    }

    public boolean isSpecialRequest() {
        return TYPE_SPECIAL.equals(requestType);
    }

    public boolean isCancellationRequest() {
        return TYPE_CANCELLATION.equals(requestType);
    }

    public boolean isPending() {
        return STATUS_PENDING.equals(status);
    }

    public boolean isApproved() {
        return STATUS_APPROVED.equals(status);
    }

    public boolean isRejected() {
        return STATUS_REJECTED.equals(status);
    }

    public boolean isResolved() {
        return !isPending();
    }

    @Override
    public String toString() {
        return requestId + " - "
                + requestType + " - " + status;
    }
}
