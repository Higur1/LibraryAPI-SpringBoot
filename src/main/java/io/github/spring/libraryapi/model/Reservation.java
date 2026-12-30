package io.github.spring.libraryapi.model;

import io.github.spring.libraryapi.exceptions.OperationNotAllowedException;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Table(name = "reservation")
@Getter
@Setter
@ToString(exclude = {"reader", "book", "copy"})
@EntityListeners(AuditingEntityListener.class)
@Entity
public class Reservation {
    @Id
    @Column(name = "id")
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reader_id", nullable = false)
    private AuthUser reader;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "copy_id")
    private BookCopy copy;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ReservationStatus status = ReservationStatus.WAITING;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "pickup_deadline")
    private LocalDateTime pickupDeadline;

    @LastModifiedDate
    @Column(name = "update_date")
    private LocalDateTime updateDate;

    public boolean isActive() {
        return status.isActive();
    }

    public void markReadyForPickup(BookCopy copy, LocalDateTime pickupDeadline) {
        if (status != ReservationStatus.WAITING) {
            throw new OperationNotAllowedException("Only a waiting reservation can be ready for pickup");
        }
        this.copy = copy;
        this.pickupDeadline = pickupDeadline;
        this.status = ReservationStatus.READY_FOR_PICKUP;
    }

    public void cancel() {
        if (!isActive()) {
            throw new OperationNotAllowedException("Only an active reservation can be cancelled");
        }
        status = ReservationStatus.CANCELLED;
        copy = null;
        pickupDeadline = null;
    }

    public void expire() {
        if (status != ReservationStatus.READY_FOR_PICKUP) {
            throw new OperationNotAllowedException("Only a reservation ready for pickup can expire");
        }
        status = ReservationStatus.EXPIRED;
        copy = null;
        pickupDeadline = null;
    }

    public void fulfill() {
        if (status != ReservationStatus.READY_FOR_PICKUP) {
            throw new OperationNotAllowedException("Only a reservation ready for pickup can be fulfilled");
        }
        status = ReservationStatus.FULFILLED;
        pickupDeadline = null;
    }
}
