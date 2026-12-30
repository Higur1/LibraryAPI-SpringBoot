package io.github.spring.libraryapi.model;

import io.github.spring.libraryapi.exceptions.OperationNotAllowedException;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Table(name = "book_copy")
@Getter
@Setter
@ToString(exclude = {"book", "authUser"})
@EntityListeners(AuditingEntityListener.class)
@Entity
public class BookCopy {
    @Id
    @Column(name = "id")
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "code", nullable = false, unique = true, length = 50)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private CopyStatus status = CopyStatus.AVAILABLE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private AuthUser authUser;

    @CreatedDate
    @Column(name = "register_date")
    private LocalDateTime registerDate;

    @LastModifiedDate
    @Column(name = "update_date")
    private LocalDateTime updateDate;

    public void markOutOfCirculation() {
        if (status == CopyStatus.LOANED || status == CopyStatus.RESERVED) {
            throw new OperationNotAllowedException("A loaned or reserved copy cannot leave circulation");
        }
        status = CopyStatus.OUT_OF_CIRCULATION;
    }

    public void returnToCirculation() {
        if (status == CopyStatus.LOANED || status == CopyStatus.RESERVED) {
            throw new OperationNotAllowedException("A loaned or reserved copy cannot return to circulation manually");
        }
        status = CopyStatus.AVAILABLE;
    }

    public boolean canBeDeleted() {
        return status == CopyStatus.AVAILABLE;
    }
}
