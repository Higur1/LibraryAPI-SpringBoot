package io.github.spring.libraryapi.repository;

import io.github.spring.libraryapi.model.BookCopy;
import io.github.spring.libraryapi.model.CopyStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookCopyRepository extends JpaRepository<BookCopy, UUID> {

    boolean existsByCode(String code);

    boolean existsByBookId(UUID bookId);

    List<BookCopy> findByBookIdOrderByCodeAsc(UUID bookId);

    Optional<BookCopy> findByIdAndBookId(UUID id, UUID bookId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT copy FROM BookCopy copy
            WHERE copy.book.id = :bookId AND copy.status = :status
            ORDER BY copy.code ASC
            LIMIT 1
            """)
    Optional<BookCopy> findFirstAvailableForUpdate(
            @Param("bookId") UUID bookId,
            @Param("status") CopyStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT copy FROM BookCopy copy WHERE copy.id = :id")
    Optional<BookCopy> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            SELECT copy.book.id AS bookId,
                   COUNT(copy) AS totalCopies,
                   SUM(CASE WHEN copy.status = :availableStatus THEN 1 ELSE 0 END) AS availableCopies
            FROM BookCopy copy
            WHERE copy.book.id IN :bookIds
            GROUP BY copy.book.id
            """)
    List<BookCopyAvailability> countAvailabilityByBookIds(
            @Param("bookIds") Collection<UUID> bookIds,
            @Param("availableStatus") CopyStatus availableStatus
    );
}
