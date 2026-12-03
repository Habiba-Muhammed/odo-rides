# Diagnosis check-in

Observations from running the untouched starter code. Raw output is in `evidence/`.

## Stress results on the original code

| Run | Runs | Wrong | Crashed worker | Correct | Log readers opened / closed |
|---|---|---|---|---|---|
| `stress` (default, 16 threads) | 200 | 200 | 43 | 0 | 30,000 / 0 |
| `stress 200 1` (single thread) | 200 | 0 | 0 | 200 | 30,000 / 0 |

Evidence files: `evidence/before_stress_1.txt`, `evidence/before_stress_1thread.txt`, `evidence/before_run.txt`.

## Observations

1. **Wrong totals, intermittent, only under concurrency.** Every 16-thread run was wrong. The grand total was short in every run shown (the harness prints the first 10 bad runs), by between about 1% and 59% (run 4: 13,159,100 vs 31,961,066). The single-thread runs were all correct. This points to a race on shared state, not a logic error.
2. **Pool fares are also wrong under load.** `poolFares` is a shared `long` that is incremented without synchronization, so updates are lost (run 4: 1,251,476 vs 2,916,834).
3. **Worker threads crash, intermittently.** 43 of 200 runs had at least one worker die with `ConcurrentModificationException` thrown from `addWarning`. The warnings list is iterated while other threads add to it. The crash is silent in the output: the thread dies, the rest of that file is skipped, and the job still prints a total.
4. **Pool settlement notes are wrong under load.** In the runs shown, the count of pool notes varies from 165 to 565 (expected 662). Lost or skipped records produce this.
5. **Log readers are never closed.** Every run opened 150 readers and closed none (30,000 opened, 0 closed). The file handles leak until garbage collection happens to reclaim them. This is a likely cause of the "starts failing to read new files" symptom in the brief.
6. **A new trip type is silently dropped.** The routing is an `if/else` on the trip type at lines 48 to 54 of the original `BatchTally.java`, with no `else` branch. A `DELIVERY` line matches neither branch, so it is skipped with no error, and the job still prints a total.
7. **Deterministic, not intermittent:** the per-trip rounding (`value * 80 / 100`, `value * 70 / 100`) is a deliberate reporting rule that must be kept. It is not a defect, and changing it would change the reported numbers.
8. **Deterministic, found by reading the code:** (a) The result of `awaitTermination` (line 74 of the original `BatchTally.java`) is ignored, so a timeout would give a partial total.  (b) The duplicate check in `addWarning` (lines 61 to 67 of the original `BatchTally.java`) scans the whole warnings list for each pool trip, so the work grows much faster than the number of trips.

## Working hypothesis

The job has one root cause for its wrong answers and crashes: several worker threads update the same shared state (the driver `HashMap`, the `poolFares` counter and the `warnings` list) with no synchronization. Lost updates explain the wrong totals and pool figures (observations 1, 2 and 4). A concurrent modification of the warnings list explains the crashes (observation 3). The readers that are never closed (observation 5) are a second, separate cause and a likely explanation for the file-read failures in the brief, though that link is inferred. The new trip type being dropped (observation 6) is a design gap, not a threading problem, so it is a third cause.