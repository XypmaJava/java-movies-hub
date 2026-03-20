package ru.practicum.moviehub.http;

import com.google.gson.Gson;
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
    private static final Gson gson = new Gson();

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
                // Замечание #1: Использование ErrorResponse вместо Map
                ErrorResponse error = new ErrorResponse("Метод не поддерживается");
                sendError(exchange, 405, gson.toJson(error));
            }
        } catch (Exception e) {
            e.printStackTrace();
            ErrorResponse error = new ErrorResponse("Внутренняя ошибка сервера");
            sendError(exchange, 500, gson.toJson(error));
        }
    }

    private void handleGet(HttpExchange exchange, String path, String query) throws IOException {
        if (path.equals("/movies")) {
            if (query != null && query.startsWith("year=")) {
                handleGetByYear(exchange, query);
            } else {
                handleGetAllMovies(exchange);
            }
        } else if (path.startsWith("/movies/")) {
            handleGetMovieById(exchange, path);
        } else {
            ErrorResponse error = new ErrorResponse("Эндпоинт не найден");
            sendError(exchange, 404, gson.toJson(error));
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
                ErrorResponse error = new ErrorResponse("Некорректный параметр запроса — 'year'");
                sendError(exchange, 400, gson.toJson(error));
                return;
            }

            List<Movie> movies = store.getMoviesByYear(year);
            String jsonResponse = gson.toJson(movies);
            sendJson(exchange, 200, jsonResponse);
        } catch (NumberFormatException e) {
            ErrorResponse error = new ErrorResponse("Некорректный параметр запроса — 'year'");
            sendError(exchange, 400, gson.toJson(error));
        }
    }

    private void handleGetMovieById(HttpExchange exchange, String path) throws IOException {
        try {
            String idStr = path.substring(8); // Удаляем "/movies/"
            int id = Integer.parseInt(idStr);
            Movie movie = store.getMovieById(id);

            if (movie == null) {
                ErrorResponse error = new ErrorResponse("Фильм не найден");
                sendError(exchange, 404, gson.toJson(error));
            } else {
                String jsonResponse = gson.toJson(movie);
                sendJson(exchange, 200, jsonResponse);
            }
        } catch (NumberFormatException e) {
            ErrorResponse error = new ErrorResponse("Некорректный ID");
            sendError(exchange, 400, gson.toJson(error));
        }
    }

    private void handlePost(HttpExchange exchange, String path) throws IOException {
        if (!path.equals("/movies")) {
            ErrorResponse error = new ErrorResponse("Эндпоинт не найден");
            sendError(exchange, 404, gson.toJson(error));
            return;
        }

        // Замечание #3: Правильная проверка Content-Type через парсинг
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.contains("application/json")) {
            ErrorResponse error = new ErrorResponse("Unsupported Media Type");
            sendError(exchange, 415, gson.toJson(error));
            return;
        }

        try {
            String body = readRequestBody(exchange);

            // Парсим JSON в Map для проверки полей
            Map<String, Object> request = gson.fromJson(body, Map.class);

            // Проверяем наличие полей
            if (request == null) {
                List<String> details = List.of("Некорректный JSON");
                ErrorResponse error = new ErrorResponse("Ошибка валидации", details);
                sendError(exchange, 400, gson.toJson(error));
                return;
            }

            String title = (String) request.get("title");
            Object yearObj = request.get("year");
            int year = yearObj instanceof Double ? ((Double) yearObj).intValue() : 0;

            List<String> errors = validateMovie(title, year);
            if (!errors.isEmpty()) {
                // Замечание #1: Используем ErrorResponse с details
                ErrorResponse error = new ErrorResponse("Ошибка валидации", errors);
                sendError(exchange, 422, gson.toJson(error));
                return;
            }

            Movie movie = store.addMovie(title, year);
            String jsonResponse = gson.toJson(movie);
            sendJson(exchange, 201, jsonResponse);
        } catch (Exception e) {
            // Замечание #2: Для некорректного JSON должен быть 400, а не 422
            List<String> details = List.of("Некорректный JSON");
            ErrorResponse error = new ErrorResponse("Ошибка валидации", details);
            sendError(exchange, 400, gson.toJson(error));
        }
    }

    private void handleDelete(HttpExchange exchange, String path) throws IOException {
        if (!path.startsWith("/movies/")) {
            ErrorResponse error = new ErrorResponse("Эндпоинт не найден");
            sendError(exchange, 404, gson.toJson(error));
            return;
        }

        try {
            String idStr = path.substring(8);
            int id = Integer.parseInt(idStr);

            if (store.deleteMovie(id)) {
                sendNoContent(exchange);
            } else {
                ErrorResponse error = new ErrorResponse("Фильм не найден");
                sendError(exchange, 404, gson.toJson(error));
            }
        } catch (NumberFormatException e) {
            ErrorResponse error = new ErrorResponse("Некорректный ID");
            sendError(exchange, 400, gson.toJson(error));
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