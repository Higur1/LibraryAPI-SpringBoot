package io.github.spring.libraryapi.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class ReservationExpirationScheduler {

    private final ReservationService reservationService;

    @Scheduled(fixedDelayString = "${library.reservation.expiration-check-ms:3600000}")
    public void expireOverdueReservations() {
        int expired = reservationService.expireOverdue();
        if (expired > 0) {
            log.info("Expired {} reservation(s) ready for pickup past the deadline", expired);
        }
    }
}
