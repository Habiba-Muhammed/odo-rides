import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

public class BatchTally {

    static final int FILES = 150;
    static final int RECORDS_PER_FILE = 60;
    static final Path DATA = Path.of("data");
    static final Path REPORT = Path.of("target", "settlement-report.csv");
    static final int SETTLEMENT_THREADS = 8;

    public static void main(String[] args) throws Exception {
        String command = args.length > 0 ? args[0] : "run";
        switch (command) {
            case "generate" -> generate();
            case "stress" -> stress(
                    args.length > 1 ? Integer.parseInt(args[1]) : 200,
                    args.length > 2 ? Integer.parseInt(args[2]) : 16);
            default -> runOnce();
        }
    }

    static void runOnce() throws IOException {
        SettlementResult result = SettlementJob.run(LogFiles.listLogs(DATA), SETTLEMENT_THREADS);
        System.out.println("Earnings per driver (pesewas):");
        new TreeMap<>(result.byDriver()).forEach((driver, total) ->
                System.out.println("  " + driver + ": " + total.payoutPesewas()));
        System.out.println("Pool fares collected: " + result.poolFares()
                + " (" + result.poolNotes().size() + " pool trips)");
        System.out.println("Total paid to drivers: " + result.grandTotal());
        SettlementReport.write(result, REPORT);
        System.out.println("Payout report written to " + REPORT.toAbsolutePath());
    }

    static void stress(int runs, int threads) throws IOException {
        String[] expected = Files.readString(DATA.resolve("EXPECTED.txt")).trim().split(",");
        long expectedGrandTotal = Long.parseLong(expected[0]);
        long expectedPoolFares = Long.parseLong(expected[1]);
        int expectedPoolNoteCount = Integer.parseInt(expected[2]);

        List<Path> logFiles = LogFiles.listLogs(DATA);
        LogFiles.resetCounters();
        int wrongRuns = 0;
        int failedRuns = 0;
        int failuresPrinted = 0;
        for (int run = 0; run < runs; run++) {
            try {
                SettlementResult result = SettlementJob.run(logFiles, threads);
                boolean isWrong = result.grandTotal() != expectedGrandTotal
                        || result.poolFares() != expectedPoolFares
                        || result.poolNotes().size() != expectedPoolNoteCount;
                if (isWrong) {
                    wrongRuns++;
                    if (failuresPrinted++ < 10) {
                        System.out.println("run " + run + ": grand " + result.grandTotal()
                                + " (expected " + expectedGrandTotal + ")");
                    }
                }
            } catch (SettlementException failure) {
                wrongRuns++;
                failedRuns++;
                if (failuresPrinted++ < 10) {
                    System.out.println("run " + run + ": failed: " + failure.getMessage());
                }
            }
        }
        System.out.println("--- " + runs + " runs on " + threads + " threads: " + wrongRuns + " wrong, "
                + failedRuns + " with a failed file, " + (runs - wrongRuns) + " correct");
        System.out.println("--- log readers opened: " + LogFiles.READERS_OPENED.get()
                + ", closed: " + LogFiles.READERS_CLOSED.get());
    }

    static void generate() throws IOException {
        Files.createDirectories(DATA);
        try (DirectoryStream<Path> logFiles = Files.newDirectoryStream(DATA, "*.log")) {
            for (Path logFile : logFiles) {
                Files.delete(logFile);
            }
        }
        Random random = new Random(42);
        long expectedGrandTotal = 0;
        long expectedPoolFares = 0;
        Set<String> expectedPoolNotes = new HashSet<>();
        for (int fileIndex = 0; fileIndex < FILES; fileIndex++) {
            StringBuilder logLines = new StringBuilder();
            int hour = fileIndex % 15 + 6;
            for (int recordIndex = 0; recordIndex < RECORDS_PER_FILE; recordIndex++) {
                String driver = String.format("DRIVER_%02d", random.nextInt(12) + 1);
                String tripId = String.format("T%03d-%02d", fileIndex + 1, recordIndex + 1);
                long fare = 1500 + random.nextInt(6000);
                if (random.nextInt(14) == 0) {
                    logLines.append(driver).append(',').append(tripId).append(",POOL,").append(fare).append('\n');
                    expectedGrandTotal += fare * 70 / 100;
                    expectedPoolFares += fare;
                    expectedPoolNotes.add("Pool trip " + tripId + " for " + driver + ": fare " + fare
                            + ", driver share 70%");
                } else {
                    logLines.append(driver).append(',').append(tripId).append(",STANDARD,").append(fare).append('\n');
                    expectedGrandTotal += fare * 80 / 100;
                }
            }
            Files.writeString(DATA.resolve(String.format("trips_%03d_h%02d.log", fileIndex + 1, hour)),
                    logLines.toString());
        }
        Files.writeString(DATA.resolve("EXPECTED.txt"),
                expectedGrandTotal + "," + expectedPoolFares + "," + expectedPoolNotes.size() + "\n");
        System.out.println("Generated " + FILES + " files. Expected: grand total " + expectedGrandTotal
                + ", pool fares " + expectedPoolFares + ", " + expectedPoolNotes.size()
                + " pool settlement notes.");
    }
}