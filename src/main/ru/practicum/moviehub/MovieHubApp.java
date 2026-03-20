package ru.practicum.moviehub;

import ru.practicum.moviehub.http.MoviesServer;
import ru.practicum.moviehub.store.MoviesStore;

public class MovieHubApp {
    public static void main(String[] args) {
        try {
            // Создаём хранилище для фильмов
            final MoviesStore store = new MoviesStore();

            // Создаём HTTP-сервер с хранилищем и портом 8080
            final MoviesServer server = new MoviesServer(store, 8080);

            // Добавляем hook для корректной остановки сервера при завершении приложения
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                server.stop();
            }));

            // Запускаем сервер
            server.start();

        } catch (Exception e) {
            System.err.println("Ошибка при запуске сервера: " + e.getMessage());
            e.printStackTrace();
        }
    }
}