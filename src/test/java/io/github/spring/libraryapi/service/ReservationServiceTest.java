package io.github.spring.libraryapi.service;

import io.github.spring.libraryapi.exceptions.DuplicateRecordException;
import io.github.spring.libraryapi.exceptions.OperationNotAllowedException;
import io.github.spring.libraryapi.exceptions.ResourceNotFoundException;
import io.github.spring.libraryapi.model.AuthUser;
import io.github.spring.libraryapi.model.Book;
import io.github.spring.libraryapi.model.BookCopy;
import io.github.spring.libraryapi.model.CopyStatus;
import io.github.spring.libraryapi.model.Reservation;
import io.github.spring.libraryapi.model.ReservationStatus;
import io.github.spring.libraryapi.repository.BookCopyRepository;
import io.github.spring.libraryapi.repository.BookRepository;
import io.github.spring.libraryapi.repository.ReservationRepository;
import io.github.spring.libraryapi.security.SecurityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ReservationServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 30, 14, 0);

    private ReservationRepository repository;
    private BookRepository bookRepository;
    private BookCopyRepository copyRepository;
    private SecurityService securityService;
    private ReservationService service;
    private Book book;
    private AuthUser reader;
    private BookCopy copy;

    @BeforeEach
    void setUp() {
        repository = mock(ReservationRepository.class);
        bookRepository = mock(BookRepository.class);
        copyRepository = mock(BookCopyRepository.class);
        securityService = mock(SecurityService.class);
        Clock clock = Clock.fixed(
                Instant.from(NOW.atZone(ZoneId.systemDefault())),
                ZoneId.systemDefault());
        service = new ReservationService(repository, bookRepository, copyRepository, securityService, clock);

        book = new Book();
        book.setId(UUID.randomUUID());
        book.setTitle("Clean Code");

        reader = new AuthUser();
        reader.setId(UUID.randomUUID());
        reader.setLogin("reader");

        copy = new BookCopy();
        copy.setId(UUID.randomUUID());
        copy.setCode("COPY-01");
        copy.setBook(book);
        copy.setStatus(CopyStatus.AVAILABLE);

        when(securityService.getUserLogged()).thenReturn(reader);
        when(bookRepository.findById(book.getId())).thenReturn(Optional.of(book));
        when(repository.findFirstWaitingForUpdate(book.getId(), ReservationStatus.WAITING))
                .thenReturn(Optional.empty());
        when(repository.save(any(Reservation.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(copyRepository.save(any(BookCopy.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void reserveWithAvailableCopyHoldsItForThreeDays() {
        when(copyRepository.findFirstAvailableForUpdate(book.getId(), CopyStatus.AVAILABLE))
                .thenReturn(Optional.of(copy));

        ReservationView view = service.reserve(book.getId());

        assertEquals(ReservationStatus.READY_FOR_PICKUP, view.reservation().getStatus());
        assertEquals(copy, view.reservation().getCopy());
        assertEquals(NOW.plusDays(3), view.reservation().getPickupDeadline());
        assertEquals(CopyStatus.RESERVED, copy.getStatus());
        assertNull(view.queuePosition());
    }

    @Test
    void reserveWithoutAvailableCopyJoinsWaitingQueue() {
        when(copyRepository.findFirstAvailableForUpdate(book.getId(), CopyStatus.AVAILABLE))
                .thenReturn(Optional.empty());
        when(repository.countByBookIdAndStatusAndCreatedAtBefore(
                eq(book.getId()), eq(ReservationStatus.WAITING), any(LocalDateTime.class)))
                .thenReturn(2L);

        ReservationView view = service.reserve(book.getId());

        assertEquals(ReservationStatus.WAITING, view.reservation().getStatus());
        assertNull(view.reservation().getCopy());
        assertNull(view.reservation().getPickupDeadline());
        assertEquals(3L, view.queuePosition());
    }

    @Test
    void reserveRejectsDuplicateActiveReservationForSameBook() {
        when(repository.existsByReaderIdAndBookIdAndStatusIn(
                eq(reader.getId()), eq(book.getId()), anyCollection()))
                .thenReturn(true);

        assertThrows(DuplicateRecordException.class, () -> service.reserve(book.getId()));
        verify(repository, never()).save(any());
    }

    @Test
    void reserveRejectsReaderAtActiveReservationLimit() {
        when(repository.countByReaderIdAndStatusIn(eq(reader.getId()), anyCollection()))
                .thenReturn(3L);

        assertThrows(OperationNotAllowedException.class, () -> service.reserve(book.getId()));
        verify(repository, never()).save(any());
    }

    @Test
    void reserveRejectsMissingBook() {
        UUID missingId = UUID.randomUUID();
        when(bookRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.reserve(missingId));
    }

    @Test
    void cancelReadyReservationPromotesNextInQueue() {
        Reservation ready = readyReservation(reader);
        Reservation waiting = waitingReservation(otherReader());
        when(repository.findByIdAndReaderIdForUpdate(ready.getId(), reader.getId()))
                .thenReturn(Optional.of(ready));
        when(repository.findFirstWaitingForUpdate(book.getId(), ReservationStatus.WAITING))
                .thenReturn(Optional.of(waiting));
        when(copyRepository.findByIdForUpdate(copy.getId())).thenReturn(Optional.of(copy));

        ReservationView view = service.cancel(ready.getId());

        assertEquals(ReservationStatus.CANCELLED, view.reservation().getStatus());
        assertNull(view.reservation().getCopy());
        assertEquals(ReservationStatus.READY_FOR_PICKUP, waiting.getStatus());
        assertEquals(copy, waiting.getCopy());
        assertEquals(NOW.plusDays(3), waiting.getPickupDeadline());
        assertEquals(CopyStatus.RESERVED, copy.getStatus());
    }

    @Test
    void cancelReadyReservationWithoutQueueReturnsCopyToShelf() {
        Reservation ready = readyReservation(reader);
        when(repository.findByIdAndReaderIdForUpdate(ready.getId(), reader.getId()))
                .thenReturn(Optional.of(ready));
        when(copyRepository.findByIdForUpdate(copy.getId())).thenReturn(Optional.of(copy));

        service.cancel(ready.getId());

        assertEquals(ReservationStatus.CANCELLED, ready.getStatus());
        assertEquals(CopyStatus.AVAILABLE, copy.getStatus());
    }

    @Test
    void cancelWaitingReservationDoesNotTouchAnyCopy() {
        Reservation waiting = waitingReservation(reader);
        when(repository.findByIdAndReaderIdForUpdate(waiting.getId(), reader.getId()))
                .thenReturn(Optional.of(waiting));

        service.cancel(waiting.getId());

        assertEquals(ReservationStatus.CANCELLED, waiting.getStatus());
        verify(copyRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void cancelReservationOfAnotherReaderIsNotFound() {
        UUID reservationId = UUID.randomUUID();
        when(repository.findByIdAndReaderIdForUpdate(reservationId, reader.getId()))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.cancel(reservationId));
    }

    @Test
    void expireOverduePromotesNextInQueue() {
        Reservation ready = readyReservation(otherReader());
        Reservation waiting = waitingReservation(reader);
        when(repository.findExpiredReadyForPickup(ReservationStatus.READY_FOR_PICKUP, NOW))
                .thenReturn(List.of(ready));
        when(repository.findFirstWaitingForUpdate(book.getId(), ReservationStatus.WAITING))
                .thenReturn(Optional.of(waiting));
        when(copyRepository.findByIdForUpdate(copy.getId())).thenReturn(Optional.of(copy));

        int expired = service.expireOverdue(NOW);

        assertEquals(1, expired);
        assertEquals(ReservationStatus.EXPIRED, ready.getStatus());
        assertNull(ready.getCopy());
        assertEquals(ReservationStatus.READY_FOR_PICKUP, waiting.getStatus());
        assertEquals(copy, waiting.getCopy());
        assertEquals(NOW.plusDays(3), waiting.getPickupDeadline());
    }

    @Test
    void expireOverdueWithoutQueueReturnsCopyToShelf() {
        Reservation ready = readyReservation(otherReader());
        when(repository.findExpiredReadyForPickup(ReservationStatus.READY_FOR_PICKUP, NOW))
                .thenReturn(List.of(ready));
        when(copyRepository.findByIdForUpdate(copy.getId())).thenReturn(Optional.of(copy));

        int expired = service.expireOverdue(NOW);

        assertEquals(1, expired);
        assertEquals(ReservationStatus.EXPIRED, ready.getStatus());
        assertEquals(CopyStatus.AVAILABLE, copy.getStatus());
    }

    private Reservation readyReservation(AuthUser owner) {
        copy.setStatus(CopyStatus.RESERVED);
        Reservation reservation = new Reservation();
        reservation.setId(UUID.randomUUID());
        reservation.setReader(owner);
        reservation.setBook(book);
        reservation.setCreatedAt(NOW.minusDays(1));
        reservation.setStatus(ReservationStatus.WAITING);
        reservation.markReadyForPickup(copy, NOW.minusHours(1));
        return reservation;
    }

    private Reservation waitingReservation(AuthUser owner) {
        Reservation reservation = new Reservation();
        reservation.setId(UUID.randomUUID());
        reservation.setReader(owner);
        reservation.setBook(book);
        reservation.setCreatedAt(NOW.minusHours(2));
        reservation.setStatus(ReservationStatus.WAITING);
        return reservation;
    }

    private AuthUser otherReader() {
        AuthUser other = new AuthUser();
        other.setId(UUID.randomUUID());
        other.setLogin("other");
        return other;
    }
}
