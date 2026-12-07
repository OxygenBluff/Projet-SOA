package com.biolab.sessions;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class SessionTimeoutTask {
    private final SessionRepository sessions;

    public SessionTimeoutTask(SessionRepository sessions) {
        this.sessions = sessions;
    }

    @Scheduled(fixedDelay = 1000)
    public void expireInactiveSessions() {
        sessions.expireInactiveSessions();
    }
}
