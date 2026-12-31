package com.apextrade.api;

import com.apextrade.api.Dtos.SubmitRequest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal JDK-only HTTP server.
 *
 * <pre>
 * GET  /api/health
 * GET  /api/state                 full snapshot
 * GET  /api/events                Server-Sent Events: "state" event on every change and every tick
 * POST /api/orders                submit an order (idempotent on clientOrderId)
 * POST /api/orders/{id}/cancel
 * POST /api/kill                  global halt + mass cancel
 * POST /api/resume
 * </pre>
 *
 * This is a stopgap transport; gRPC/WebSocket (per the architecture spec) replace it once the API shape settles.
 */
public final class ApiServer {
    private static final Pattern CANCEL = Pattern.compile("^/api/orders/([^/]+)/cancel$");

    private final ApexEngine engine;
    private final HttpServer http;
    private final ObjectMapper json =
            new ObjectMapper().configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private final List<BlockingQueue<String>> subscribers = new CopyOnWriteArrayList<>();
    private ScheduledExecutorService ticker;

    public ApiServer(ApexEngine engine, int port) throws IOException {
        this.engine = engine;
        this.http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        this.http.createContext("/api/", this::handle);
        this.http.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
    }

    /** @param tickMillis market tick period; 0 disables the ticker (tests drive ticks manually) */
    public void start(long tickMillis) {
        http.start();
        if (tickMillis > 0) {
            ticker = Executors.newSingleThreadScheduledExecutor();
            ticker.scheduleAtFixedRate(
                    () -> {
                        try {
                            engine.tick();
                            broadcast();
                        } catch (RuntimeException e) {
                            e.printStackTrace();
                        }
                    },
                    tickMillis,
                    tickMillis,
                    TimeUnit.MILLISECONDS);
        }
    }

    public void stop() {
        if (ticker != null) {
            ticker.shutdownNow();
        }
        http.stop(0);
    }

    public int port() {
        return http.getAddress().getPort();
    }

    /** Synchronized so snapshots are queued in the order they were taken; a stale one must never land last. */
    synchronized void broadcast() {
        if (subscribers.isEmpty()) {
            return;
        }
        String payload;
        try {
            payload = json.writeValueAsString(engine.snapshot());
        } catch (JsonProcessingException e) {
            return;
        }
        for (BlockingQueue<String> q : subscribers) {
            while (!q.offer(payload)) {
                q.poll(); // drop the oldest frame for slow clients
            }
        }
    }

    private void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String method = ex.getRequestMethod();
        try {
            if (method.equals("GET") && path.equals("/api/health")) {
                send(ex, 200, Map.of("status", "ok"));
            } else if (method.equals("GET") && path.equals("/api/state")) {
                send(ex, 200, engine.snapshot());
            } else if (method.equals("GET") && path.equals("/api/events")) {
                stream(ex);
            } else if (method.equals("POST") && path.equals("/api/orders")) {
                SubmitRequest req = json.readValue(ex.getRequestBody(), SubmitRequest.class);
                var resp = engine.submit(req);
                broadcast();
                send(ex, 200, resp);
            } else if (method.equals("POST") && CANCEL.matcher(path).matches()) {
                Matcher m = CANCEL.matcher(path);
                m.matches();
                String id = m.group(1);
                if (!engine.hasOrder(id)) {
                    send(ex, 404, Map.of("error", "unknown order " + id));
                } else if (!engine.cancel(id)) {
                    send(ex, 409, Map.of("error", "order " + id + " is not open"));
                } else {
                    broadcast();
                    send(ex, 200, Map.of("orderId", id, "canceled", true));
                }
            } else if (method.equals("POST") && path.equals("/api/kill")) {
                int canceled = engine.kill("operator kill switch");
                broadcast();
                send(ex, 200, Map.of("killed", true, "canceled", canceled));
            } else if (method.equals("POST") && path.equals("/api/resume")) {
                engine.resume();
                broadcast();
                send(ex, 200, Map.of("killed", false));
            } else {
                send(ex, 404, Map.of("error", "not found"));
            }
        } catch (JsonProcessingException e) {
            send(ex, 400, Map.of("error", "invalid JSON: " + e.getOriginalMessage()));
        } catch (IllegalArgumentException e) {
            send(ex, 400, Map.of("error", String.valueOf(e.getMessage())));
        } catch (RuntimeException e) {
            e.printStackTrace();
            send(ex, 500, Map.of("error", "internal error"));
        }
    }

    private void send(HttpExchange ex, int status, Object body) throws IOException {
        byte[] bytes = json.writeValueAsBytes(body);
        ex.getResponseHeaders().set("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    private void stream(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().set("Content-Type", "text/event-stream");
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        ex.sendResponseHeaders(200, 0);
        BlockingQueue<String> queue = new ArrayBlockingQueue<>(8);
        try (OutputStream out = ex.getResponseBody()) {
            synchronized (this) {
                queue.add(json.writeValueAsString(engine.snapshot()));
                subscribers.add(queue);
            }
            while (true) {
                String msg = queue.poll(15, TimeUnit.SECONDS);
                String frame = msg == null ? ": ping\n\n" : "event: state\ndata: " + msg + "\n\n";
                out.write(frame.getBytes(StandardCharsets.UTF_8));
                out.flush();
            }
        } catch (IOException e) {
            // client disconnected
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            subscribers.remove(queue);
        }
    }
}
