package ru.practicum.moviehub.http;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.practicum.moviehub.store.MoviesStore;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MoviesApiTest {

    @BeforeAll
    static void beforeAll() {

    }

    @BeforeEach
    void beforeEach() {

    }

    @AfterAll
    static void afterAll() {

    }

    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        // создаём HTTP-клиент с таймаутом 2 секунды
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();

        // создаём GET-запрос на /movies
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://localhost:8080/movies"))
                .GET()
                .build();

        // обработчик тела
        HttpResponse.BodyHandler<String> responseBodyHandler =
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8);

        // отправляем запрос
        HttpResponse<String> resp = client.send(req, responseBodyHandler);

        // проверка статуса
        assertEquals(200, resp.statusCode(),
                "GET /movies должен вернуть 200");

        // проверка заголовка
        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");

        assertEquals("application/json; charset=UTF-8",
                contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        // проверка, что это массив
        String body = resp.body().trim();
        assertTrue(body.startsWith("[") && body.endsWith("]"),
                "Ожидается JSON-массив");

        // проверка, что массив пустой
        assertEquals("[]", body,
                "При пустом хранилище должен возвращаться пустой массив");
    }
        @Test
        void getMovies_whenEmpty_returnsEmptyArray() throws Exception {

            MoviesServer server = new MoviesServer(new MoviesStore(), 8080);
            server.start();

            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(2))
                    .build();

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("http://localhost:8080/movies"))
                    .GET()
                    .build();

            HttpResponse<String> resp =
                    client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            server.stop();

            assertEquals(200, resp.statusCode(),
                    "GET /movies должен вернуть 200");

            String contentTypeHeaderValue =
                    resp.headers().firstValue("Content-Type").orElse("");

            assertEquals("application/json; charset=UTF-8",
                    contentTypeHeaderValue,
                    "Content-Type должен содержать формат данных и кодировку");

            String body = resp.body().trim();
            assertTrue(body.startsWith("[") && body.endsWith("]"),
                    "Ожидается JSON-массив");
        }
}