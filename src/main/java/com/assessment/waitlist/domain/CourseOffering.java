package com.assessment.waitlist.domain;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Predicate;

/** Aggregate root for one course offering and its enrollment / FIFO waitlist state. */
public final class CourseOffering {

    private final String courseId;
    private final int capacity;
    private final Set<String> prerequisites;
    private final ReentrantLock lock = new ReentrantLock();
    private final LinkedHashSet<String> enrolled = new LinkedHashSet<>();
    private final LinkedHashSet<String> waitlist = new LinkedHashSet<>();

    public CourseOffering(String courseId, int capacity, Set<String> prerequisites) {
        if (courseId == null || courseId.isBlank()) {
            throw new IllegalArgumentException("courseId must not be blank");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive, was " + capacity);
        }
        this.courseId = courseId;
        this.capacity = capacity;
        this.prerequisites = prerequisites == null ? Set.of() : Set.copyOf(prerequisites);
    }

    public String courseId() {
        return courseId;
    }

    public int capacity() {
        return capacity;
    }

    public Set<String> prerequisites() {
        return prerequisites;
    }

    /** Records an eligible learner or appends them to the waitlist. */
    public EnrollmentResult enroll(String learnerId, Predicate<String> isEligible) {
        lock.lock();
        try {
            Promotion promotion = fillOpenSeats(isEligible);
            if (promotion.promoted().contains(learnerId)) {
                return new EnrollmentResult(Status.ENROLLED,
                        "promoted from waitlist into an open seat", learnerId,
                        promotion.promoted(), promotion.skipped());
            }
            if (enrolled.contains(learnerId)) {
                return EnrollmentResult.of(Status.ALREADY_ENROLLED, "learner is already enrolled", learnerId);
            }
            if (waitlist.contains(learnerId)) {
                return EnrollmentResult.of(Status.ALREADY_WAITLISTED,
                        "learner is already on the waitlist at position " + position(learnerId), learnerId);
            }
            if (!isEligible.test(learnerId)) {
                return EnrollmentResult.of(Status.NOT_ELIGIBLE,
                        "learner has not completed prerequisites " + prerequisites, learnerId);
            }
            if (enrolled.size() < capacity) {
                enrolled.add(learnerId);
                return EnrollmentResult.of(Status.ENROLLED, "enrolled", learnerId);
            }
            waitlist.add(learnerId);
            return EnrollmentResult.of(Status.WAITLISTED,
                    "course is full; waitlisted at position " + waitlist.size(), learnerId);
        } finally {
            lock.unlock();
        }
    }

    /** Drops an enrolled learner and promotes a replacement, or removes a waitlisted learner. */
    public EnrollmentResult drop(String learnerId, Predicate<String> isEligible) {
        lock.lock();
        try {
            if (enrolled.remove(learnerId)) {
                Promotion promotion = fillOpenSeats(isEligible);
                return new EnrollmentResult(Status.DROPPED, "dropped", learnerId,
                        promotion.promoted(), promotion.skipped());
            }
            if (waitlist.remove(learnerId)) {
                return EnrollmentResult.of(Status.LEFT_WAITLIST, "removed from waitlist", learnerId);
            }
            return EnrollmentResult.of(Status.NOT_ENROLLED,
                    "learner is neither enrolled nor waitlisted", learnerId);
        } finally {
            lock.unlock();
        }
    }

    /** Promotes eligible waitlisted learners until full or no eligible learner remains. */
    public List<String> reconcile(Predicate<String> isEligible) {
        lock.lock();
        try {
            return fillOpenSeats(isEligible).promoted();
        } finally {
            lock.unlock();
        }
    }

    public OfferingSnapshot snapshot() {
        lock.lock();
        try {
            return new OfferingSnapshot(courseId, capacity,
                    new ArrayList<>(enrolled), new ArrayList<>(waitlist));
        } finally {
            lock.unlock();
        }
    }

    /** Validates aggregate invariants; exposed for application-level diagnostics and tests. */
    public void checkInvariants(Predicate<String> learnerExists) {
        lock.lock();
        try {
            if (enrolled.size() > capacity) {
                throw new IllegalStateException("over capacity: " + enrolled.size());
            }
            for (String id : enrolled) {
                if (waitlist.contains(id)) {
                    throw new IllegalStateException("learner both enrolled and waitlisted: " + id);
                }
                if (!learnerExists.test(id)) {
                    throw new IllegalStateException("enrolled learner unknown to records: " + id);
                }
            }
        } finally {
            lock.unlock();
        }
    }

    private record Promotion(List<String> promoted, List<String> skipped) { }

    private Promotion fillOpenSeats(Predicate<String> isEligible) {
        List<String> promoted = new ArrayList<>();
        Set<String> skipped = new LinkedHashSet<>();
        while (enrolled.size() < capacity) {
            String next = null;
            for (String candidate : waitlist) {
                if (isEligible.test(candidate)) {
                    next = candidate;
                    break;
                }
                skipped.add(candidate);
            }
            if (next == null) {
                break;
            }
            waitlist.remove(next);
            enrolled.add(next);
            promoted.add(next);
        }
        return new Promotion(promoted, new ArrayList<>(skipped));
    }

    private int position(String learnerId) {
        int i = 1;
        for (String id : waitlist) {
            if (id.equals(learnerId)) {
                return i;
            }
            i++;
        }
        return -1;
    }
}
