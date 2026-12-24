package com.claseya.auth.service;

import com.claseya.notification.service.MessageLinkTokenService;
import com.claseya.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * AUTH-004: revokes every JWT issued before the call by bumping the user's session version, and
 * the user's pending message links, which are passwordless logins too (CR-02).
 */
@Service
public class SessionService {

    private final UserRepository userRepository;
    private final MessageLinkTokenService messageLinkTokenService;

    public SessionService(UserRepository userRepository,
                          MessageLinkTokenService messageLinkTokenService) {
        this.userRepository = userRepository;
        this.messageLinkTokenService = messageLinkTokenService;
    }

    @Transactional
    public void invalidateAllSessions(UUID userId) {
        userRepository.incrementSessionVersion(userId);
        messageLinkTokenService.revokeAll(userId);
    }
}
