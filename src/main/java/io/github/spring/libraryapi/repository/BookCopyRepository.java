package io.github.spring.libraryapi.repository;

import io.github.spring.libraryapi.model.BookCopy;
import io.github.spring.libraryapi.model.CopyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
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
