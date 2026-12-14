package com.garbigo.ai.controller;

import com.garbigo.ai.dto.ChatResult;
import com.garbigo.ai.exception.ApiException;
import com.garbigo.ai.exception.LimitExceededException;
import com.garbigo.ai.exception.LlmException;
import com.garbigo.ai.service.ChatEvents;
import com.garbigo.ai.util.Json;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Writes a chat turn to the app as server sent events: delta (more words), reset (the words so far were a lead in to
 * tool calls), tool and step (what the assistant is doing), then done with the whole result, or error.
 *
 * <p>The stream is written straight to the servlet response. It does not use SseEmitter, because that hands the
 * request to another thread and the security filters then run a second time. If the person's connection drops, the
 * writer goes quiet and the turn still finishes and is saved, so the chat is whole when they come back.
 */
final class ChatStream implements ChatEvents {

    private final HttpServletResponse response;
    private OutputStream out;
    private boolean started;
    private boolean broken;

    ChatStream(HttpServletResponse response) {
        this.response = response;
    }

    /** Whether anything has been sent. Before that, errors can still be an ordinary HTTP error. */
    synchronized boolean started() {
        return started;
    }

    @Override
    public boolean streams() {
        return true;
    }

    @Override
    public void delta(String text) {
        send("delta", Map.of("t", text));
    }

    @Override
    public void reset() {
        send("reset", Map.of());
    }

    @Override
    public void tool(String name, String label) {
        send("tool", Map.of("tool", name, "label", label));
    }

    @Override
    public void step(ChatResult.Step step) {
        send("step", step);
    }

    void done(ChatResult result) {
        send("done", result);
    }

    void error(RuntimeException e) {
        int status = 500;
        String message = "Something went wrong. Please try again.";
        if (e instanceof LlmException l) {
            status = l.status();
            message = l.getMessage();
        } else if (e instanceof ApiException a) {
            status = a.status();
            message = a.getMessage();
        } else if (e instanceof LimitExceededException l) {
            status = 429;
            message = l.getMessage();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", message);
        body.put("status", status);
        send("error", body);
    }

    private synchronized void send(String event, Object data) {
        if (broken) {
            return;
        }
        try {
            if (!started) {
                response.setStatus(200);
                response.setContentType("text/event-stream");
                response.setCharacterEncoding("UTF-8");
                response.setHeader("Cache-Control", "no-cache, no-store");
                response.setHeader("X-Accel-Buffering", "no");
                out = response.getOutputStream();
                started = true;
            }
            String text = "event: " + event + "\ndata: " + Json.write(data) + "\n\n";
            out.write(text.getBytes(StandardCharsets.UTF_8));
            out.flush();
            response.flushBuffer();
        } catch (IOException e) {
            broken = true;
        }
    }
}
