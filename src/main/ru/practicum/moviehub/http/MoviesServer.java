package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpServer;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;

public class MoviesServer {

    private final HttpServer server;
    private final MoviesStore store;
    private final Gson gson = new Gson();

    public MoviesServer(MoviesStore store, int port) {
        try {
            this.store = store;
            this.server = HttpServer.create(new InetSocketAddress(port), 0);

            server.createContext("/movies", exchange -> {

                try {
                    String method = exchange.getRequestMethod();
                    String path = exchange.getRequestURI().getPath();
                    String query = exchange.getRequestURI().getQuery();

                    if (path.equals("/movies")) {
                        if (method.equals("GET")) {
                            handleGetAll(exchange, query);
                        } else if (method.equals("POST")) {
                            handlePost(exchange);
                        } else {
                            send(exchange, 405, new ErrorResponse("Method Not Allowed"));
                        }
                        return;
                    }

                    if (path.startsWith("/movies/")) {
                        String idStr = path.substring("/movies/".length());

                        int id;
                        try {
                            id = Integer.parseInt(idStr);
                        } catch (NumberFormatException e) {
                            send(exchange, 400, new ErrorResponse("Некорректный ID"));
                            return;
                        }

                        if (method.equals("GET")) {
                            handleGetById(exchange, id);
                        } else if (method.equals("DELETE")) {
                            handleDelete(exchange, id);
                        } else {
                            send(exchange, 405, new ErrorResponse("Method Not Allowed"));
                        }
                        return;
                    }

                    send(exchange, 404, new ErrorResponse("Not Found"));

                } catch (Exception e) {
                    send(exchange, 500, new ErrorResponse("Internal Server Error"));
                }
            });

        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void handleGetAll(com.sun.net.httpserver.HttpExchange exchange, String query) throws IOException {
        if (query != null && query.startsWith("year=")) {
            try {
                int year = Integer.parseInt(query.substring(5));
                send(exchange, 200, store.getByYear(year));
            } catch (Exception e) {
                send(exchange, 400, new ErrorResponse("Некорректный параметр запроса — 'year'"));
            }
            return;
        }

        send(exchange, 200, store.getAll());
    }

    private void handleGetById(com.sun.net.httpserver.HttpExchange exchange, int id) throws IOException {
        var movie = store.get(id);
        if (movie.isPresent()) {
            send(exchange, 200, movie.get());
        } else {
            send(exchange, 404, new ErrorResponse("Фильм не найден"));
        }
    }

    private void handleDelete(com.sun.net.httpserver.HttpExchange exchange, int id) throws IOException {
        if (store.delete(id)) {
            exchange.sendResponseHeaders(204, -1);
        } else {
            send(exchange, 404, new ErrorResponse("Фильм не найден"));
        }
    }

    private void handlePost(com.sun.net.httpserver.HttpExchange exchange) throws IOException {

        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.contains("application/json")) {
            exchange.sendResponseHeaders(415, -1);
            return;
        }

        String body = new String(exchange.getRequestBody().readAllBytes());

        Movie movie;
        try {
            movie = gson.fromJson(body, Movie.class);
        } catch (Exception e) {
            send(exchange, 422, new ErrorResponse("Некорректный JSON"));
            return;
        }

        List<String> errors = new ArrayList<>();

        if (movie.getTitle() == null || movie.getTitle().isBlank()) {
            errors.add("название не должно быть пустым");
        } else if (movie.getTitle().length() > 100) {
            errors.add("название слишком длинное");
        }

        int year = movie.getYear();
        int maxYear = Year.now().getValue() + 1;

        if (year < 1888 || year > maxYear) {
            errors.add("год должен быть между 1888 и " + maxYear);
        }

        if (!errors.isEmpty()) {
            send(exchange, 422, new ErrorResponse("Ошибка валидации", errors));
            return;
        }

        send(exchange, 201, store.add(movie));
    }

    private void send(com.sun.net.httpserver.HttpExchange exchange, int status, Object body) throws IOException {
        byte[] response = gson.toJson(body).getBytes();
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(status, response.length);
        exchange.getResponseBody().write(response);
        exchange.getResponseBody().close();
    }

    public void start() {
        server.start(); // запускаем сервер
        System.out.println("Сервер запущен");
    }

    public void stop() {
        server.stop(0); // 0 = остановить сразу
        System.out.println("Сервер остановлен");
    }
}