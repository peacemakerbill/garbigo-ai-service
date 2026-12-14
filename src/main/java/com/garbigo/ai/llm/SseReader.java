package com.garbigo.ai.llm;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Reads a server sent events body and hands each event to a handler. If nothing at all arrives for the given number
 * of seconds the stream is closed, so a provider that stalls cannot hold a thread for ever.
 */
final class SseReader {

    interface Handler {
        void event(String name, String data);
    }

    private static final ScheduledExecutorService WATCHDOG = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "sse-watchdog");
        t.setDaemon(true);
        return t;
    });

    private SseReader() {
    }

    /** @return true when the stream was cut because it went quiet */
    static boolean read(InputStream in, int idleSeconds, Handler handler) throws IOException {
        AtomicLong last = new AtomicLong(System.nanoTime());
        long idleNanos = TimeUnit.SECONDS.toNanos(Math.max(5, idleSeconds));
        AtomicBoolean stalled = new AtomicBoolean();
        ScheduledFuture<?> guard = WATCHDOG.scheduleWithFixedDelay(() -> {
            if (System.nanoTime() - last.get() > idleNanos) {
                stalled.set(true);
                try {
                    in.close();
                } catch (IOException ignored) {
                    // closing is the point, the reader below notices
                }
            }
        }, 2, 2, TimeUnit.SECONDS);
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String name = null;
            StringBuilder data = null;
            String line;
            while ((line = reader.readLine()) != null) {
                last.set(System.nanoTime());
                if (line.isEmpty()) {
                    if (data != null) {
                        handler.event(name, data.toString());
                    }
                    name = null;
                    data = null;
                } else if (line.startsWith(":")) {
                    continue;
                } else if (line.startsWith("event:")) {
                    name = line.substring(6).strip();
                } else if (line.startsWith("data:")) {
                    String piece = line.substring(5);
                    if (piece.startsWith(" ")) {
                        piece = piece.substring(1);
                    }
                    if (data == null) {
                        data = new StringBuilder(piece);
                    } else {
                        data.append('\n').append(piece);
                    }
                }
            }
            if (data != null) {
                handler.event(name, data.toString());
            }
            return false;
        } catch (IOException e) {
            if (stalled.get()) {
                return true;
            }
            throw e;
        } finally {
            guard.cancel(false);
        }
    }
}
