import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public class LogFilesTests {

    static int passed = 0;
    static int failed = 0;

    public static void main(String[] args) throws IOException {
        listsOnlyLogFilesInNameOrder();
        readerIsClosedAfterReading();
        settleClosesReaderWhenLineIsBad();

        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    static void listsOnlyLogFilesInNameOrder() throws IOException {
        Path dir = Files.createTempDirectory("odo-list-tests");
        Files.writeString(dir.resolve("b.log"), "");
        Files.writeString(dir.resolve("a.log"), "");
        Files.writeString(dir.resolve("notes.txt"), "");
        List<Path> logs = LogFiles.listLogs(dir);
        check("listLogs returns only .log files, in name order",
                logs.size() == 2
                        && logs.get(0).getFileName().toString().equals("a.log")
                        && logs.get(1).getFileName().toString().equals("b.log"));
        deleteDir(dir);
    }

    static void readerIsClosedAfterReading() throws IOException {
        Path dir = Files.createTempDirectory("odo-reader-tests");
        Path file = dir.resolve("one.log");
        Files.writeString(file, "DRIVER_01,T1,STANDARD,1000\n");
        LogFiles.resetCounters();
        try (BufferedReader reader = LogFiles.open(file)) {
            reader.readLine();
        }
        check("reader is counted as opened", LogFiles.READERS_OPENED.get() == 1);
        check("reader is counted as closed after try-with-resources",
                LogFiles.READERS_CLOSED.get() == 1);
        deleteDir(dir);
    }

    static void settleClosesReaderWhenLineIsBad() throws IOException {
        Path dir = Files.createTempDirectory("odo-reader-tests");
        Path file = dir.resolve("bad.log");
        Files.writeString(file, "DRIVER_01,T1,DELIVERY,5000\n");
        LogFiles.resetCounters();
        boolean threw = false;
        try {
            FileSettler.settle(file);
        } catch (SettlementException e) {
            threw = true;
        }
        check("bad line makes the settlement throw", threw);
        check("reader is closed even when a line fails to parse",
                LogFiles.READERS_OPENED.get() == 1 && LogFiles.READERS_CLOSED.get() == 1);
        deleteDir(dir);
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