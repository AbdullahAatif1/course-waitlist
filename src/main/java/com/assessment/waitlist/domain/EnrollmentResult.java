package com.assessment.waitlist.domain;

import java.util.List;

/**
 * Immutable result of a service call.
 *
 * @param status   outcome category
 * @param message  human-readable explanation
 * @param learnerId the learner the request was about (may be null for invalid requests)
 * @param promoted learners moved from the waitlist to enrolled as a side effect, in promotion order
 * @param skipped  waitlisted learners passed over because they were ineligible (they stay on the waitlist)
 */
public record EnrollmentResult(
        Status status,
        String message,
        String learnerId,
        List<String> promoted,
        List<String> skipped) {

    public EnrollmentResult {
        promoted = List.copyOf(promoted);
        skipped = List.copyOf(skipped);
    }

    public static EnrollmentResult of(Status status, String message, String learnerId) {
        return new EnrollmentResult(status, message, learnerId, List.of(), List.of());
    }

    public boolean isSuccess() {
        return status.isSuccess();
    }
}
