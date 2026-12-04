import java.util.Map;
import java.util.Set;

record FileTally(Map<String, DriverTotal> byDriver, long poolFares, Set<String> poolNotes) {}