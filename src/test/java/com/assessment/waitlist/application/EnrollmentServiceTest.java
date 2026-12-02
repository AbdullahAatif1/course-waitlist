package com.assessment.waitlist.application;

import com.assessment.waitlist.domain.CourseOffering;
import com.assessment.waitlist.domain.EnrollmentResult;
import com.assessment.waitlist.domain.OfferingSnapshot;
import com.assessment.waitlist.domain.Status;
import com.assessment.waitlist.infrastructure.InMemoryLearnerRecords;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Capacity 2, prerequisite CS100. alice..erin are eligible; mallory is not. */
class EnrollmentServiceTest {

    private InMemoryLearnerRecords records;
    private EnrollmentService service;

    @BeforeEach
    void setUp() {
        records = new InMemoryLearnerRecords();
        for (String id : List.of("alice", "bob", "carol", "dave", "erin")) {
            records.register(id, Set.of("CS100"));
        }
        records.register("mallory", Set.of());
        service = new EnrollmentService(new CourseOffering("CS200", 2, Set.of("CS100")), records);
    }

    private void assertState(List<String> enrolled, List<String> waitlist) {
        OfferingSnapshot s = service.snapshot();
        assertEquals(enrolled, s.enrolled(), "enrolled");
        assertEquals(waitlist, s.waitlist(), "waitlist");
        service.checkInvariants();
    }

    // ---- 1. available capacity ----

    @Test
    void enrollsWhileCapacityRemains() {
        assertEquals(Status.ENROLLED, service.enroll("alice").status());
        assertEquals(1, service.snapshot().seatsAvailable());
        assertEquals(Status.ENROLLED, service.enroll("bob").status());
        assertEquals(0, service.snapshot().seatsAvailable());
        assertState(List.of("alice", "bob"), List.of());
    }

    // ---- 2. full capacity + duplicates ----

    @Test
    void eligibleLearnerJoinsWaitlistWhenFull() {
        service.enroll("alice");
        service.enroll("bob");
        EnrollmentResult r = service.enroll("carol");
        assertEquals(Status.WAITLISTED, r.status());
        assertTrue(r.isSuccess());
        assertState(List.of("alice", "bob"), List.of("carol"));
    }

    @Test
    void duplicateEnrollDoesNotCreateSecondRecord() {
        service.enroll("alice");
        assertEquals(Status.ALREADY_ENROLLED, service.enroll("alice").status());
        assertState(List.of("alice"), List.of());
    }

    @Test
    void duplicateWaitlistRequestDoesNotCreateSecondRecord() {
        service.enroll("alice");
        service.enroll("bob");
        service.enroll("carol");
        service.enroll("dave");
        EnrollmentResult r = service.enroll("carol");
        assertEquals(Status.ALREADY_WAITLISTED, r.status());
        assertFalse(r.isSuccess());
        assertState(List.of("alice", "bob"), List.of("carol", "dave")); // carol keeps position 1
    }

    // ---- 3. FIFO promotion ----

    @Test
    void dropPromotesEarliestWaitlistedLearner() {
        fillAndWaitlist();
        EnrollmentResult r = service.drop("alice");
        assertEquals(Status.DROPPED, r.status());
        assertEquals(List.of("carol"), r.promoted());
        assertState(List.of("bob", "carol"), List.of("dave", "erin"));

        assertEquals(List.of("dave"), service.drop("bob").promoted());
        assertState(List.of("carol", "dave"), List.of("erin"));
    }

    @Test
    void dropWithEmptyWaitlistJustFreesSeat() {
        service.enroll("alice");
        service.enroll("bob");
        EnrollmentResult r = service.drop("alice");
        assertEquals(Status.DROPPED, r.status());
        assertTrue(r.promoted().isEmpty());
        assertEquals(1, service.snapshot().seatsAvailable());
    }

    @Test
    void droppingWaitlistedLearnerRemovesThemWithoutTouchingSeats() {
        fillAndWaitlist();
        assertEquals(Status.LEFT_WAITLIST, service.drop("carol").status());
        assertState(List.of("alice", "bob"), List.of("dave", "erin"));
    }

    // ---- 4. prerequisite failure and skip-and-retain policy ----

    @Test
    void ineligibleLearnerCannotEnroll() {
        EnrollmentResult r = service.enroll("mallory");
        assertEquals(Status.NOT_ELIGIBLE, r.status());
        assertState(List.of(), List.of());
    }

    @Test
    void ineligibleLearnerCannotJoinWaitlistWhenFull() {
        service.enroll("alice");
        service.enroll("bob");
        assertEquals(Status.NOT_ELIGIBLE, service.enroll("mallory").status());
        assertState(List.of("alice", "bob"), List.of());
    }

    @Test
    void ineligibleLearnerAtFrontIsSkippedButRetainedInPlace() {
        fillAndWaitlist(); // waitlist: carol, dave, erin
        records.setCompleted("carol", Set.of()); // carol loses eligibility while waiting

        EnrollmentResult r = service.drop("alice");
        assertEquals(List.of("dave"), r.promoted());
        assertEquals(List.of("carol"), r.skipped());
        assertState(List.of("bob", "dave"), List.of("carol", "erin")); // carol still first in line

        // carol regains eligibility: next free seat goes to her, ahead of erin
        records.setCompleted("carol", Set.of("CS100"));
        assertEquals(List.of("carol"), service.drop("bob").promoted());
        assertState(List.of("dave", "carol"), List.of("erin"));
    }

    @Test
    void seatStaysOpenWhenEveryWaitlistedLearnerIsIneligible() {
        service.enroll("alice");
        service.enroll("bob");
        service.enroll("carol");
        records.setCompleted("carol", Set.of());

        EnrollmentResult r = service.drop("alice");
        assertTrue(r.promoted().isEmpty());
        assertEquals(List.of("carol"), r.skipped());
        assertState(List.of("bob"), List.of("carol"));
        assertEquals(1, service.snapshot().seatsAvailable());

        // an eligible newcomer may take the open seat; nobody eligible is ahead of them
        assertEquals(Status.ENROLLED, service.enroll("dave").status());
        assertState(List.of("bob", "dave"), List.of("carol"));
    }

    @Test
    void reconcilePromotesLearnerWhoBecameEligibleAfterSeatOpened() {
        service.enroll("alice");
        service.enroll("bob");
        service.enroll("carol");
        records.setCompleted("carol", Set.of());
        service.drop("alice"); // seat opens, carol skipped

        records.setCompleted("carol", Set.of("CS100"));
        assertEquals(List.of("carol"), service.reconcile());
        assertState(List.of("bob", "carol"), List.of());
    }

    @Test
    void newRequestCannotJumpAheadOfNewlyEligibleWaitlistedLearner() {
        service.enroll("alice");
        service.enroll("bob");
        service.enroll("carol");
        records.setCompleted("carol", Set.of());
        service.drop("alice"); // seat open, carol skipped
        records.setCompleted("carol", Set.of("CS100"));

        EnrollmentResult r = service.enroll("dave");
        assertEquals(Status.WAITLISTED, r.status()); // carol was served first
        assertState(List.of("bob", "carol"), List.of("dave"));
    }

    @Test
    void waitlistedLearnerReEnrollingIntoOpenSeatIsPromoted() {
        service.enroll("alice");
        service.enroll("bob");
        service.enroll("carol");
        records.setCompleted("carol", Set.of());
        service.drop("alice");
        records.setCompleted("carol", Set.of("CS100"));

        EnrollmentResult r = service.enroll("carol");
        assertEquals(Status.ENROLLED, r.status());
        assertState(List.of("bob", "carol"), List.of());
    }

    // ---- 5. invalid and repeated requests ----

    @Test
    void invalidEnrollRequestsAreRejectedWithoutChangingState() {
        service.enroll("alice");
        assertEquals(Status.INVALID_REQUEST, service.enroll(null).status());
        assertEquals(Status.INVALID_REQUEST, service.enroll("").status());
        assertEquals(Status.INVALID_REQUEST, service.enroll("   ").status());
        assertEquals(Status.INVALID_REQUEST, service.enroll("nobody").status());
        assertState(List.of("alice"), List.of());
    }

    @Test
    void invalidDropRequestsAreRejectedWithoutChangingState() {
        service.enroll("alice");
        assertEquals(Status.INVALID_REQUEST, service.drop(null).status());
        assertEquals(Status.INVALID_REQUEST, service.drop(" ").status());
        assertState(List.of("alice"), List.of());
    }

    @Test
    void dropOfLearnerNotInCourseIsReportedAndHarmless() {
        fillAndWaitlist();
        assertEquals(Status.NOT_ENROLLED, service.drop("nobody").status());
        assertEquals(Status.NOT_ENROLLED, service.drop("mallory").status());
        assertState(List.of("alice", "bob"), List.of("carol", "dave", "erin"));
    }

    @Test
    void repeatedDropDoesNotPromoteAnotherLearner() {
        fillAndWaitlist();
        assertEquals(List.of("carol"), service.drop("alice").promoted());

        EnrollmentResult again = service.drop("alice");
        assertEquals(Status.NOT_ENROLLED, again.status());
        assertTrue(again.promoted().isEmpty());
        assertState(List.of("bob", "carol"), List.of("dave", "erin"));
    }

    @Test
    void droppedLearnerCanReEnrollAndGoesToBackOfQueueWhenFull() {
        fillAndWaitlist();
        service.drop("alice"); // carol promoted
        assertEquals(Status.WAITLISTED, service.enroll("alice").status());
        assertState(List.of("bob", "carol"), List.of("dave", "erin", "alice"));
    }

    // ---- model / snapshot hygiene ----

    @Test
    void offeringRejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new CourseOffering("CS200", 0, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> new CourseOffering(" ", 5, Set.of()));
    }

    @Test
    void snapshotCannotBeUsedToMutateServiceState() {
        service.enroll("alice");
        OfferingSnapshot s = service.snapshot();
        assertThrows(UnsupportedOperationException.class, () -> s.enrolled().add("bob"));
        assertState(List.of("alice"), List.of());
    }

    @Test
    void courseWithNoPrerequisitesAdmitsAnyKnownLearner() {
        EnrollmentService open = new EnrollmentService(new CourseOffering("CS100", 1, Set.of()), records);
        assertEquals(Status.ENROLLED, open.enroll("mallory").status());
    }

    private void fillAndWaitlist() {
        service.enroll("alice");
        service.enroll("bob");
        service.enroll("carol");
        service.enroll("dave");
        service.enroll("erin");
    }
}
