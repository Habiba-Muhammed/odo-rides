import java.nio.file.Path;

final class TripParser {

    private static final int FIELD_COUNT = 4;

    private TripParser() {}

    static Trip parse(String line, Path file, int lineNumber) {
        String where = file + ":" + lineNumber;
        String[] fields = line.split(",", -1);
        if (fields.length != FIELD_COUNT) {
            throw new SettlementException("expected " + FIELD_COUNT + " fields at " + where + ": " + line);
        }
        String driver = fields[0];
        String tripId = fields[1];
        String type = fields[2];
        if (driver.isBlank()) {
            throw new SettlementException("empty driver name at " + where + ": " + line);
        }
        long fare = parseFare(fields[3], where);

        return switch (type) {
            case "STANDARD" -> new StandardTrip(driver, tripId, fare);
            case "POOL" -> new PoolTrip(driver, tripId, fare);
            default -> throw new SettlementException(
                    "unknown trip type '" + type + "' at " + where + ": no settlement rule for it");
        };
    }

    private static long parseFare(String text, String where) {
        if (!text.matches("\\d+")) {
            throw new SettlementException("fare '" + text + "' must be whole pesewas (digits only) at " + where);
        }
        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new SettlementException("fare '" + text + "' is too large at " + where, e);
        }
    }
}