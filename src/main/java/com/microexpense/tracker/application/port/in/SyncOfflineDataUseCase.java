package com.microexpense.tracker.application.port.in;

import com.microexpense.tracker.application.dto.SyncPullResponse;
import com.microexpense.tracker.application.dto.SyncPushCommand;
import com.microexpense.tracker.application.dto.SyncPushResult;

import java.time.Instant;

/**
 * Inbound port for offline-first mobile synchronization (idempotent batch push + tombstone delta pull).
 */
public interface SyncOfflineDataUseCase {

    SyncPushResult pushOfflineChanges(String userId, SyncPushCommand command);

    SyncPullResponse pullChangesSince(String userId, Instant since);
}
