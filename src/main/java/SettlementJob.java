import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

final class SettlementJob {

    private SettlementJob() {}

    static SettlementResult run(List<Path> files, int threads) {
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Future<FileTally>> futures = new ArrayList<>(files.size());
            for (Path file : files) {
                futures.add(pool.submit(() -> FileSettler.settle(file)));
            }
            boolean completed = false;
            try {
                SettlementResult result = merge(futures);
                completed = true;
                return result;
            } finally {
                if (!completed) {
                    futures.forEach(future -> future.cancel(true));
                }
            }
        }
    }

    private static SettlementResult merge(List<Future<FileTally>> futures) {
        Map<String, DriverTotal> byDriver = new HashMap<>();
        long poolFares = 0;
        Set<String> poolNotes = new LinkedHashSet<>();
        for (Future<FileTally> future : futures) {
            FileTally tally = await(future);
            tally.byDriver().forEach((driver, total) -> byDriver.merge(driver, total, DriverTotal::plus));
            poolFares += tally.poolFares();
            poolNotes.addAll(tally.poolNotes());
        }
        return new SettlementResult(Map.copyOf(byDriver), poolFares, Set.copyOf(poolNotes));
    }

    private static FileTally await(Future<FileTally> future) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SettlementException("settlement was interrupted", e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof SettlementException settlementException) {
                throw settlementException;
            }
            throw new SettlementException("unexpected failure while settling a file", cause);
        }
    }
}