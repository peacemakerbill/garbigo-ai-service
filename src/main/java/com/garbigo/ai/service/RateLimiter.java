package com.garbigo.ai.service;

import com.garbigo.ai.settings.SettingsService;
import com.garbigo.ai.exception.LimitExceededException;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keeps one person from flooding the assistant, and keeps one stolen session from draining the model budget.
 * Counts live in memory, which is right for one instance. Put a shared store behind it before running several.
 */
@Component
public class RateLimiter {

    private record Day(LocalDate date, int count) {
    }

    private final SettingsService settings;
    private final ConcurrentHashMap<String, Deque<Long>> minute = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Day> daily = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Deque<Long>> actions = new ConcurrentHashMap<>();

    public RateLimiter(SettingsService settings) {
        this.settings = settings;
    }

    /** Called once for every message a person sends. */
    public void checkMessage(String userId) {
        long now = System.currentTimeMillis();
        Deque<Long> window = minute.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() > 60_000) {
                window.pollFirst();
            }
            if (window.size() >= settings.integer("limits.messagesPerMinute")) {
                long wait = Math.max(1, (60_000 - (now - window.peekFirst())) / 1000);
                throw new LimitExceededException("You are sending messages very quickly. Please wait a moment.", wait);
            }
            window.addLast(now);
        }

        LocalDate today = LocalDate.now();
        Day updated = daily.compute(userId, (k, d) -> d == null || !d.date().equals(today)
                ? new Day(today, 1) : new Day(today, d.count() + 1));
        if (updated.count() > settings.integer("limits.messagesPerDay")) {
            throw new LimitExceededException("You have reached today's limit for Garbigo AI. It resets tomorrow.", 3600);
        }
        if (minute.size() > 20_000) {
            minute.entrySet().removeIf(e -> e.getValue().isEmpty());
        }
    }

    /** Called when an action that changes something is about to run. */
    public void checkAction(String userId) {
        long now = System.currentTimeMillis();
        Deque<Long> window = actions.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() > 3_600_000) {
                window.pollFirst();
            }
            if (window.size() >= settings.integer("limits.actionsPerHour")) {
                throw new LimitExceededException(
                        "That is a lot of changes in one hour. For your safety, please wait a while.", 600);
            }
            window.addLast(now);
        }
    }
}
