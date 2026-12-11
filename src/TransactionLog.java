import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class TransactionLog {
    public enum Operation { OPEN, DEPOSIT, WITHDRAW, TRANSFER }

    public enum Status { SUCCESS, INSUFFICIENT_FUNDS }

    public record Entry(long id, Instant timestamp, Operation operation,
                        Integer fromId, Integer toId, long amount, Status status) {}

    private final List<Entry> entries = new ArrayList<>();

    public synchronized void record(Operation operation, Integer fromId, Integer toId,
                                    long amount, boolean accepted) {
        Status status = accepted ? Status.SUCCESS : Status.INSUFFICIENT_FUNDS;
        entries.add(new Entry(entries.size() + 1L, Instant.now(), operation,
                fromId, toId, amount, status));
    }

    public synchronized List<Entry> snapshot() {
        return new ArrayList<>(entries);
    }

    public void writeCsv(Path path) throws IOException {
        List<Entry> snapshot = snapshot();
        try (BufferedWriter writer = Files.newBufferedWriter(path)) {
            writer.write("id,timestamp,operation,from_account,to_account,amount,status");
            writer.newLine();
            for (Entry entry : snapshot) {
                String from = entry.fromId() == null ? "" : entry.fromId().toString();
                String to = entry.toId() == null ? "" : entry.toId().toString();
                writer.write(entry.id() + "," + entry.timestamp() + "," + entry.operation()
                        + "," + from + "," + to + "," + entry.amount() + "," + entry.status());
                writer.newLine();
            }
        }
    }
}