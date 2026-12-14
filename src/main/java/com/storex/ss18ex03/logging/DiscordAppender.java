package com.storex.ss18ex03.logging;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.AppenderBase;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Custom Logback appender that sends ERROR-level log events as JSON embeds to a Discord/Slack webhook.
 */
public class DiscordAppender extends AppenderBase<ILoggingEvent> {

    private static final int RED_EMBED_COLOR = 15158332;
    private static final int MAX_STACKTRACE_LENGTH = 900;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpClient httpClient;

    private String webhookUrl;
    private String applicationName = "storex-service";
    private int connectTimeoutMs = 3000;
    private int readTimeoutMs = 5000;

    public void setWebhookUrl(String webhookUrl) {
        this.webhookUrl = webhookUrl;
    }

    public void setApplicationName(String applicationName) {
        this.applicationName = applicationName;
    }

    public void setConnectTimeoutMs(int connectTimeoutMs) {
        this.connectTimeoutMs = connectTimeoutMs;
    }

    public void setReadTimeoutMs(int readTimeoutMs) {
        this.readTimeoutMs = readTimeoutMs;
    }

    @Override
    public void start() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
        super.start();
    }

    @Override
    protected void append(ILoggingEvent eventObject) {
        if (eventObject == null || eventObject.getLevel().levelInt < Level.ERROR_INT) {
            return;
        }
        if (webhookUrl == null || webhookUrl.isBlank()) {
            return;
        }

        try {
            String payload = buildJsonPayload(eventObject);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(webhookUrl.trim()))
                    .timeout(Duration.ofMillis(readTimeoutMs))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                addError("Webhook returned HTTP status " + response.statusCode() + ": " + response.body());
            }
        } catch (Exception ex) {
            addError("Failed to deliver ERROR alert to webhook", ex);
        }
    }

    private String buildJsonPayload(ILoggingEvent eventObject) throws Exception {
        List<Map<String, Object>> fields = new ArrayList<>();
        fields.add(Map.of("name", "Logger", "value", eventObject.getLoggerName(), "inline", true));
        fields.add(Map.of("name", "Thread", "value", eventObject.getThreadName(), "inline", true));

        IThrowableProxy throwable = eventObject.getThrowableProxy();
        if (throwable != null) {
            String stackTrace = ThrowableProxyUtil.asString(throwable);
            if (stackTrace.length() > MAX_STACKTRACE_LENGTH) {
                stackTrace = stackTrace.substring(0, MAX_STACKTRACE_LENGTH) + "...";
            }
            fields.add(Map.of("name", "Exception", "value", "```" + stackTrace + "```", "inline", false));
        }

        Map<String, Object> embed = new LinkedHashMap<>();
        embed.put("title", "[ERROR] " + applicationName);
        embed.put("description", eventObject.getFormattedMessage());
        embed.put("color", RED_EMBED_COLOR);
        embed.put("timestamp", Instant.ofEpochMilli(eventObject.getTimeStamp()).toString());
        embed.put("fields", fields);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("content", "**[ERROR]** `" + applicationName + "`: " + eventObject.getFormattedMessage());
        body.put("embeds", List.of(embed));
        return objectMapper.writeValueAsString(body);
    }
}
