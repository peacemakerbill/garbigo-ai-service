package com.garbigo.ai.controller;

import com.garbigo.ai.config.AiProperties;
import com.garbigo.ai.exception.ApiException;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

/**
 * Serves the test console: a small web page that stands in for the app, so the assistant can be tried without Flutter.
 * Only the listed files are served, and the whole page can be switched off with AI_CONSOLE_ENABLED=false.
 */
@RestController
public class ConsoleController {

    private static final Map<String, MediaType> FILES = Map.of(
            "index.html", MediaType.TEXT_HTML,
            "console.css", new MediaType("text", "css"),
            "console.js", new MediaType("text", "javascript"),
            "logo.svg", new MediaType("image", "svg+xml"));

    private final AiProperties props;

    public ConsoleController(AiProperties props) {
        this.props = props;
    }

    @GetMapping({"/console", "/console/"})
    public ResponseEntity<byte[]> page() {
        return file("index.html");
    }

    @GetMapping("/console/{name:[a-z.]+}")
    public ResponseEntity<byte[]> asset(@PathVariable String name) {
        return file(name);
    }

    private ResponseEntity<byte[]> file(String name) {
        MediaType type = FILES.get(name);
        if (!props.console().enabled() || type == null) {
            throw ApiException.notFound("There is nothing at this address.");
        }
        try (InputStream in = new ClassPathResource("console/" + name).getInputStream()) {
            return ResponseEntity.ok()
                    .contentType(type)
                    .cacheControl(CacheControl.noCache())
                    .body(in.readAllBytes());
        } catch (IOException e) {
            throw ApiException.notFound("There is nothing at this address.");
        }
    }
}
