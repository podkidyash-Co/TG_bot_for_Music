package com.flowme.core.storage;

import com.flowme.core.domain.Track;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * «Память» бота на обычных txt-файлах.
 * <ul>
 *   <li>{@code tracks_memory.txt} — известные треки (уже в базе)</li>
 *   <li>{@code tracks_queue.txt} — очередь на подгрузку с внешнего источника</li>
 * </ul>
 * Формат memory: {@code artist|title|durationSeconds} (по одной строке на трек).
 * Формат queue: произвольная строка-запрос (название / исполнитель).
 */
public class FileTrackMemory {

    private final Path memoryFile;
    private final Path queueFile;

    public FileTrackMemory(Path dataDir) {
        this.memoryFile = dataDir.resolve("tracks_memory.txt");
        this.queueFile = dataDir.resolve("tracks_queue.txt");
        ensureFiles();
    }

    /** Ищет трек в локальной памяти по подстроке (artist + title). */
    public Optional<Track> find(String query) {
        String q = normalize(query);
        if (q.isEmpty()) {
            return Optional.empty();
        }
        return readMemoryLines().stream()
                .map(this::parseLine)
                .flatMap(Optional::stream)
                .filter(t -> matches(t, q))
                .findFirst();
    }

    /** Есть ли трек в памяти. */
    public boolean contains(String query) {
        return find(query).isPresent();
    }

    /**
     * Добавляет запрос в очередь на подгрузку, если такого ещё нет.
     * @return true, если строка реально добавлена; false, если уже была в очереди
     */
    public boolean addToQueue(String query) {
        String line = query == null ? "" : query.trim();
        if (line.isEmpty()) {
            return false;
        }
        List<String> queue = readQueueLines();
        String normalized = normalize(line);
        boolean already = queue.stream().anyMatch(s -> normalize(s).equals(normalized));
        if (already) {
            return false;
        }
        appendLine(queueFile, line);
        return true;
    }

    /** Сохраняет (или обновляет) трек в памяти. */
    public void save(Track track) {
        List<String> lines = new ArrayList<>(readMemoryLines());
        String key = normalize(track.artist() + " " + track.title());
        lines.removeIf(line -> parseLine(line)
                .map(t -> normalize(t.artist() + " " + t.title()).equals(key))
                .orElse(false));
        lines.add(format(track));
        writeAll(memoryFile, lines);
    }

    public List<String> listQueue() {
        return readQueueLines();
    }

    // --- internal ---

    private void ensureFiles() {
        try {
            Files.createDirectories(memoryFile.getParent());
            if (!Files.exists(memoryFile)) {
                // стартовый набор, чтобы /track сразу что-то находил
                List<String> seed = List.of(
                        "Queen|Bohemian Rhapsody|355",
                        "Led Zeppelin|Stairway to Heaven|482",
                        "Nirvana|Smells Like Teen Spirit|301",
                        "Pink Floyd|Wish You Were Here|334",
                        "Radiohead|Karma Police|261"
                );
                writeAll(memoryFile, seed);
            }
            if (!Files.exists(queueFile)) {
                Files.writeString(queueFile, "", StandardCharsets.UTF_8);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Не удалось инициализировать файлы памяти: " + e.getMessage(), e);
        }
    }

    private List<String> readMemoryLines() {
        return readNonEmptyLines(memoryFile);
    }

    private List<String> readQueueLines() {
        return readNonEmptyLines(queueFile);
    }

    private List<String> readNonEmptyLines(Path path) {
        try {
            if (!Files.exists(path)) {
                return List.of();
            }
            return Files.readAllLines(path, StandardCharsets.UTF_8).stream()
                    .map(String::trim)
                    .filter(s -> !s.isEmpty() && !s.startsWith("#"))
                    .collect(Collectors.toList());
        } catch (IOException e) {
            throw new IllegalStateException("Ошибка чтения " + path + ": " + e.getMessage(), e);
        }
    }

    private void appendLine(Path path, String line) {
        try {
            Files.writeString(path, line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new IllegalStateException("Ошибка записи в " + path + ": " + e.getMessage(), e);
        }
    }

    private void writeAll(Path path, List<String> lines) {
        try {
            String content = lines.isEmpty()
                    ? ""
                    : String.join(System.lineSeparator(), lines) + System.lineSeparator();
            Files.writeString(path, content, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (IOException e) {
            throw new IllegalStateException("Ошибка записи " + path + ": " + e.getMessage(), e);
        }
    }

    private Optional<Track> parseLine(String line) {
        String[] parts = line.split("\\|", 3);
        if (parts.length < 2) {
            return Optional.empty();
        }
        String artist = parts[0].trim();
        String title = parts[1].trim();
        long seconds = 0;
        if (parts.length == 3) {
            try {
                seconds = Long.parseLong(parts[2].trim());
            } catch (NumberFormatException ignored) {
                seconds = 0;
            }
        }
        if (artist.isEmpty() || title.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Track(title, artist, Duration.ofSeconds(Math.max(0, seconds))));
    }

    private String format(Track track) {
        return track.artist() + "|" + track.title() + "|" + track.length().getSeconds();
    }

    private boolean matches(Track track, String normalizedQuery) {
        String haystack = normalize(track.artist() + " " + track.title());
        return haystack.contains(normalizedQuery);
    }

    private static String normalize(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).trim();
    }
}
