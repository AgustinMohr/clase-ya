package com.claseya;

import com.claseya.messaging.repository.ConversationRepository;
import com.claseya.model.Conversation;
import com.claseya.model.NotificationOutboxEntry;
import com.claseya.model.User;
import com.claseya.model.enums.OutboxStatus;
import com.claseya.model.enums.UserRole;
import com.claseya.model.enums.UserStatus;
import com.claseya.notification.repository.MessageLinkTokenRepository;
import com.claseya.notification.repository.NotificationOutboxRepository;
import com.claseya.notification.service.ActivationLinkSender;
import com.claseya.notification.service.ContactNotificationSender;
import com.claseya.notification.service.EmailContent;
import com.claseya.notification.service.EmailSender;
import com.claseya.notification.service.NotificationDeliveryException;
import com.claseya.notification.service.NotificationOutboxService;
import com.claseya.notification.service.NotificationWorkerScheduler;
import com.claseya.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * The outbox is delivered right after the business transaction commits, on the request thread,
 * with no background thread and no periodic poll by default. That lets Neon suspend when there is
 * no real traffic (the 15 s poll kept the compute awake and exhausted the free quota in 2026-12).
 *
 * <p>Own container and no test transaction: the dispatch only happens after a real commit.
 */
@SpringBootTest(properties = "app.notification.worker.enabled=true")
@ActiveProfiles("test")
class NotificationDispatchOnCommitIntegrationTest {

    private static final String TEST_SECRET =
            "test-secret-that-is-at-least-thirty-two-bytes-long-for-hmac-sha-256";

    private static final PostgreSQLContainer POSTGRES;

    static {
        POSTGRES = new PostgreSQLContainer("postgres:18")
                .withDatabaseName("claseya_dispatch")
                .withUsername("claseya")
                .withPassword("claseya");
        POSTGRES.start();
        Runtime.getRuntime().addShutdownHook(new Thread(POSTGRES::stop));
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("jwt.secret", () -> TEST_SECRET);
        registry.add("jwt.expiration", () -> "3600");
    }

    @MockitoBean
    private ContactNotificationSender contactSender;
    @MockitoBean
    private ActivationLinkSender activationLinkSender;
    @MockitoBean
    private EmailSender emailSender;

    @Autowired
    private NotificationOutboxService outboxService;
    @Autowired
    private NotificationOutboxRepository outboxRepository;
    @Autowired
    private MessageLinkTokenRepository linkTokenRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private ConversationRepository conversationRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private TransactionTemplate transactionTemplate;
    @Autowired
    private ApplicationContext context;

    @BeforeEach
    void clean() {
        reset(contactSender, activationLinkSender, emailSender);
        outboxRepository.deleteAll();
        outboxRepository.flush();
        linkTokenRepository.deleteAll();
        linkTokenRepository.flush();
    }

    @Test
    void contactRequestIsDeliveredRightAfterCommitWithoutPolling() {
        User teacher = createTeacher();
        Conversation conversation = conversationRepository.saveAndFlush(new Conversation());

        transactionTemplate.executeWithoutResult(status ->
                outboxService.enqueueContactRequest(teacher.getId(), conversation.getId(), "Ana"));

        verify(contactSender, times(1)).send(anyString(), anyString(), eq("Ana"), anyString());
        List<NotificationOutboxEntry> rows = outboxRepository.findAll();
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getStatus()).isEqualTo(OutboxStatus.SENT);
        // The single-use link is issued during delivery: it must be committed, not lost with the
        // business transaction that had already finished.
        assertThat(linkTokenRepository.count()).isEqualTo(1);
    }

    @Test
    void nothingIsSentWhenTheBusinessTransactionRollsBack() {
        transactionTemplate.executeWithoutResult(status -> {
            User user = createTeacher();
            outboxService.enqueueActivation(user.getId(), user.getEmail(),
                    UUID.randomUUID(), "raw-token");
            status.setRollbackOnly();
        });

        verify(activationLinkSender, never()).send(anyString(), anyString());
        assertThat(outboxRepository.count()).isZero();
    }

    @Test
    void aDeliveryFailureDoesNotFailTheCaller() {
        doThrow(new NotificationDeliveryException("provider down"))
                .when(emailSender).send(anyString(), any(EmailContent.class));

        User user = createTeacher();

        assertThatCode(() -> outboxService.enqueuePasswordReset(user.getId(),
                user.getEmail(), UUID.randomUUID(), "raw-token")).doesNotThrowAnyException();

        List<NotificationOutboxEntry> rows = outboxRepository.findAll();
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getStatus()).isEqualTo(OutboxStatus.FAILED);
        assertThat(rows.get(0).getAttempts()).isEqualTo(1);
    }

    @Test
    void thePeriodicPollIsOffByDefault() {
        assertThat(context.getBeanProvider(NotificationWorkerScheduler.class).getIfAvailable())
                .isNull();
    }

    private User createTeacher() {
        User user = new User();
        user.setEmail("dispatch+" + UUID.randomUUID() + "@test.com");
        user.setName("Profe Dispatch");
        user.setPasswordHash(passwordEncoder.encode("Password123"));
        user.setRole(UserRole.TEACHER);
        user.setStatus(UserStatus.ACTIVE);
        return userRepository.saveAndFlush(user);
    }
}
