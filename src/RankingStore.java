import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class RankingStore {
    private final Path file;

    RankingStore(Path file) {
        this.file = file.toAbsolutePath();
    }

    int save(long millis, int deaths, List<String> players) throws IOException {
        List<Entry> entries = load();
        Entry result = new Entry(millis, deaths, players);
        entries.add(result);
        write(entries);
        entries.sort(Entry::compareTo);
        return entries.indexOf(result) + 1;
    }

    String topTen() throws IOException {
        List<Entry> entries = load();
        entries.sort(Entry::compareTo);
        StringBuilder rows = new StringBuilder();
        for (int i = 0; i < Math.min(entries.size(), 10); i++) {
            Entry entry = entries.get(i);
            rows.append('\n').append(i + 1).append('\t')
                    .append(entry.millis).append('\t').append(entry.deaths).append('\t')
                    .append(String.join(", ", entry.players));
        }
        return rows.toString();
    }

    private List<Entry> load() throws IOException {
        List<Entry> entries = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file.toFile()), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] fields = line.split("\\t", -1);
                if (fields.length < 4 || fields.length > 6) continue;

                try {
                    long millis = Long.parseLong(fields[0]);
                    int deaths = Integer.parseInt(fields[1]);
                    List<String> players = Arrays.asList(fields).subList(2, fields.length);
                    if (millis >= 0 && deaths >= 0 && !players.contains("")) {
                        entries.add(new Entry(millis, deaths, players));
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (FileNotFoundException e) {
            if (!Files.notExists(file)) throw e;
        }
        return entries;
    }

    private void write(List<Entry> entries) throws IOException {
        Path temporaryFile = Files.createTempFile(file.getParent(), "ranking-", ".tmp");
        try {
            try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                    new FileOutputStream(temporaryFile.toFile()), StandardCharsets.UTF_8))) {
                for (Entry entry : entries) {
                    writer.write(entry.millis + "\t" + entry.deaths + "\t" + String.join("\t", entry.players));
                    writer.newLine();
                }
            }
            Files.move(temporaryFile, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporaryFile);
        }
    }

    private static final class Entry {
        private final long millis;
        private final int deaths;
        private final List<String> players;

        private Entry(long millis, int deaths, List<String> players) {
            this.millis = millis;
            this.deaths = deaths;
            this.players = players;
        }

        private int compareTo(Entry other) {
            int timeOrder = Long.compare(millis, other.millis);
            return timeOrder == 0 ? Integer.compare(deaths, other.deaths) : timeOrder;
        }
    }
}
