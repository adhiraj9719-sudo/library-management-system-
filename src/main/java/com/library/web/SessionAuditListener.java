package com.library.web;

import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import java.util.concurrent.atomic.AtomicInteger;

/** Counts live HTTP sessions via the container's session lifecycle callbacks. */
public class SessionAuditListener implements HttpSessionListener {

    static final String ATTRIBUTE = SessionAuditListener.class.getName();
    private final AtomicInteger active = new AtomicInteger();

    @Override
    public void sessionCreated(HttpSessionEvent event) {
        active.incrementAndGet();
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent event) {
        active.decrementAndGet();
    }

    public int activeSessions() {
        return active.get();
    }
}
