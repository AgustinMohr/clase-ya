package com.claseya.notification.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Delivers the outbox right after the business transaction commits, on the same thread: no
 * background thread and no periodic poll, so the database can suspend when there is no traffic.
 * A rolled-back transaction publishes nothing. Rows that fail stay FAILED and are picked up by the
 * next dispatch (or by the optional poll, {@code NOTIFICATION_POLL_ENABLED}).
 */
@Component
@ConditionalOnProperty(name = "app.notification.worker.enabled",
        havingValue = "true", matchIfMissing = true)
public class NotificationCommitDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationCommitDispatcher.class);

    private final NotificationOutboxWorker worker;
    private final TransactionTemplate outsideCommittedTransaction;

    public NotificationCommitDispatcher(NotificationOutboxWorker worker,
                                        PlatformTransactionManager transactionManager) {
        this.worker = worker;
        // After commit the finished transaction is still bound to the thread: suspend it so the
        // worker's own short transactions (claim, link token, mark) really commit.
        this.outsideCommittedTransaction = new TransactionTemplate(transactionManager);
        this.outsideCommittedTransaction.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_NOT_SUPPORTED);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEnqueued(OutboxEntryEnqueued event) {
        try {
            outsideCommittedTransaction.executeWithoutResult(status -> worker.processDue());
        } catch (RuntimeException ex) {
            // The business action already committed; never turn a delivery problem into an error.
            log.error("Outbox dispatch after commit failed; the row stays queued", ex);
        }
    }
}
