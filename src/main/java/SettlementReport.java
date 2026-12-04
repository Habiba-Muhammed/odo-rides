import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class SettlementReport {

    private SettlementReport() {}

    static void write(SettlementResult result, Path file) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        List<String> lines = new ArrayList<>();
        lines.add("driver,trips,payout_pesewas");
        Map<String, DriverTotal> sorted = new TreeMap<>(result.byDriver());
        sorted.forEach((driver, total) ->
                lines.add(driver + "," + total.trips() + "," + total.payoutPesewas()));
        lines.add("TOTAL," + result.tripCount() + "," + result.grandTotal());
        Files.write(file, lines, StandardCharsets.UTF_8);
    }
}