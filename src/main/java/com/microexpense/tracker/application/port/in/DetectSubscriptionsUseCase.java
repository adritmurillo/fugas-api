package com.microexpense.tracker.application.port.in;

import com.microexpense.tracker.application.dto.DetectedSubscription;
import com.microexpense.tracker.domain.model.UserAccount;

import java.util.List;

public interface DetectSubscriptionsUseCase {

    List<DetectedSubscription> detectActiveSubscriptions(String userId);

    default List<DetectedSubscription> detectActiveSubscriptions() {
        return detectActiveSubscriptions(UserAccount.DEFAULT_LOCAL_USER_ID);
    }
}
