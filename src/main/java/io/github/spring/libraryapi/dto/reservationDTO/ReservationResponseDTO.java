package io.github.spring.libraryapi.dto.reservationDTO;

import io.github.spring.libraryapi.model.ReservationStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;
import java.util.UUID;

@Schema(name = "ReservationResponse")
public record ReservationResponseDTO(
        UUID id,
        UUID bookId,
        String bookTitle,
        UUID readerId,
        String readerLogin,
        UUID copyId,
        String copyCode,
        ReservationStatus status,
        LocalDateTime createdAt,
        LocalDateTime pickupDeadline,
        Long queuePosition
) {
}
