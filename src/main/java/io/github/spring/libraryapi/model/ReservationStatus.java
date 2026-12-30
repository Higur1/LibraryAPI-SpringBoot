package io.github.spring.libraryapi.model;

import java.util.List;

public enum ReservationStatus {
    WAITING,
    READY_FOR_PICKUP,
    CANCELLED,
    EXPIRED,
    FULFILLED;

    public static List<ReservationStatus> activeStatuses() {
        return List.of(WAITING, READY_FOR_PICKUP);
    }

    public boolean isActive() {
        return this == WAITING || this == READY_FOR_PICKUP;
    }
}
