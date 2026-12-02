package com.assessment.waitlist.application.port;

import java.util.Set;

/** Read-only application port for learner identity and completed-course data. */
public interface LearnerRecords {

    boolean exists(String learnerId);

    Set<String> completedCourses(String learnerId);
}
