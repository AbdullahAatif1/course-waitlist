# Limitations and Follow-up Risks

* **In-memory only.** State is lost on restart; no durability, no audit trail of who was promoted when.
* **Single aggregate / bounded context.** `CourseOffering` is the aggregate root for one offering. A catalog or multi-course registration domain would need additional aggregates and explicit consistency rules rather than expanding this one aggregate indefinitely.
* **Single process.** The `ReentrantLock` protects one JVM. Running multiple instances needs the same
  invariants enforced in a shared store (unique constraint, transactional/conditional seat update).
* **Eligibility is checked only at request time and promotion time.** If a transcript changes while a
  seat is already open, nothing promotes the learner until `reconcile()`, the next `drop`, or their
  own `enroll` call. A real system should call `reconcile()` from the records-update path.
* **Skip-and-retain can leave a seat open** while an ineligible learner holds a queue position
  indefinitely. There is no expiry or notification; product may want a timeout or removal policy.
* **No notifications / no promotion acceptance window.** Promotion is immediate and automatic.
* **Unbounded waitlist, no per-learner limits**, and no time-based fairness beyond arrival order.
* **Learner identity is a free-form string** with no normalisation (case/whitespace) — "Alice" and
  "alice" are different learners.
* **Concurrency tests are probabilistic.** They run 300 rounds of simultaneous requests and were
  confirmed to fail when the lock is removed, but a passing run is evidence, not proof; the proof is
  the single-lock design.
* **Coarse O(n) scan** on promotion; fine at this scale.
