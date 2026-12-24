package com.claseya.notification.service;

/** Published when a row is queued; delivery starts once the business transaction commits. */
record OutboxEntryEnqueued() {
}
