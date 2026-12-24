package com.microexpense.tracker.application.port.in;

import com.microexpense.tracker.application.dto.IngestMobileNotificationCommand;
import com.microexpense.tracker.application.dto.NotificationIngestResult;

/**
 * Inbound port for real-time ingestion of Android/iOS bank & wallet notifications (Yape, Plin, BCP, Interbank).
 */
public interface IngestMobileNotificationUseCase {

    NotificationIngestResult ingestNotification(String userId, IngestMobileNotificationCommand command);
}
