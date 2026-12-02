package com.assessment.waitlist.domain;

import java.util.List;

/** Immutable point-in-time view of an offering. Lists are in enrollment / queue order. */
public record OfferingSnapshot(String courseId, int capacity, List<String> enrolled, List<String> waitlist) {

    public OfferingSnapshot {
        enrolled = List.copyOf(enrolled);
        waitlist = List.copyOf(waitlist);
    }

    public int seatsAvailable() {
        return capacity - enrolled.size();
    }
}
