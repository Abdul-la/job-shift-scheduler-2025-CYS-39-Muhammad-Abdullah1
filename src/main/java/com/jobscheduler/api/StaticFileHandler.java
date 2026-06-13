package com.jobscheduler.api;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public class StaticFileHandler implements HttpHandler {
    private static final String WEBROOT_PREFIX = "webroot/";

    private final Path frontendRoot;
    private final ClassLoader classLoader;

    public StaticFileHandler(Path frontendRoot) {
        this.frontendRoot = frontendRoot;
        this.classLoader = StaticFileHandler.class.getClassLoader();
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        HttpResponses.addCors(exchange);
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            HttpResponses.sendError(exchange, 405, "Method not allowed");
            return;
        }

        String rawPath = exchange.getRequestURI().getPath();
        String path = URLDecoder.decode(rawPath, StandardCharsets.UTF_8);
        if ("/".equals(path) || path.isBlank()) {
            path = "/index.html";
        }

        String relative = path.replaceFirst("^/", "");
        byte[] bytes = readBytes(relative);

        if (bytes == null && shouldFallbackToIndex(relative)) {
            bytes = readBytes("index.html");
            relative = "index.html";
        }

        if (bytes == null) {
            HttpResponses.sendError(exchange, 404, "File not found: " + path);
            return;
        }

        String contentType = contentType(relative);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private byte[] readBytes(String relative) throws IOException {
        if (frontendRoot != null) {
            Path root = frontendRoot.toAbsolutePath().normalize();
            Path file = root.resolve(relative).normalize();
            if (file.startsWith(root) && Files.isRegularFile(file)) {
                return Files.readAllBytes(file);
            }
        }
        String resourcePath = WEBROOT_PREFIX + relative.replace('\\', '/');
        try (InputStream in = classLoader.getResourceAsStream(resourcePath)) {
            if (in == null) {
                return null;
            }
            return in.readAllBytes();
        }
    }

    private static boolean shouldFallbackToIndex(String relative) {
        if (relative.contains(".")) {
            return relative.endsWith(".html");
        }
        return true;
    }

    private static String contentType(String filename) {
        String lower = filename.toLowerCase();
        if (lower.endsWith(".html")) {
            return "text/html; charset=utf-8";
        }
        if (lower.endsWith(".css")) {
            return "text/css; charset=utf-8";
        }
        if (lower.endsWith(".js")) {
            return "application/javascript; charset=utf-8";
        }
        if (lower.endsWith(".svg")) {
            return "image/svg+xml";
        }
        if (lower.endsWith(".ico")) {
            return "image/x-icon";
        }
        return "application/octet-stream";
    }
}
