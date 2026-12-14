import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class RankingStore {
    private final File file;

    RankingStore(File file) {
        this.file = file;
    }

    // 새 기록을 파일에 추가하고 전체 기록 중 이번 기록의 순위를 반환함
    int save(long millis, int deaths, List<String> players) throws IOException {
        List<Entry> entries = load();
        Entry result = new Entry(millis, deaths, players);
        append(result);
        entries.add(result);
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
        try (BufferedReader reader = new BufferedReader(new FileReader(file, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                // 파일 한 행은 시간, 데스 수, 참가자 2~4명의 닉네임을 탭으로 구분함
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
                    // 숫자 형식이 잘못된 행만 건너뛰고 나머지 기록은 계속 읽음
                }
            }
        } catch (FileNotFoundException e) {
            // 첫 실행으로 기록 파일이 없으면 빈 목록 사용. 기존 파일 접근 실패는 호출부에 전달함
            if (file.exists()) throw e;
        }
        return entries;
    }

    private void append(Entry entry) throws IOException {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file, StandardCharsets.UTF_8, true))) {
            writer.write(entry.millis + "\t" + entry.deaths + "\t" + String.join("\t", entry.players));
            writer.newLine();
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

        // 클리어 시간이 짧은 순서로 정렬하고 동률이면 데스 수가 적은 기록 우선함
        private int compareTo(Entry other) {
            int timeOrder = Long.compare(millis, other.millis);
            return timeOrder == 0 ? Integer.compare(deaths, other.deaths) : timeOrder;
        }
    }
}
