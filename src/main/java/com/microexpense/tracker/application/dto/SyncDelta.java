package com.microexpense.tracker.application.dto;

import java.time.Instant;
import java.util.List;

/**
 * Delta snapshot returned by repositories for incremental offline-first synchronization.
 */
public record SyncDelta<T>(
        List<T> upserted,
        List<String> deletedIds
) {
    public static <T> SyncDelta<T> empty() {
        return new SyncDelta<>(List.of(), List.of());
    }
}
