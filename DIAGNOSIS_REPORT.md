# Diagnosis report: why the settlement job was wrong under load

This report builds on the check-in in `DIAGNOSIS.md`, which records what was observed before any code changed. Here the defects are explained, ranked by risk to Odo Rides, and tied to the evidence in `evidence/`.

## Summary

The job was wrong on every multithreaded run: 200 of 200 runs on 16 threads gave the wrong answer (`evidence/before_stress_1.txt`). On one thread, the same code was correct on all 200 runs (`evidence/before_stress_1thread.txt`). So the errors come from concurrency, not from the arithmetic.

Four defects caused the symptoms in the brief, and one design gap would have caused a fifth as soon as deliveries launch.

## Ranked defects

### 1. Lost updates to shared totals: drivers paid less, with no warning (most dangerous)

**Root cause.** Every worker thread updated the same `HashMap` (`totals`) and the same `long` counter (`poolFares`) with no locking. An update like `totals.put(key, totals.getOrDefault(key, 0L) + x)` is a read followed by a write. If two threads read the same old value, one of the two additions is lost. `poolFares = poolFares + value` has the same problem.

**Why it is intermittent.** The loss happens only when two threads touch the same driver or counter at nearly the same moment. Timing decides how often, so the size of the error changes from run to run. On one thread there is never a second writer, which is why the single-thread runs were all correct.

**Evidence.** The grand total was short in every 16-thread run shown in `before_stress_1.txt`, by between about 1% and 59%. Run 4 gave 13,159,100 against an expected 31,961,066. Pool fares were short by similar amounts (run 4: 1,251,476 against 2,916,834).

**Business risk.** This is the most dangerous defect for Odo Rides, for three reasons:
- It happens on busy days, which is when the most drivers are paid.
- Nothing signals it. The job prints a total and exits normally, so a wrong payout looks like a correct one.
- The only defense is the manual spot-check before each payout, which the finance team already says does not scale.

A driver can be paid tens of percent less on a busy day, and nobody knows until the driver complains.

### 2. Dropped trips: a new trip type disappears without an error

**Root cause.** Trips were routed with an `if / else if` on the type string, and there was no `else`. Any type other than `STANDARD` or `POOL` matched neither branch and was skipped. A scratch test with one `DELIVERY` line worth 5000 printed a total that left it out, with no error.

**Why it is not intermittent.** It is always wrong, but only once a delivery line exists. Deliveries have not launched yet, so this defect is latent. It is the failure the founder described: totals went wrong for a week before anyone noticed.

**Business risk.** High, and imminent. The founder has already lived through this once. The fix has to exist before deliveries start, not after the first complaint.

### 3. Worker crashes lose part of a file without failing the run

**Root cause.** `warnings` was an `ArrayList`. `addWarning` iterated it while other threads added to it, which throws `ConcurrentModificationException`. The crashed worker stopped reading its file, and the thread pool carried on, so the rest of that file was never counted.

**Why it is intermittent.** The crash needs one thread to add while another iterates. Timing decides when it happens.

**Evidence.** 43 of 200 runs in `before_stress_1.txt` had at least one worker die.

**Business risk.** The crash is silent. The job still prints a total, so a crash is a short payout with no warning. It is the same kind of risk as defect 1, and it is ranked below it only because it happens less often.

### 4. Log readers never closed: file handles leak

**Root cause.** `openLog` returned a `BufferedReader`, and nothing called `close()` on it. The handles were released only when garbage collection happened to run.

**Evidence.** `before_stress_1.txt` reports 30,000 readers opened and 0 closed, which is 150 per run over 200 runs.

**Business risk.** This is the likely cause of the "starts failing to read new files" symptom in the brief. I did not reproduce a "too many open files" failure in the harness, so that link is inferred from the leak, not observed. The risk is real, but the mechanism needs confirming on a long-running machine.

### 5. Smaller defects

- **Ignored timeout.** `awaitTermination` returned a boolean that was never checked. A timed-out run would have printed a partial total.
- **Quadratic de-duplication.** `addWarning` scanned the whole list for every pool trip.
- **Bad input handled by accident.** A malformed line threw inside a worker, and like defect 3 it was lost silently.

## Why this order

Defect 1 ranks above defect 2 because it affects today's payouts, and it is undetectable without a manual check. Defect 2 is the next most dangerous, because it is certain to happen once deliveries launch. Both are fixed in the corrected code, described in `DESIGN_DECISIONS.md`.

## Not defects

The per-trip rounding (`fare * 80 / 100` and `fare * 70 / 100`) is the reported rule. It was kept unchanged on purpose, so the corrected program reports the same figures as the original on one thread.
