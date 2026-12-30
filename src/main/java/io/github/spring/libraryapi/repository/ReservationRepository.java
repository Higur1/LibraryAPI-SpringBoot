package io.github.spring.libraryapi.repository;

import io.github.spring.libraryapi.model.Reservation;
import io.github.spring.libraryapi.model.ReservationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    boolean existsByReaderIdAndBookIdAndStatusIn(UUID readerId, UUID bookId, Collection<ReservationStatus> statuses);

    long countByReaderIdAndStatusIn(UUID readerId, Collection<ReservationStatus> statuses);

    boolean existsByBookIdAndStatusIn(UUID bookId, Collection<ReservationStatus> statuses);

    List<Reservation> findByReaderIdOrderByCreatedAtDesc(UUID readerId);

    Optional<Reservation> findByIdAndReaderId(UUID id, UUID readerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT reservation FROM Reservation reservation
            WHERE reservation.id = :id AND reservation.reader.id = :readerId
            """)
    Optional<Reservation> findByIdAndReaderIdForUpdate(@Param("id") UUID id, @Param("readerId") UUID readerId);

    List<Reservation> findAllByOrderByCreatedAtAsc();

    List<Reservation> findByStatusOrderByCreatedAtAsc(ReservationStatus status);

    long countByBookIdAndStatusAndCreatedAtBefore(UUID bookId, ReservationStatus status, LocalDateTime createdAt);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT reservation FROM Reservation reservation
            WHERE reservation.book.id = :bookId AND reservation.status = :status
            ORDER BY reservation.createdAt ASC, reservation.id ASC
            LIMIT 1
            """)
    Optional<Reservation> findFirstWaitingForUpdate(
            @Param("bookId") UUID bookId,
            @Param("status") ReservationStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT reservation FROM Reservation reservation
            WHERE reservation.status = :status AND reservation.pickupDeadline < :now
            ORDER BY reservation.pickupDeadline ASC
            """)
    List<Reservation> findExpiredReadyForPickup(
            @Param("status") ReservationStatus status,
            @Param("now") LocalDateTime now
    );
}
