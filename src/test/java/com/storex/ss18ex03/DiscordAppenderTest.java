package com.storex.ss18ex03;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.storex.ss18ex03.logging.DiscordAppender;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class DiscordAppenderTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void shouldSendRedEmbedJsonOnlyForErrorLogs() throws Exception {
        List<String> receivedMethods = new CopyOnWriteArrayList<>();
        List<String> receivedContentTypes = new CopyOnWriteArrayList<>();
        List<String> receivedBodies = new CopyOnWriteArrayList<>();
        CountDownLatch latch = new CountDownLatch(1);

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/webhook", exchange -> {
            receivedMethods.add(exchange.getRequestMethod());
            receivedContentTypes.add(exchange.getRequestHeaders().getFirst("Content-Type"));
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            receivedBodies.add(body);
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            latch.countDown();
        });
        server.start();

        LoggerContext context = (LoggerContext) LoggerFactory.getILoggerFactory();
        DiscordAppender appender = new DiscordAppender();
        appender.setContext(context);
        appender.setApplicationName("storex-alert-service");
        appender.setWebhookUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/webhook");
        appender.start();

        Logger testLogger = context.getLogger("com.storex.ss18ex03.DiscordAppenderTestLogger");
        testLogger.setAdditive(false);
        testLogger.setLevel(Level.INFO);
        testLogger.addAppender(appender);

        try {
            testLogger.info("Normal heartbeat");
            assertThat(receivedBodies).isEmpty();

            testLogger.error("Lỗi DB", new IllegalStateException("Connection refused"));
            assertThat(latch.await(3, TimeUnit.SECONDS)).isTrue();

            assertThat(receivedMethods).containsExactly("POST");
            assertThat(receivedContentTypes.get(0)).contains("application/json");
            assertThat(receivedBodies).hasSize(1);

            JsonNode payload = objectMapper.readTree(receivedBodies.get(0));
            JsonNode embed = payload.path("embeds").get(0);
            assertThat(embed.path("color").asInt()).isEqualTo(15158332);
            assertThat(embed.path("title").asText()).isEqualTo("[ERROR] storex-alert-service");
            assertThat(embed.path("description").asText()).isEqualTo("Lỗi DB");
            assertThat(embed.path("fields").toString()).contains("Connection refused");
        } finally {
            testLogger.detachAppender(appender);
            appender.stop();
            server.stop(0);
        }
    }
}
