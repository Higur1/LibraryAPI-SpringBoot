package io.github.spring.libraryapi.service;

public record BookAvailability(long totalCopies, long availableCopies) {

    public static BookAvailability empty() {
        return new BookAvailability(0, 0);
    }
}
