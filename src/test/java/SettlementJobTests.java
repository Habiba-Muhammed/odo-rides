import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public class SettlementJobTests {

    static int passed = 0;
    static int failed = 0;

    public static void main(String[] args) throws IOException {
        sampleDataMatchesExpectedFigures();
        oneThreadAndSixteenThreadsAgree();
        repeatedRunsAreStable();
        failingFileFailsWholeRun();
        failingRunStillClosesEveryReader();

        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    static void sampleDataMatchesExpectedFigures() throws IOException {
        String[] expected = Files.readString(BatchTally.DATA.resolve("EXPECTED.txt")).trim().split(",");
        SettlementResult result = SettlementJob.run(LogFiles.listLogs(BatchTally.DATA), 16);
        check("sample data grand total matches EXPECTED.txt",
                result.grandTotal() == Long.parseLong(expected[0]));
        check("sample data pool fares match EXPECTED.txt",
                result.poolFares() == Long.parseLong(expected[1]));
        check("sample data pool note count matches EXPECTED.txt",
                result.poolNotes().size() == Integer.parseInt(expected[2]));
    }

    static void oneThreadAndSixteenThreadsAgree() throws IOException {
        List<Path> files = LogFiles.listLogs(BatchTally.DATA);
        SettlementResult serial = SettlementJob.run(files, 1);
        SettlementResult parallel = SettlementJob.run(files, 16);
        check("1 and 16 threads give the same payout per driver",
                serial.byDriver().equals(parallel.byDriver()));
        check("1 and 16 threads give the same pool fares",
                serial.poolFares() == parallel.poolFares());
        check("1 and 16 threads give the same pool notes",
                serial.poolNotes().equals(parallel.poolNotes()));
    }

    static void repeatedRunsAreStable() throws IOException {
        List<Path> files = LogFiles.listLogs(BatchTally.DATA);
        long expected = SettlementJob.run(files, 1).grandTotal();
        boolean allMatch = true;
        for (int i = 0; i < 20; i++) {
            if (SettlementJob.run(files, 16).grandTotal() != expected) {
                allMatch = false;
            }
        }
        check("20 repeated 16-thread runs all match the single-thread total", allMatch);
    }

    static void failingFileFailsWholeRun() throws IOException {
        Path dir = createLogsWithOneBadFile();
        boolean threw = false;
        try {
            SettlementJob.run(LogFiles.listLogs(dir), 4);
        } catch (SettlementException e) {
            threw = true;
        }
        check("a run with one bad file throws instead of returning totals", threw);
        deleteDir(dir);
    }

    static void failingRunStillClosesEveryReader() throws IOException {
        Path dir = createLogsWithOneBadFile();
        LogFiles.resetCounters();
        boolean threw = false;
        try {
            SettlementJob.run(LogFiles.listLogs(dir), 4);
        } catch (SettlementException e) {
            threw = true;
        }
        check("the run with a bad file throws", threw);
        int opened = LogFiles.READERS_OPENED.get();
        check("a failed run still closes every reader it opened",
                opened > 0 && opened == LogFiles.READERS_CLOSED.get());
        deleteDir(dir);
    }

    static Path createLogsWithOneBadFile() throws IOException {
        Path dir = Files.createTempDirectory("odo-job-tests");
        Files.writeString(dir.resolve("a_good.log"), "DRIVER_01,T1,STANDARD,1000\n");
        Files.writeString(dir.resolve("b_bad.log"), "DRIVER_01,T2,DELIVERY,5000\n");
        return dir;
    }

    static void deleteDir(Path dir) throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            for (Path file : files.toList()) {
                Files.delete(file);
            }
        }
        Files.delete(dir);
    }

    static void check(String name, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
        }
    }
}