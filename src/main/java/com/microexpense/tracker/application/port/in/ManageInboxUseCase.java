package com.microexpense.tracker.application.port.in;

import com.microexpense.tracker.application.dto.ConfirmInboxBatchCommand;
import com.microexpense.tracker.application.dto.ConfirmInboxBatchResult;
import com.microexpense.tracker.application.dto.ConfirmPendingTransactionCommand;
import com.microexpense.tracker.application.dto.CreatePendingTransactionCommand;
import com.microexpense.tracker.application.dto.IngestMobileNotificationCommand;
import com.microexpense.tracker.application.dto.NotificationIngestResult;
import com.microexpense.tracker.domain.model.PendingTransaction;

import java.util.List;

/**
 * Inbound port for the "Por confirmar" pending transaction Inbox.
 */
public interface ManageInboxUseCase {

    List<PendingTransaction> listPending(String userId);

    PendingTransaction enqueuePending(String userId, CreatePendingTransactionCommand command);

    NotificationIngestResult enqueueFromNotification(String userId, IngestMobileNotificationCommand command);

    String confirmPending(String userId, String pendingId, ConfirmPendingTransactionCommand command);

    ConfirmInboxBatchResult confirmBatch(String userId, ConfirmInboxBatchCommand command);

    boolean dismissPending(String userId, String pendingId);
}
