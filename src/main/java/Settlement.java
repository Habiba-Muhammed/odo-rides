import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class Settlement {

    static final long STANDARD_DRIVER_PERCENT = 80;
    static final long POOL_DRIVER_PERCENT = 70;

    private Settlement() {}

    static Settled settle(Trip trip) {
        return switch (trip) {
            case StandardTrip standard -> new Settled(
                    share(standard.fare(), STANDARD_DRIVER_PERCENT), 0, Optional.empty());
            case PoolTrip pool -> new Settled(
                    share(pool.fare(), POOL_DRIVER_PERCENT), pool.fare(), Optional.of(poolNote(pool)));
        };
    }

    static FileTally tally(List<Trip> trips) {
        Map<String, DriverTotal> byDriver = new HashMap<>();
        long poolFares = 0;
        Set<String> poolNotes = new LinkedHashSet<>();
        for (Trip trip : trips) {
            Settled settled = settle(trip);
            byDriver.merge(trip.driver(), new DriverTotal(1, settled.driverShare()), DriverTotal::plus);
            poolFares += settled.poolFare();
            settled.poolNote().ifPresent(poolNotes::add);
        }
        return new FileTally(Map.copyOf(byDriver), poolFares, Set.copyOf(poolNotes));
    }

    private static long share(long fare, long driverPercent) {
        return fare * driverPercent / 100;
    }

    private static String poolNote(PoolTrip pool) {
        return "Pool trip " + pool.tripId() + " for " + pool.driver() + ": fare " + pool.fare()
                + ", driver share " + POOL_DRIVER_PERCENT + "%";
    }
}