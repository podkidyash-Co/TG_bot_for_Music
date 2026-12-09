package com.flowme.core.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.flowme.core.domain.Track;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class MusicStorageService {

    private static final String USER_AGENT = "TGMusicBot/1.0 ( timur.dev@example.com )";

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final Path storageFile;
    private final Path queueFile;

    // Кэш в оперативной памяти: хранит треки и по запросу, и по ключу "исполнитель|название"
    private final Map<String, Track> memoryCache = new ConcurrentHashMap<>();

    public MusicStorageService(String memoryFilePath, String queueFilePath) {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.objectMapper = new ObjectMapper();
        this.storageFile = Path.of(memoryFilePath);
        this.queueFile = Path.of(queueFilePath);

        loadAndCleanFile();
    }

    /**
     * 1. Загружает треки из tracks_memory.txt при старте и сразу удаляет из файла дубликаты.
     */
    private void loadAndCleanFile() {
        if (!Files.exists(storageFile)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(storageFile, StandardCharsets.UTF_8);
            Map<String, Track> uniqueTracks = new LinkedHashMap<>();

            for (String line : lines) {
                if (line.isBlank()) continue;
                String[] parts = line.split("\\|");
                if (parts.length == 3) {
                    String artist = parts[0].trim();
                    String title = parts[1].trim();
                    long seconds = Long.parseLong(parts[2].trim());

                    Track track = new Track(artist, title, Duration.ofSeconds(seconds));
                    String uniqueKey = buildUniqueKey(track);

                    uniqueTracks.putIfAbsent(uniqueKey, track);
                    memoryCache.put(uniqueKey, track);
                    memoryCache.put(title.toLowerCase(), track);
                }
            }

            // Перезаписываем файл без повторов
            List<String> cleanLines = uniqueTracks.values().stream()
                    .map(t -> t.artist() + "|" + t.title() + "|" + (t.length() != null ? t.length().getSeconds() : 0))
                    .toList();
            Files.write(storageFile, cleanLines, StandardCharsets.UTF_8);

        } catch (Exception e) {
            System.err.println("Ошибка чтения или очистки файла памяти: " + e.getMessage());
        }
    }

    private String buildUniqueKey(Track track) {
        return (track.artist() + "|" + track.title()).toLowerCase().trim();
    }

    private synchronized void appendToFile(Track track) {
        try {
            long seconds = track.length() != null ? track.length().getSeconds() : 0;
            String line = track.artist() + "|" + track.title() + "|" + seconds + System.lineSeparator();
            Files.writeString(
                    storageFile,
                    line,
                    StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException e) {
            System.err.println("Ошибка записи трека в файл: " + e.getMessage());
        }
    }

    private synchronized void removeFromQueueFile(String query) {
        if (!Files.exists(queueFile)) return;
        try {
            List<String> lines = Files.readAllLines(queueFile, StandardCharsets.UTF_8);
            List<String> updated = lines.stream()
                    .filter(line -> !line.trim().equalsIgnoreCase(query.trim()))
                    .collect(Collectors.toList());
            Files.write(queueFile, updated, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("Ошибка очистки очереди: " + e.getMessage());
        }
    }

    /**
     * 2. Обрабатывает очередь, не записывает дубликаты и чистит файл очереди.
     */
    public synchronized List<Track> processQueue(String rawQueueText) {
        if (rawQueueText == null || rawQueueText.isBlank()) {
            return List.of();
        }

        List<String> queries = Arrays.stream(rawQueueText.split("\\R"))
                .map(String::trim)
                .filter(line -> !line.isEmpty())
                .collect(Collectors.toList());

        List<Track> processedTracks = new ArrayList<>();

        for (String query : queries) {
            String cacheKey = query.toLowerCase();

            // Если трек уже есть в памяти, просто убираем его из очереди и идем дальше
            if (memoryCache.containsKey(cacheKey)) {
                processedTracks.add(memoryCache.get(cacheKey));
                removeFromQueueFile(query);
                continue;
            }

            searchSingleTrack(query).ifPresent(track -> {
                String uniqueKey = buildUniqueKey(track);

                // Пишем в файл ТОЛЬКО если такой пары Исполнитель|Название еще нет
                if (!memoryCache.containsKey(uniqueKey)) {
                    appendToFile(track);
                }

                memoryCache.put(uniqueKey, track);
                memoryCache.put(cacheKey, track);
                processedTracks.add(track);
                removeFromQueueFile(query);
            });

            sleepQuietly(1100);
        }

        return processedTracks;
    }

    /**
     * 3. Ищет трек в MusicBrainz (берет до 5 результатов, чтобы найти ненулевую длительность).
     */
    private Optional<Track> searchSingleTrack(String trackTitle) {
        String baseUrl = "https://musicbrainz.org" + "/ws/2/recording/";
        String luceneQuery = "recording:\"" + trackTitle.replace("\"", "") + "\"";
        String encodedQuery = URLEncoder.encode(luceneQuery, StandardCharsets.UTF_8);
        String params = "?fmt=json&limit=5&query=" + encodedQuery;

        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(baseUrl + params))
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "application/json")
                        .timeout(Duration.ofSeconds(10))
                        .GET()
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

                if (response.statusCode() == 200) {
                    JsonNode root = objectMapper.readTree(response.body());
                    JsonNode recordings = root.path("recordings");

                    if (recordings.isArray() && !recordings.isEmpty()) {
                        // 1. Всегда берем самый релевантный трек (самый популярный артист)
                        JsonNode bestItem = recordings.get(0);
                        String title = bestItem.path("title").asText(trackTitle);

                        String artist = "Unknown Artist";
                        JsonNode artistCredit = bestItem.path("artist-credit");
                        if (artistCredit.isArray() && !artistCredit.isEmpty()) {
                            artist = artistCredit.get(0).path("name").asText("Unknown Artist");
                        }

                        // 2. Ищем длительность сначала у этой записи, а если там 0 — у других записей ЭТОГО ЖЕ артиста
                        long lengthMs = bestItem.path("length").asLong(0);
                        if (lengthMs == 0) {
                            for (JsonNode rec : recordings) {
                                String recArtist = rec.path("artist-credit").path(0).path("name").asText("");
                                long recLen = rec.path("length").asLong(0);
                                if (recArtist.equalsIgnoreCase(artist) && recLen > 0) {
                                    lengthMs = recLen;
                                    break;
                                }
                            }
                        }

                        long durationSeconds = Math.round(lengthMs / 1000.0);
                        artist = artist.replace("|", "-");
                        title = title.replace("|", "-");

                        return Optional.of(new Track(artist, title, Duration.ofSeconds(durationSeconds)));
                    }
                    return Optional.empty();
                } else if (response.statusCode() == 503) {
                    sleepQuietly(2500);
                } else {
                    return Optional.empty();
                }
            } catch (Exception e) {
                sleepQuietly(2000);
            }
        }
        return Optional.empty();
    }

    public List<Track> getAllSavedTracks() {
        return memoryCache.values().stream().distinct().toList();
    }

    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
