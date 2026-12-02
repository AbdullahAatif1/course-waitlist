package com.assessment.waitlist.infrastructure;

import com.assessment.waitlist.application.port.LearnerRecords;

import java.util.Collection;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Minimal in-memory stand-in for the learner/transcript system (an external dependency in a real
 * deployment). Thread-safe; values are immutable snapshots.
 */
public final class InMemoryLearnerRecords implements LearnerRecords {

    private final ConcurrentHashMap<String, Set<String>> completedByLearner = new ConcurrentHashMap<>();

    /** Registers a learner (or replaces their completed courses). */
    public void register(String learnerId, Collection<String> completedCourses) {
        requireId(learnerId);
        completedByLearner.put(learnerId, Set.copyOf(completedCourses));
    }

    /** Replaces the completed courses of an already-registered learner. */
    public void setCompleted(String learnerId, Collection<String> completedCourses) {
        requireId(learnerId);
        if (!completedByLearner.containsKey(learnerId)) {
            throw new IllegalArgumentException("unknown learner: " + learnerId);
        }
        completedByLearner.put(learnerId, Set.copyOf(completedCourses));
    }

    @Override
    public boolean exists(String learnerId) {
        return learnerId != null && completedByLearner.containsKey(learnerId);
    }

    @Override
    public Set<String> completedCourses(String learnerId) {
        return completedByLearner.getOrDefault(learnerId, Set.of());
    }

    private static void requireId(String learnerId) {
        if (learnerId == null || learnerId.isBlank()) {
            throw new IllegalArgumentException("learnerId must not be blank");
        }
    }
}
