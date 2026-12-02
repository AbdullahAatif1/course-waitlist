package com.assessment.waitlist.application;

import com.assessment.waitlist.application.port.LearnerRecords;
import com.assessment.waitlist.domain.CourseOffering;
import com.assessment.waitlist.domain.EnrollmentResult;
import com.assessment.waitlist.domain.OfferingSnapshot;
import com.assessment.waitlist.domain.Status;
import java.util.List;

/** Application service that validates requests and coordinates learner records with the domain. */
public final class EnrollmentService {

    private final CourseOffering offering;
    private final LearnerRecords records;

    public EnrollmentService(CourseOffering offering, LearnerRecords records) {
        if (offering == null || records == null) {
            throw new IllegalArgumentException("offering and records are required");
        }
        this.offering = offering;
        this.records = records;
    }

    public EnrollmentResult enroll(String learnerId) {
        if (isBlank(learnerId)) {
            return EnrollmentResult.of(Status.INVALID_REQUEST, "learnerId must not be blank", learnerId);
        }
        if (!records.exists(learnerId)) {
            return EnrollmentResult.of(Status.INVALID_REQUEST, "unknown learner: " + learnerId, learnerId);
        }
        return offering.enroll(learnerId, this::isEligible);
    }

    public EnrollmentResult drop(String learnerId) {
        if (isBlank(learnerId)) {
            return EnrollmentResult.of(Status.INVALID_REQUEST, "learnerId must not be blank", learnerId);
        }
        return offering.drop(learnerId, this::isEligible);
    }

    /** Call after learner records change to serve any open seats. */
    public List<String> reconcile() {
        return offering.reconcile(this::isEligible);
    }

    public OfferingSnapshot snapshot() {
        return offering.snapshot();
    }

    void checkInvariants() {
        offering.checkInvariants(records::exists);
    }

    private boolean isEligible(String learnerId) {
        return records.completedCourses(learnerId).containsAll(offering.prerequisites());
    }

    private static boolean isBlank(String learnerId) {
        return learnerId == null || learnerId.isBlank();
    }
}
