package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;
import java.util.*;

public class MoviesStore {
    private final Map<Integer, Movie> movies = new HashMap<>();
    private int nextId = 1;

    public Movie addMovie(String title, int year) {
        Movie movie = new Movie(nextId, title, year);
        movies.put(nextId, movie);
        nextId++;
        return movie;
    }

    public Movie getMovieById(int id) {
        return movies.get(id);
    }

    public List<Movie> getAllMovies() {
        return new ArrayList<>(movies.values());
    }

    public List<Movie> getMoviesByYear(int year) {
        List<Movie> result = new ArrayList<>();
        for (Movie movie : movies.values()) {
            if (movie.getYear() == year) {
                result.add(movie);
            }
        }
        return result;
    }

    public boolean deleteMovie(int id) {
        return movies.remove(id) != null;
    }

    public void clear() {
        movies.clear();
        nextId = 1;
    }
}