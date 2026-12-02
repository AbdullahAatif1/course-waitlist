package com.assessment.waitlist.domain;

/** Outcome category of an enroll or drop request. */
public enum Status {
    /** Learner now holds a seat. */
    ENROLLED(true),
    /** Offering is full; learner was appended to the waitlist. */
    WAITLISTED(true),
    /** Enrolled learner was dropped (a waitlisted learner may have been promoted). */
    DROPPED(true),
    /** Waitlisted learner removed themselves from the waitlist. */
    LEFT_WAITLIST(true),

    /** Rejected: learner already holds a seat. State unchanged. */
    ALREADY_ENROLLED(false),
    /** Rejected: learner is already on the waitlist. State unchanged. */
    ALREADY_WAITLISTED(false),
    /** Rejected: learner has not completed all prerequisites. State unchanged. */
    NOT_ELIGIBLE(false),
    /** Rejected: malformed request (null/blank id) or unknown learner. State unchanged. */
    INVALID_REQUEST(false),
    /** Rejected: drop for a learner who is neither enrolled nor waitlisted. State unchanged. */
    NOT_ENROLLED(false);

    private final boolean success;

    Status(boolean success) {
        this.success = success;
    }

    /** True if the request changed state as the caller intended. */
    public boolean isSuccess() {
        return success;
    }
}
