import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

final class LogFiles {

    static final AtomicInteger READERS_OPENED = new AtomicInteger();
    static final AtomicInteger READERS_CLOSED = new AtomicInteger();

    private LogFiles() {}

    static List<Path> listLogs(Path dir) throws IOException {
        List<Path> logs = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.log")) {
            for (Path path : stream) {
                logs.add(path);
            }
        }
        logs.sort(Comparator.naturalOrder());
        return logs;
    }

    static BufferedReader open(Path file) throws IOException {
        BufferedReader delegate = Files.newBufferedReader(file, StandardCharsets.UTF_8);
        READERS_OPENED.incrementAndGet();
        return new BufferedReader(delegate) {
            @Override
            public void close() throws IOException {
                try {
                    super.close();
                } finally {
                    READERS_CLOSED.incrementAndGet();
                }
            }
        };
    }

    static void resetCounters() {
        READERS_OPENED.set(0);
        READERS_CLOSED.set(0);
    }
}