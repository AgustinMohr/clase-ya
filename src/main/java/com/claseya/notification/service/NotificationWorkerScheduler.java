package com.claseya.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Optional periodic poll of the outbox (REVIEW2-002): retries FAILED rows on their backoff and
 * releases expired leases without waiting for the next dispatch. Off by default
 * ({@code NOTIFICATION_POLL_ENABLED=false}) because every poll wakes the database and keeps a
 * serverless compute (Neon) from suspending; {@link NotificationCommitDispatcher} delivers on
 * commit. A multi-instance deployment is safe because the claim uses {@code FOR UPDATE SKIP LOCKED}.
 */
@Component
@ConditionalOnProperty(name = {"app.notification.worker.enabled",
        "app.notification.worker.poll-enabled"}, havingValue = "true")
public class NotificationWorkerScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationWorkerScheduler.class);

    private final NotificationOutboxWorker worker;

    public NotificationWorkerScheduler(NotificationOutboxWorker worker) {
        this.worker = worker;
    }

    @Scheduled(fixedDelayString = "${app.notification.worker.poll-interval-ms:15000}")
    public void poll() {
        try {
            worker.processDue();
        } catch (RuntimeException ex) {
            log.error("Notification outbox poll failed; the next poll will retry", ex);
        }
    }
}
