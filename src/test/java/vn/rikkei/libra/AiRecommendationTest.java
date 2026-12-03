package vn.rikkei.libra;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.libra.ai.AiRecommendationService;
import vn.rikkei.libra.ai.RecommendationRequest;
import vn.rikkei.libra.book.BookRepository;
import vn.rikkei.libra.common.BusinessException;

@SpringBootTest
@Transactional
class AiRecommendationTest {
    @Autowired BookRepository books;
    @Autowired ObjectMapper mapper;

    @Test
    void mapsOnlyAvailableUniqueBooksAndSeparatesSystemFromUser() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        AtomicReference<String> capturedRequest = new AtomicReference<>();
        HttpServer server = fakeLlm(exchange -> {
            calls.incrementAndGet();
            capturedRequest.set(exchange.getRequestHeaders().getFirst("Authorization") + "\n"
                    + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 200, "ignored prefix ```json\n{\"recommendations\":["
                    + "{\"bookId\":2,\"reason\":\"trinh thám\"},"
                    + "{\"bookId\":99999,\"reason\":\"bịa\"},"
                    + "{\"bookId\":2,\"reason\":\"trùng\"},"
                    + "{\"bookId\":3,\"reason\":\"khoa học\"},"
                    + "{\"bookId\":1,\"reason\":\"vượt limit\"}] }\n``` trailing text");
        });
        try {
            var result = service(server).recommend(new RecommendationRequest("  inject me  ", 2));
            assertEquals("inject me", result.query());
            assertEquals("fake-model", result.model());
            assertEquals(2, result.items().size());
            assertEquals(2L, result.items().get(0).bookId());
            assertEquals("Sherlock Holmes Toàn Tập", result.items().get(0).title());
            assertEquals(3L, result.items().get(1).bookId());
            assertEquals(1, calls.get());
            assertRequest(capturedRequest.get());
        } finally { server.stop(0); }
    }

    @Test
    void retriesMalformedJsonOnceThenReturnsAiBadOutput() throws Exception {
        AtomicInteger calls = new AtomicInteger();
        HttpServer server = fakeLlm(exchange -> {
            int call = calls.incrementAndGet();
            respond(exchange, 200, call == 1 ? "not json" : "{\"wrong\":[]}");
        });
        try {
            BusinessException error = assertThrows(BusinessException.class,
                    () -> service(server).recommend(new RecommendationRequest("need a book", 2)));
            assertEquals(2, calls.get(), "the fake endpoint should receive both attempts");
            assertEquals("AI_BAD_OUTPUT", error.getCode());
            assertEquals(502, error.getStatus().value());
            assertEquals(2, calls.get());
        } finally { server.stop(0); }
    }

    private void assertRequest(String raw) throws Exception {
        assertTrue(raw.startsWith("Bearer fake-key\n"));
        JsonNode request = mapper.readTree(raw.substring(raw.indexOf('\n') + 1));
        assertEquals("fake-model", request.path("model").asText());
        JsonNode messages = request.path("messages");
        assertEquals("system", messages.get(0).path("role").asText());
        assertEquals("user", messages.get(1).path("role").asText());
        assertFalse(messages.get(0).path("content").asText().contains("inject me"));
        assertTrue(messages.get(1).path("content").asText().contains("inject me"));
        assertTrue(messages.get(1).path("content").asText().contains("Sherlock Holmes Toàn Tập"));
        assertFalse(messages.get(1).path("content").asText().contains("Án Mạng Trên Chuyến Tàu Tốc Hành"));
    }

    private AiRecommendationService service(HttpServer server) {
        return new AiRecommendationService(books, mapper, "http://127.0.0.1:" + server.getAddress().getPort(),
                "fake-key", "fake-model", 3);
    }

    private HttpServer fakeLlm(com.sun.net.httpserver.HttpHandler handler) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/chat/completions", handler);
        server.start();
        return server;
    }

    private void respond(HttpExchange exchange, int status, String content) throws IOException {
        String body = mapper.writeValueAsString(java.util.Map.of("choices", java.util.List.of(
                java.util.Map.of("message", java.util.Map.of("content", content)))));
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var output = exchange.getResponseBody()) { output.write(bytes); }
    }
}
