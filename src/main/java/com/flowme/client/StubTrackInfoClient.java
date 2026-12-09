package com.flowme.client;

import com.flowme.core.domain.Track;
import com.flowme.core.port.TrackInfoClient;
import com.flowme.core.service.MusicStorageService;

import java.util.List;
import java.util.Optional;

public class StubTrackInfoClient implements TrackInfoClient {

    private final MusicStorageService storageService;

    public StubTrackInfoClient(MusicStorageService storageService) {
        this.storageService = storageService;
    }

    @Override
    public Optional<Track> findTrack(String query) {
        List<Track> found = storageService.processQueue(query);
        return found.isEmpty() ? Optional.empty() : Optional.of(found.get(0));
    }

    @Override
    public List<Track> findSimilar(Track base, int limit) {
        return storageService.getAllSavedTracks().stream()
                .filter(t -> !t.equals(base))
                .limit(limit)
                .toList();
    }
}
