import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class FileSettler {

    private FileSettler() {}

    static FileTally settle(Path file) {
        try (BufferedReader reader = LogFiles.open(file)) {
            List<Trip> trips = new ArrayList<>();
            String line;
            int lineNumber = 0;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) {
                    continue;
                }
                trips.add(TripParser.parse(line, file, lineNumber));
            }
            return Settlement.tally(trips);
        } catch (IOException e) {
            throw new SettlementException("could not read " + file, e);
        }
    }
}