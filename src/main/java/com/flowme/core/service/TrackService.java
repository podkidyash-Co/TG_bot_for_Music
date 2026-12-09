package com.flowme.core.service;

import com.flowme.core.domain.Track;
import com.flowme.core.exception.TrackNotFoundException;
import com.flowme.core.port.TrackInfoClient;
import com.flowme.core.storage.FileTrackMemory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Логика /track:
 * <ol>
 *   <li>Сначала смотрим локальную память (txt).</li>
 *   <li>Если нет — пробуем внешний источник (API / stub).</li>
 *   <li>Если нашли во внешнем — сохраняем в память и отдаём.</li>
 *   <li>Если нигде нет — кладём запрос в очередь на подгрузку и сообщаем об этом.</li>
 * </ol>
 */
@Service
public class TrackService {

    private static final int SIMILAR_LIMIT = 5;

    private final TrackInfoClient client;
    private final FileTrackMemory memory;

    public TrackService(TrackInfoClient client, FileTrackMemory memory) {
        this.client = client;
        this.memory = memory;
    }

    /**
     * Результат поиска трека с учётом памяти и очереди.
     * Либо найденный {@link Track}, либо сообщение про очередь.
     */
    public TrackLookupResult lookup(String query) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) {
            throw new TrackNotFoundException(q);
        }

        // 1. Память (локальный txt)
        Optional<Track> fromMemory = memory.find(q);
        if (fromMemory.isPresent()) {
            return TrackLookupResult.found(fromMemory.get());
        }

        // 2. Внешний источник (API / stub)
        Optional<Track> fromClient = client.findTrack(q);
        if (fromClient.isPresent()) {
            Track track = fromClient.get();
            memory.save(track); // подтянули — кладём в память
            return TrackLookupResult.found(track);
        }

        // 3. Нигде нет → очередь на подгрузку
        boolean added = memory.addToQueue(q);
        String message = added
                ? "Трека «" + q + "» нет в базе. Добавил в очередь на подгрузку — загрузим позже."
                : "Трека «" + q + "» нет в базе. Он уже стоит в очереди на подгрузку.";
        return TrackLookupResult.queued(message);
    }

    /** Для совместимости: либо трек, либо исключение. */
    public Track getTrack(String query) {
        TrackLookupResult result = lookup(query);
        if (result.isFound()) {
            return result.track();
        }
        throw new TrackNotFoundException(query);
    }

    public List<Track> getSimilar(String query) {
        Track base = getTrack(query);
        return client.findSimilar(base, SIMILAR_LIMIT);
    }

    /** DTO результата поиска. */
    public record TrackLookupResult(Track track, String queueMessage) {
        public static TrackLookupResult found(Track track) {
            return new TrackLookupResult(track, null);
        }

        public static TrackLookupResult queued(String message) {
            return new TrackLookupResult(null, message);
        }

        public boolean isFound() {
            return track != null;
        }
    }
}
