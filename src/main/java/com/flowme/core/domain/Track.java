package com.flowme.core.domain;

import java.time.Duration;

public record Track(
        String artist,
        String title,
        Duration length
) {
    public String format() {
        long totalSeconds = length != null ? length.getSeconds() : 0;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;
        return String.format("🎵 %s — %s (%d:%02d)", artist, title, minutes, seconds);
    }
    public String toFileLine() {
        long totalSeconds = length != null ? length.getSeconds() : 0;
        return artist + "|" + title + "|" + totalSeconds;
    }
}
