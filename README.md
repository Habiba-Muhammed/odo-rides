# Odo Rides: Daily Driver Settlement

Odo Rides reads the day's trip logs and works out what each driver earned. Standard rides pay the driver 80% of the fare, and pool rides pay 70%. Files are settled concurrently, and each run either returns complete totals or fails. If a record is invalid, the run stops and reports the file and line, so no partial totals are printed.

## Build and run

Use JDK 21. Run these commands from the project root, which contains `data/`.

```
javac -d target/classes src/main/java/*.java
java -cp target/classes BatchTally run
java -cp target/classes BatchTally stress
java -cp target/classes BatchTally stress 500 8
```

The project also has a `pom.xml`, so `mvn compile` builds the same classes into `target/classes`. The commands above do not need Maven.

`java -cp target/classes BatchTally run` prints earnings per driver and writes the payout report to `target/settlement-report.csv`. The program has no external dependencies.

`java -cp target/classes BatchTally stress` runs the whole job repeatedly and compares each result with `data/EXPECTED.txt`. Its arguments are the number of runs, then the number of threads. It reports how many runs were wrong or failed, and how many log readers were opened and closed.

To regenerate the sample dataset, run `java -cp target/classes BatchTally generate`. This replaces the logs and expected totals under `data/`.

## Tests

```
javac -d target/test-classes -cp target/classes src/test/java/*.java
java -cp "target/classes;target/test-classes" SettlementTests
java -cp "target/classes;target/test-classes" SettlementJobTests
java -cp "target/classes;target/test-classes" LogFilesTests
java -cp "target/classes;target/test-classes" SettlementReportTests
```

On macOS or Linux, replace the `;` in the classpath with `:`, for example `java -cp "target/classes:target/test-classes" SettlementTests`.

The tests are plain Java and need no extra tools. Some of them read `data/`, so run them from the project root.

## Lab evidence

* [Starter diagnosis and stress evidence](https://github.com/Habiba-Muhammed/odo-rides/blob/main/DIAGNOSIS.md)
* [Final design and verification](https://github.com/Habiba-Muhammed/odo-rides/blob/main/DESIGN_DECISIONS.md)
