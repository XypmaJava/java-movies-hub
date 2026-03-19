package ru.practicum.moviehub.http;

import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.*;

public class MoviesHandler extends BaseHttpHandler {
    private final MoviesStore store;
    private static final int MIN_YEAR = 1888;
    private static final int MAX_YEAR = Year.now().getValue() + 1;

    public MoviesHandler(MoviesStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        String query = exchange.getRequestURI().getQuery();

        try {
            if (method.equals("GET")) {
                handleGet(exchange, path, query);
            } else if (method.equals("POST")) {
                handlePost(exchange, path);
            } else if (method.equals("DELETE")) {
                handleDelete(exchange, path);
            } else {
                sendError(exchange, 405, gson.toJson(new ErrorResponse("Метод не поддерживается")));
            }
        } catch (Exception e) {
            e.printStackTrace();
            sendError(exchange, 500, gson.toJson(new ErrorResponse("Внутренняя ошибка сервера")));
        }
    }

    private void handleGet(HttpExchange exchange, String path, String query) throws IOException {
        if (path.equals("/movies")) {
            // GET /movies или GET /movies?year=YYYY
            if (query != null && query.startsWith("year=")) {
                handleGetByYear(exchange, query);
            } else {
                handleGetAllMovies(exchange);
            }
        } else if (path.startsWith("/movies/")) {
            handleGetMovieById(exchange, path);
        } else {
            sendError(exchange, 404, gson.toJson(new ErrorResponse("Эндпоинт не найден")));
        }
    }

    private void handleGetAllMovies(HttpExchange exchange) throws IOException {
        List<Movie> movies = store.getAllMovies();
        String jsonResponse = gson.toJson(movies);
        sendJson(exchange, 200, jsonResponse);
    }

    private void handleGetByYear(HttpExchange exchange, String query) throws IOException {
        try {
            String yearStr = query.substring(5); // Удаляем "year="
            int year = Integer.parseInt(yearStr);

            if (year < MIN_YEAR || year > MAX_YEAR) {
                sendError(exchange, 400, gson.toJson(new ErrorResponse("Некорректный параметр запроса — 'year'")));
                return;
            }

            List<Movie> movies = store.getMoviesByYear(year);
            String jsonResponse = gson.toJson(movies);
            sendJson(exchange, 200, jsonResponse);
        } catch (NumberFormatException e) {
            sendError(exchange, 400, gson.toJson(new ErrorResponse("Некорректный параметр запроса — 'year'")));
        }
    }

    private void handleGetMovieById(HttpExchange exchange, String path) throws IOException {
        try {
            String idStr = path.substring(8); // Удаляем "/movies/"
            int id = Integer.parseInt(idStr);
            Movie movie = store.getMovieById(id);

            if (movie == null) {
                sendError(exchange, 404, gson.toJson(new ErrorResponse("Фильм не найден")));
            } else {
                String jsonResponse = gson.toJson(movie);
                sendJson(exchange, 200, jsonResponse);
            }
        } catch (NumberFormatException e) {
            sendError(exchange, 400, gson.toJson(new ErrorResponse("Некорректный ID")));
        }
    }

    private void handlePost(HttpExchange exchange, String path) throws IOException {
        if (!path.equals("/movies")) {
            sendError(exchange, 404, gson.toJson(new ErrorResponse("Эндпоинт не найден")));
            return;
        }

        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.contains("application/json")) {
            sendError(exchange, 415, gson.toJson(new ErrorResponse("Unsupported Media Type")));
            return;
        }

        try {
            String body = readRequestBody(exchange);
            Map<String, Object> request = gson.fromJson(body, Map.class);

            String title = (String) request.get("title");
            Double yearDouble = (Double) request.get("year");
            int year = yearDouble != null ? yearDouble.intValue() : 0;

            List<String> errors = validateMovie(title, year);
            if (!errors.isEmpty()) {
                Map<String, Object> errorResponse = new LinkedHashMap<>();
                errorResponse.put("error", "Ошибка валидации");
                errorResponse.put("details", errors);
                sendError(exchange, 422, gson.toJson(errorResponse));
                return;
            }

            Movie movie = store.addMovie(title, year);
            String jsonResponse = gson.toJson(movie);
            sendJson(exchange, 201, jsonResponse);
        } catch (Exception e) {
            Map<String, Object> errorResponse = new LinkedHashMap<>();
            errorResponse.put("error", "Ошибка валидации");
            errorResponse.put("details", List.of("Некорректный JSON"));
            sendError(exchange, 422, gson.toJson(errorResponse));
        }
    }

    private void handleDelete(HttpExchange exchange, String path) throws IOException {
        if (!path.startsWith("/movies/")) {
            sendError(exchange, 404, gson.toJson(new ErrorResponse("Эндпоинт не найден")));
            return;
        }

        try {
            String idStr = path.substring(8);
            int id = Integer.parseInt(idStr);

            if (store.deleteMovie(id)) {
                sendNoContent(exchange);
            } else {
                sendError(exchange, 404, gson.toJson(new ErrorResponse("Фильм не найден")));
            }
        } catch (NumberFormatException e) {
            sendError(exchange, 400, gson.toJson(new ErrorResponse("Некорректный ID")));
        }
    }

    private List<String> validateMovie(String title, int year) {
        List<String> errors = new ArrayList<>();

        if (title == null || title.trim().isEmpty()) {
            errors.add("название не должно быть пустым");
        } else if (title.length() > 100) {
            errors.add("название не должно превышать 100 символов");
        }

        if (year < MIN_YEAR || year > MAX_YEAR) {
            errors.add(String.format("год должен быть между %d и %d", MIN_YEAR, MAX_YEAR));
        }

        return errors;
    }

    private String readRequestBody(HttpExchange exchange) throws IOException {
        try (InputStream is = exchange.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}