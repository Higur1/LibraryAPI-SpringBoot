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
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReservationService {

    static final int MAX_ACTIVE_RESERVATIONS = 3;
    static final int PICKUP_WINDOW_DAYS = 3;

    private final ReservationRepository repository;
    private final BookRepository bookRepository;
    private final BookCopyRepository copyRepository;
    private final SecurityService securityService;
    private final Clock clock;

    @Transactional
    public ReservationView reserve(UUID bookId) {
        AuthUser reader = currentReader();
        Book book = bookRepository.findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found"));

        if (repository.existsByReaderIdAndBookIdAndStatusIn(
                reader.getId(), bookId, ReservationStatus.activeStatuses())) {
            throw new DuplicateRecordException("Duplicate record: reader already has an active reservation for this book.");
        }
        if (repository.countByReaderIdAndStatusIn(reader.getId(), ReservationStatus.activeStatuses())
                >= MAX_ACTIVE_RESERVATIONS) {
            throw new OperationNotAllowedException(
                    "Reader already has " + MAX_ACTIVE_RESERVATIONS + " active reservations");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        promoteWaitingQueue(bookId, now);

        Reservation reservation = new Reservation();
        reservation.setReader(reader);
        reservation.setBook(book);
        reservation.setCreatedAt(now);
        reservation.setStatus(ReservationStatus.WAITING);

        copyRepository.findFirstAvailableForUpdate(bookId, CopyStatus.AVAILABLE)
                .ifPresent(copy -> {
                    copy.reserve();
                    copyRepository.save(copy);
                    reservation.markReadyForPickup(copy, now.plusDays(PICKUP_WINDOW_DAYS));
                });

        return view(repository.save(reservation));
    }

    @Transactional(readOnly = true)
    public List<ReservationView> findMine() {
        AuthUser reader = currentReader();
        return repository.findByReaderIdOrderByCreatedAtDesc(reader.getId())
                .stream()
                .map(this::view)
                .toList();
    }

    @Transactional
    public ReservationView cancel(UUID reservationId) {
        AuthUser reader = currentReader();
        Reservation reservation = repository.findByIdAndReaderIdForUpdate(reservationId, reader.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        BookCopy copy = reservation.getCopy();
        UUID bookId = reservation.getBook().getId();
        reservation.cancel();
        repository.save(reservation);
        if (copy != null) {
            releaseCopy(copy, bookId, LocalDateTime.now(clock));
        }
        return view(reservation);
    }

    @Transactional(readOnly = true)
    public List<ReservationView> findForStaff(ReservationStatus status) {
        List<Reservation> reservations = status == null
                ? repository.findAllByOrderByCreatedAtAsc()
                : repository.findByStatusOrderByCreatedAtAsc(status);
        return reservations.stream().map(this::view).toList();
    }

    @Transactional
    public int expireOverdue() {
        return expireOverdue(LocalDateTime.now(clock));
    }

    @Transactional
    public int expireOverdue(LocalDateTime now) {
        List<Reservation> expired = repository.findExpiredReadyForPickup(
                ReservationStatus.READY_FOR_PICKUP, now);
        for (Reservation reservation : expired) {
            BookCopy copy = reservation.getCopy();
            UUID bookId = reservation.getBook().getId();
            reservation.expire();
            repository.save(reservation);
            if (copy != null) {
                releaseCopy(copy, bookId, now);
            }
        }
        return expired.size();
    }

    private void promoteWaitingQueue(UUID bookId, LocalDateTime now) {
        while (true) {
            var waiting = repository.findFirstWaitingForUpdate(bookId, ReservationStatus.WAITING);
            if (waiting.isEmpty()) {
                return;
            }
            var available = copyRepository.findFirstAvailableForUpdate(bookId, CopyStatus.AVAILABLE);
            if (available.isEmpty()) {
                return;
            }
            BookCopy copy = available.get();
            copy.reserve();
            copyRepository.save(copy);
            Reservation next = waiting.get();
            next.markReadyForPickup(copy, now.plusDays(PICKUP_WINDOW_DAYS));
            repository.save(next);
        }
    }

    private void releaseCopy(BookCopy copy, UUID bookId, LocalDateTime now) {
        var waiting = repository.findFirstWaitingForUpdate(bookId, ReservationStatus.WAITING);
        BookCopy lockedCopy = copyRepository.findByIdForUpdate(copy.getId()).orElse(copy);
        if (waiting.isPresent()) {
            Reservation next = waiting.get();
            next.markReadyForPickup(lockedCopy, now.plusDays(PICKUP_WINDOW_DAYS));
            repository.save(next);
        } else {
            lockedCopy.release();
            copyRepository.save(lockedCopy);
        }
    }

    private ReservationView view(Reservation reservation) {
        Long queuePosition = null;
        if (reservation.getStatus() == ReservationStatus.WAITING) {
            queuePosition = repository.countByBookIdAndStatusAndCreatedAtBefore(
                    reservation.getBook().getId(),
                    ReservationStatus.WAITING,
                    reservation.getCreatedAt()) + 1;
        }
        return new ReservationView(reservation, queuePosition);
    }

    private AuthUser currentReader() {
        AuthUser reader = securityService.getUserLogged();
        if (reader == null || reader.getId() == null) {
            throw new AccessDeniedException("Access Denied");
        }
        return reader;
    }
}
