package com.assessment.waitlist.demo;

import com.assessment.waitlist.application.EnrollmentService;
import com.assessment.waitlist.domain.CourseOffering;
import com.assessment.waitlist.domain.EnrollmentResult;
import com.assessment.waitlist.infrastructure.InMemoryLearnerRecords;

import java.util.List;
import java.util.Set;

/** Tiny scripted walkthrough: {@code mvn -q compile exec:java -Dexec.mainClass=com.assessment.waitlist.demo.Demo}. */
public final class Demo {

    public static void main(String[] args) {
        InMemoryLearnerRecords records = new InMemoryLearnerRecords();
        for (String id : List.of("alice", "bob", "carol", "dave")) {
            records.register(id, Set.of("CS100"));
        }
        records.register("mallory", Set.of());

        EnrollmentService service =
                new EnrollmentService(new CourseOffering("CS200", 2, Set.of("CS100")), records);

        show("enroll alice  ", service.enroll("alice"));
        show("enroll bob    ", service.enroll("bob"));
        show("enroll carol  ", service.enroll("carol"));
        show("enroll dave   ", service.enroll("dave"));
        show("enroll mallory", service.enroll("mallory"));
        show("enroll alice  ", service.enroll("alice"));
        show("drop alice    ", service.drop("alice"));
        show("drop alice    ", service.drop("alice"));
        System.out.println(service.snapshot());
    }

    private static void show(String label, EnrollmentResult r) {
        System.out.printf("%s -> %s (%s) promoted=%s skipped=%s%n",
                label, r.status(), r.message(), r.promoted(), r.skipped());
    }

    private Demo() { }
}
