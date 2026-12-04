import java.util.Map;
import java.util.Set;

record SettlementResult(Map<String, DriverTotal> byDriver, long poolFares, Set<String> poolNotes) {

    long grandTotal() {
        return byDriver.values().stream().mapToLong(DriverTotal::payoutPesewas).sum();
    }

    int tripCount() {
        return byDriver.values().stream().mapToInt(DriverTotal::trips).sum();
    }
}