import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class SettlementReportTests {

    static int passed = 0;
    static int failed = 0;

    public static void main(String[] args) throws Exception {
        totalRowMatchesSettlement();
        driverRowsAddUpToTotal();

        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    static void totalRowMatchesSettlement() throws Exception {
        SettlementResult result = SettlementJob.run(LogFiles.listLogs(BatchTally.DATA), 8);
        Path file = Files.createTempFile("odo-report", ".csv");
        SettlementReport.write(result, file);
        List<String> lines = Files.readAllLines(file);
        check("TOTAL row has the trip count and grand total",
                lines.get(lines.size() - 1).equals("TOTAL," + result.tripCount() + "," + result.grandTotal()));
        Files.delete(file);
    }

    static void driverRowsAddUpToTotal() throws Exception {
        SettlementResult result = SettlementJob.run(LogFiles.listLogs(BatchTally.DATA), 8);
        Path file = Files.createTempFile("odo-report", ".csv");
        SettlementReport.write(result, file);
        List<String> lines = Files.readAllLines(file);

        int tripSum = 0;
        long payoutSum = 0;
        for (String line : lines.subList(1, lines.size() - 1)) {
            String[] fields = line.split(",");
            tripSum += Integer.parseInt(fields[1]);
            payoutSum += Long.parseLong(fields[2]);
        }
        check("driver rows add up to the TOTAL row",
                tripSum == result.tripCount() && payoutSum == result.grandTotal());
        check("trip count matches the non-blank lines in the data folder",
                result.tripCount() == countTripLines(BatchTally.DATA));
        Files.delete(file);
    }

    static int countTripLines(Path dir) throws Exception {
        int count = 0;
        for (Path log : LogFiles.listLogs(dir)) {
            for (String line : Files.readAllLines(log)) {
                if (!line.isBlank()) {
                    count++;
                }
            }
        }
        return count;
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