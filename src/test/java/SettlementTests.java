import java.nio.file.Path;
import java.util.Optional;

public class SettlementTests {

    static int passed = 0;
    static int failed = 0;

    public static void main(String[] args) {
        parsesStandardLine();
        parsesPoolLine();
        unknownTypeThrowsWithFileAndLine();
        standardFareRoundsDown();
        poolShareAndNote();
        rejectsSignedFare();
        rejectsEmptyDriver();

        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) {
            System.exit(1);
        }
    }

    static void parsesStandardLine() {
        Trip trip = TripParser.parse("DRIVER_01,T1,STANDARD,1000", Path.of("x.log"), 1);
        check("STANDARD parses to StandardTrip", trip instanceof StandardTrip);
    }

    static void parsesPoolLine() {
        Trip trip = TripParser.parse("DRIVER_02,T2,POOL,2000", Path.of("x.log"), 1);
        check("POOL parses to PoolTrip", trip instanceof PoolTrip);
    }

    static void unknownTypeThrowsWithFileAndLine() {
        try {
            TripParser.parse("DRIVER_01,T1,DELIVERY,5000", Path.of("x.log"), 7);
            check("DELIVERY throws SettlementException", false);
        } catch (SettlementException e) {
            String m = e.getMessage();
            check("DELIVERY error names the file and line",
                    m.contains("x.log") && m.contains("7") && m.contains("DELIVERY"));
        }
    }

    static void standardFareRoundsDown() {
        Settled s = Settlement.settle(new StandardTrip("D", "T", 1001));
        check("1001 standard gives 800", s.driverShare() == 800);
    }

    static void poolShareAndNote() {
        Settled s = Settlement.settle(new PoolTrip("D", "T9", 2000));
        check("2000 pool gives 1400", s.driverShare() == 1400);
        check("pool note text",
                s.poolNote().equals(Optional.of("Pool trip T9 for D: fare 2000, driver share 70%")));
    }

    static void rejectsSignedFare() {
        String message = thrownMessage(() ->
                TripParser.parse("DRIVER_01,T1,STANDARD,+1000", Path.of("x.log"), 1));
        check("signed fare +1000 is rejected for the right reason",
                message != null && message.contains("'+1000'") && message.contains("whole pesewas"));
    }

    static void rejectsEmptyDriver() {
        String message = thrownMessage(() ->
                TripParser.parse(",T1,STANDARD,1000", Path.of("x.log"), 1));
        check("empty driver name is rejected for the right reason",
                message != null && message.contains("empty driver name"));
    }

    static String thrownMessage(Runnable action) {
        try {
            action.run();
            return null;
        } catch (SettlementException e) {
            return e.getMessage();
        }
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