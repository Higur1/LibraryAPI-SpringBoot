package io.github.spring.libraryapi.controller;

import io.github.spring.libraryapi.dto.reservationDTO.ReservationRequestDTO;
import io.github.spring.libraryapi.dto.reservationDTO.ReservationResponseDTO;
import io.github.spring.libraryapi.mappers.ReservationMapper;
import io.github.spring.libraryapi.model.ReservationStatus;
import io.github.spring.libraryapi.security.CurrentUserService;
import io.github.spring.libraryapi.service.ReservationService;
import io.github.spring.libraryapi.service.ReservationView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/reservations")
@RequiredArgsConstructor
@Tag(name = "Reservations")
@Slf4j
public class ReservationController extends GenericController {

    private final ReservationService service;
    private final ReservationMapper mapper;
    private final CurrentUserService userService;

    @PostMapping
    @PreAuthorize("hasRole('READER')")
    @Operation(summary = "Reserve", description = "Reserve a book. An available copy is held for pickup for three days, otherwise the reader joins the waiting queue.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Reservation created."),
            @ApiResponse(responseCode = "400", description = "Active reservation limit reached."),
            @ApiResponse(responseCode = "404", description = "Book not found."),
            @ApiResponse(responseCode = "409", description = "Reader already has an active reservation for this book."),
            @ApiResponse(responseCode = "422", description = "Validation error.")
    })
    public ResponseEntity<ReservationResponseDTO> reserve(@RequestBody @Valid ReservationRequestDTO request) {
        ReservationView view = service.reserve(request.bookId());
        log.info("Reader {} reserved book {} with status {}",
                userService.getCurrentUserName(), request.bookId(), view.reservation().getStatus());
        return ResponseEntity.created(generateHeaderLocation(view.reservation().getId()))
                .body(mapper.toResponseReservationDTO(view));
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('READER')")
    @Operation(summary = "My reservations", description = "List the reservations of the logged reader.")
    @ApiResponse(responseCode = "200", description = "Returns the reservations.")
    public ResponseEntity<List<ReservationResponseDTO>> findMine() {
        return ResponseEntity.ok(toResponseList(service.findMine()));
    }

    @PostMapping("{id}/cancel")
    @PreAuthorize("hasRole('READER')")
    @Operation(summary = "Cancel", description = "Cancel an own active reservation, releasing the copy to the next reader in the queue.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reservation cancelled."),
            @ApiResponse(responseCode = "400", description = "Reservation is not active."),
            @ApiResponse(responseCode = "404", description = "Reservation not found.")
    })
    public ResponseEntity<ReservationResponseDTO> cancel(@PathVariable UUID id) {
        ReservationView view = service.cancel(id);
        log.info("Reader {} cancelled reservation {}", userService.getCurrentUserName(), id);
        return ResponseEntity.ok(mapper.toResponseReservationDTO(view));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OPERATOR', 'MANAGER')")
    @Operation(summary = "List", description = "List reservations for the front desk, optionally filtered by status.")
    @ApiResponse(responseCode = "200", description = "Returns the reservations.")
    public ResponseEntity<List<ReservationResponseDTO>> findForStaff(
            @RequestParam(required = false) ReservationStatus status
    ) {
        return ResponseEntity.ok(toResponseList(service.findForStaff(status)));
    }

    private List<ReservationResponseDTO> toResponseList(List<ReservationView> views) {
        return views.stream().map(mapper::toResponseReservationDTO).toList();
    }
}
