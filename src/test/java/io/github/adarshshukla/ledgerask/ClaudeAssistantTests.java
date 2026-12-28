package io.github.adarshshukla.ledgerask;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

import com.sun.net.httpserver.HttpServer;
import io.github.adarshshukla.ledgerask.ask.AskService;
import io.github.adarshshukla.ledgerask.ask.AssistantException;
import io.github.adarshshukla.ledgerask.audit.AuditLog;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Runs the real Spring AI client against a small local server that plays back canned Claude replies, so the whole
 * tool-calling round trip is tested without an API key or any cost.
 */
@SpringBootTest
@ActiveProfiles("claude")
@Import(FixedClock.class)
class ClaudeAssistantTests {

    private static final Queue<String> replies = new ArrayDeque<>();
    private static final List<String> requests = new ArrayList<>();
    private static final HttpServer server = startServer();

    @Autowired
    AskService service;
    @Autowired
    AuditLog audit;

    @DynamicPropertySource
    static void useLocalServer(DynamicPropertyRegistry registry) {
        registry.add("spring.ai.anthropic.base-url", () -> "http://127.0.0.1:" + server.getAddress().getPort());
        registry.add("spring.ai.anthropic.api-key", () -> "test-key");
        registry.add("spring.ai.anthropic.max-retries", () -> 0);
    }

    @BeforeEach
    void reset() {
        replies.clear();
        requests.clear();
    }

    @AfterAll
    static void stopServer() {
        server.stop(0);
    }

    @Test
    void claudePicksTheLookupAndJavaSuppliesTheFigure() {
        replies.add(reply("tool_use", """
                {"type":"thinking","thinking":"","signature":"sig-123"},
                {"type":"tool_use","id":"toolu_1","name":"totalSpent",
                 "input":{"from":"2026-02-01","to":"2026-02-28","category":"FOOD"}}"""));
        replies.add(reply("end_turn", "{\"type\":\"text\",\"text\":\"You spent ₹2,760.75 on food in February.\"}"));

        var answer = service.ask("asha", "What did food cost me last month? {braces} are fine");

        assertThat(answer.answer()).isEqualTo("You spent ₹2,760.75 on food in February.");
        assertThat(answer.mode()).isEqualTo("claude");
        assertThat(answer.lookups()).singleElement().satisfies(l -> assertThat(l.result()).isEqualTo("INR 2760.75"));
        assertThat(requests).hasSize(2);
        assertThat(requests.get(0)).contains("Today is 2026-03-15", "claude-opus-5-6", "{braces}")
                .doesNotContain("temperature", "top_p", "top_k", "asha");
        assertThat(requests.get(1)).contains("tool_result", "2760.75", "sig-123");
    }

    @Test
    void unfinishedReplyIsNotShownAsAnAnswer() {
        replies.add(reply("max_tokens", "{\"type\":\"text\",\"text\":\"You spent ₹2,7\"}"));

        assertThatThrownBy(() -> service.ask("asha", "How much on food?")).isInstanceOf(AssistantException.class);
        assertThat(audit.recent("asha").getFirst().outcome()).isEqualTo("FAILED");
    }

    @Test
    void serverErrorBecomesAFriendlyMessage() {
        assertThatThrownBy(() -> service.ask("asha", "What is my balance?")).isInstanceOf(AssistantException.class)
                .hasMessageContaining("isn't available right now");
    }

    private static String reply(String stopReason, String content) {
        return """
                {"id":"msg_1","type":"message","role":"assistant","model":"claude-opus-5-6","content":[%s],
                 "stop_reason":"%s","stop_sequence":null,"usage":{"input_tokens":10,"output_tokens":10}}"""
                .formatted(content, stopReason);
    }

    private static HttpServer startServer() {
        try {
            var http = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            http.createContext("/v1/messages", exchange -> {
                requests.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                var body = replies.poll();
                var bytes = (body == null ? "{\"type\":\"error\",\"error\":{\"type\":\"api_error\",\"message\":\"down\"}}"
                        : body).getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(body == null ? 500 : 200, bytes.length);
                try (var out = exchange.getResponseBody()) {
                    out.write(bytes);
                }
            });
            http.start();
            return http;
        }
        catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
