package io.github.spring.libraryapi.service;

import io.github.spring.libraryapi.model.Reservation;

public record ReservationView(Reservation reservation, Long queuePosition) {
}
