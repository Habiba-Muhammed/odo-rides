# Design decisions

This note explains the structure of the corrected settlement job, why each choice was made, and how a new trip type (deliveries) is added safely.

## 1. Shared state replaced by immutable per-file results

The original job let every worker thread write to the same `HashMap`, the same `long` counter and the same `ArrayList`. Those writes are not atomic, so updates were lost and the list could be modified while another thread iterated it.

The corrected job has no shared mutable state during the work:

- Each file is read and settled by one worker, which returns an immutable `FileTally` (a record holding a copy of the driver totals, the pool fare total and the pool notes).
- `SettlementJob.merge` combines the results on the calling thread, after each `Future` has completed.

I chose this over the alternatives:

- **`synchronized` or a lock around the shared map.** This would be correct, but every worker would queue behind the lock, so the job would effectively run one file at a time. The lab rules this out.
- **`ConcurrentHashMap` or atomic counters.** These fix single updates, but the read-then-add in `totals.put(key, totals.getOrDefault(...) + x)` is still a race unless it is done in one atomic step. It also leaves the pool notes list shared.
- **Confinement plus merge.** Each worker owns its data until it hands over an immutable result, so there is nothing to lock. The merge runs on one thread, so its order is deterministic.

## 2. Fail the whole run rather than pay a partial total

A bad line, an unknown trip type, an unreadable file or a failed worker now stops the settlement with a `SettlementException` that names the file and line. No total is returned.

The original printed a total after a worker crash, which meant some drivers were paid short with no signal. A short payout is harder to fix than a delayed one, so the job stops instead.

Blank lines are the one exception: they are skipped. Everything else is validated. The parser also rejects signed fares and blank driver names, so there is no ambiguity about what a line means.

## 3. Sealed trip types with an exhaustive switch

`Trip` is a sealed interface, permitting only `StandardTrip` and `PoolTrip`. `Settlement.settle` is a switch expression over `Trip` with no `default`. The compiler therefore requires a payout rule for every permitted type.

This is what makes the new-trip-type problem safe. Adding a delivery is a four-step change, and each step is checked by the compiler or the parser:

1. Add `record DeliveryTrip(String driver, String tripId, long fare) implements Trip {}` and list it in `permits` in `Trip.java`.
2. The compiler then fails in `Settlement.settle` until a `case DeliveryTrip` is written, so the payout rule cannot be forgotten.
3. Add `case "DELIVERY" -> new DeliveryTrip(...)` in `TripParser.parse`. Until this is done, a delivery line fails the run with "no settlement rule for it", so it is never silently dropped.
4. Add tests for the new type to `SettlementTests`, and extend the sample data and `EXPECTED.txt` if the stress harness should cover it.

Before this change, the original `if/else` on type strings silently ignored any type it did not recognize. That is the failure the founder described.

## 4. Resources closed by try-with-resources

Every log file is opened with `LogFiles.open` inside try-with-resources in `FileSettler.settle`. The reader is closed on success and on failure. `LogFiles` counts opens and closes so the stress harness can show the two match (for example, 30,000 opened and 30,000 closed in the fixed runs, against 30,000 opened and 0 closed before).

## 5. Money as whole pesewas in `long`

All amounts are `long` values in pesewas. `long` holds far more than a day's totals, and integer arithmetic avoids the rounding errors that `double` would introduce. Each trip's share is rounded down with `fare * percent / 100`, which is the rule the original reported, so the reported figures do not change. The per-driver rounding was kept on purpose and is not treated as a defect.

## 6. Records for immutable values

`Trip`, `Settled`, `FileTally`, `DriverTotal` and `SettlementResult` are records. Each value is fixed once created, which is what makes it safe to hand from a worker thread to the merge. `DriverTotal.plus` returns a new value rather than changing the old one.

## 7. Improvement beyond the brief: payout report

`SettlementReport` writes `target/settlement-report.csv`: one row per driver with the trip count and payout, and a `TOTAL` row. Finance can pay from this file instead of checking totals by hand before each payout. The control total comes from the same result object that pays the drivers, so the two cannot drift apart. The trip count can be matched against the trip system as a second check.