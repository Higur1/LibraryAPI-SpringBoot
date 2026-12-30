package io.github.spring.libraryapi.mappers;

import io.github.spring.libraryapi.dto.reservationDTO.ReservationResponseDTO;
import io.github.spring.libraryapi.model.Reservation;
import io.github.spring.libraryapi.service.ReservationView;
import org.springframework.stereotype.Component;

@Component
public class ReservationMapper {

    public ReservationResponseDTO toResponseReservationDTO(ReservationView view) {
        Reservation reservation = view.reservation();
        return new ReservationResponseDTO(
                reservation.getId(),
                reservation.getBook().getId(),
                reservation.getBook().getTitle(),
                reservation.getReader().getId(),
                reservation.getReader().getLogin(),
                reservation.getCopy() == null ? null : reservation.getCopy().getId(),
                reservation.getCopy() == null ? null : reservation.getCopy().getCode(),
                reservation.getStatus(),
                reservation.getCreatedAt(),
                reservation.getPickupDeadline(),
                view.queuePosition()
        );
    }
}
