package com.assessment.waitlist.application;

import com.assessment.waitlist.domain.CourseOffering;
import com.assessment.waitlist.domain.EnrollmentResult;
import com.assessment.waitlist.domain.OfferingSnapshot;
import com.assessment.waitlist.domain.Status;
import com.assessment.waitlist.infrastructure.InMemoryLearnerRecords;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/** Releases all tasks at the same instant to maximise contention on the service. */
class EnrollmentConcurrencyTest {

    /** One round has a tiny race window; many rounds make a missing lock fail reliably. */
    private static final int ROUNDS = 300;

    private interface Round {
        void run() throws Exception;
    }

    private static void repeat(Round round) throws Exception {
        for (int i = 0; i < ROUNDS; i++) {
            round.run();
        }
    }

    private static EnrollmentService serviceWith(int capacity, int learners, InMemoryLearnerRecords records) {
        for (int i = 1; i <= learners; i++) {
            records.register("l" + i, Set.of());
        }
        return new EnrollmentService(new CourseOffering("CS200", capacity, Set.of()), records);
    }

    private static <T> List<T> runConcurrently(List<Callable<T>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        try {
            CountDownLatch ready = new CountDownLatch(tasks.size());
            CountDownLatch go = new CountDownLatch(1);
            List<Future<T>> futures = new ArrayList<>();
            for (Callable<T> task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    go.await();
                    return task.call();
                }));
            }
            ready.await();
            go.countDown();
            List<T> results = new ArrayList<>();
            for (Future<T> f : futures) {
                results.add(f.get(20, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private static long count(List<EnrollmentResult> results, Status status) {
        return results.stream().filter(r -> r.status() == status).count();
    }

    @Test
    void concurrentEnrollsNeverExceedCapacity() throws Exception {
        repeat(() -> concurrentEnrollsNeverExceedCapacityRound());
    }

    private void concurrentEnrollsNeverExceedCapacityRound() throws Exception {
        EnrollmentService service = serviceWith(10, 100, new InMemoryLearnerRecords());
        List<Callable<EnrollmentResult>> tasks = new ArrayList<>();
        for (int i = 1; i <= 100; i++) {
            String id = "l" + i;
            tasks.add(() -> service.enroll(id));
        }

        List<EnrollmentResult> results = runConcurrently(tasks);

        assertEquals(10, count(results, Status.ENROLLED));
        assertEquals(90, count(results, Status.WAITLISTED));
        OfferingSnapshot s = service.snapshot();
        assertEquals(10, s.enrolled().size());
        assertEquals(90, s.waitlist().size());
        Set<String> everyone = new HashSet<>(s.enrolled());
        everyone.addAll(s.waitlist());
        assertEquals(100, everyone.size(), "no learner lost or duplicated");
        service.checkInvariants();
    }

    @Test
    void sameLearnerRacingWithItselfIsRecordedOnce() throws Exception {
        repeat(() -> sameLearnerRacingWithItselfIsRecordedOnceRound());
    }

    private void sameLearnerRacingWithItselfIsRecordedOnceRound() throws Exception {
        EnrollmentService service = serviceWith(5, 1, new InMemoryLearnerRecords());
        List<Callable<EnrollmentResult>> tasks = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            tasks.add(() -> service.enroll("l1"));
        }

        List<EnrollmentResult> results = runConcurrently(tasks);

        assertEquals(1, count(results, Status.ENROLLED));
        assertEquals(24, count(results, Status.ALREADY_ENROLLED));
        assertEquals(List.of("l1"), service.snapshot().enrolled());
    }

    @Test
    void concurrentDropsPromoteExactlyOneLearnerPerFreedSeatInFifoOrder() throws Exception {
        repeat(() -> concurrentDropsPromoteExactlyOneLearnerPerFreedSeatInFifoOrderRound());
    }

    private void concurrentDropsPromoteExactlyOneLearnerPerFreedSeatInFifoOrderRound() throws Exception {
        EnrollmentService service = serviceWith(5, 25, new InMemoryLearnerRecords());
        for (int i = 1; i <= 25; i++) {
            service.enroll("l" + i); // l1..l5 enrolled, l6..l25 waitlisted in order
        }

        // each of the 5 enrolled learners is dropped 3 times simultaneously
        List<Callable<EnrollmentResult>> tasks = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            String id = "l" + i;
            for (int rep = 0; rep < 3; rep++) {
                tasks.add(() -> service.drop(id));
            }
        }

        List<EnrollmentResult> results = runConcurrently(tasks);

        assertEquals(5, count(results, Status.DROPPED));
        assertEquals(10, count(results, Status.NOT_ENROLLED));
        List<String> promoted = results.stream().flatMap(r -> r.promoted().stream()).toList();
        assertEquals(5, promoted.size(), "one promotion per freed seat, none duplicated");
        assertEquals(new HashSet<>(List.of("l6", "l7", "l8", "l9", "l10")), new HashSet<>(promoted));

        OfferingSnapshot s = service.snapshot();
        assertEquals(Set.of("l6", "l7", "l8", "l9", "l10"), new HashSet<>(s.enrolled()));
        List<String> expectedWaitlist = new ArrayList<>();
        for (int i = 11; i <= 25; i++) {
            expectedWaitlist.add("l" + i);
        }
        assertEquals(expectedWaitlist, s.waitlist(), "remaining queue order untouched");
        service.checkInvariants();
    }

    @Test
    void mixedEnrollAndDropTrafficKeepsInvariants() throws Exception {
        repeat(() -> mixedEnrollAndDropTrafficKeepsInvariantsRound());
    }

    private void mixedEnrollAndDropTrafficKeepsInvariantsRound() throws Exception {
        EnrollmentService service = serviceWith(3, 23, new InMemoryLearnerRecords());
        for (int i = 1; i <= 3; i++) {
            service.enroll("l" + i);
        }
        List<Callable<EnrollmentResult>> tasks = new ArrayList<>();
        for (int i = 4; i <= 23; i++) {
            String id = "l" + i;
            tasks.add(() -> service.enroll(id));
        }
        for (int i = 1; i <= 3; i++) {
            String id = "l" + i;
            tasks.add(() -> service.drop(id));
        }

        runConcurrently(tasks);

        OfferingSnapshot s = service.snapshot();
        assertEquals(3, s.enrolled().size(), "seats refilled from the 20 newcomers");
        assertEquals(17, s.waitlist().size());
        Set<String> everyone = new HashSet<>(s.enrolled());
        everyone.addAll(s.waitlist());
        assertEquals(20, everyone.size());
        service.checkInvariants();
    }
}
