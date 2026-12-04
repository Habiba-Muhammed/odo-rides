# Odo Rides: Daily Driver Settlement

Starter repository for the **Java Advanced** applied lab. Read the lab brief
alongside this repository; it explains the business, what you must deliver, and how
your work is assessed.

## What this is

This is the settlement job that reads the day's trip logs and totals what each driver earned, at different shares for standard and pool rides. It passes casual use, but under load it is unreliable: the totals are
sometimes wrong, now and then it crashes, and it leaks resources the longer it runs.
Your job is to work out why, fix it properly, and prove it is fixed, without changing
what it reports.

## Running it

Plain Java, no external dependencies. You need JDK 21. Sample data is already in `data/`.

```bash
javac -d target/classes src/main/java/*.java

# run the job once: prints driver earnings and writes target/settlement-report.csv
java -cp target/classes BatchTally run

# reproduce the failures: runs the job many times and compares each result
# with the known correct answer (default 200 runs on 16 threads)
java -cp target/classes BatchTally stress
java -cp target/classes BatchTally stress 500 8     # runs, then threads

# regenerate the sample data (optional; rewrites data/ and the expected answer)
java -cp target/classes BatchTally generate

# run the tests (plain Java, no dependencies; run from the project folder)
javac -d target/test-classes -cp target/classes src/test/java/*.java
java -cp "target/classes;target/test-classes" SettlementTests
java -cp "target/classes;target/test-classes" SettlementJobTests
java -cp "target/classes;target/test-classes" LogFilesTests
java -cp "target/classes;target/test-classes" SettlementReportTests
```

Run `stress` first, before changing anything. It is your evidence: note how many runs
come out wrong, how many had a worker thread crash, and the count of log readers opened
and closed. Run it again after each fix.

## What to hand in

See the lab brief: DIAGNOSIS.md, committed before your first code change and using the
stress results as evidence; a corrected version that is right under load, with before and
after stress results; a short design rationale; and one improvement. You will talk
through your work in a live review.
