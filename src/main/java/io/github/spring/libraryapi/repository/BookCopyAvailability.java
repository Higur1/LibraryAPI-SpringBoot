package io.github.spring.libraryapi.repository;

import java.util.UUID;

public interface BookCopyAvailability {
    UUID getBookId();

    long getTotalCopies();

    long getAvailableCopies();
}
