package io.github.spring.libraryapi.dto.reservationDTO;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

@Schema(name = "ReservationRequest")
public record ReservationRequestDTO(
        @NotNull(message = "required field")
        UUID bookId
) {
}
