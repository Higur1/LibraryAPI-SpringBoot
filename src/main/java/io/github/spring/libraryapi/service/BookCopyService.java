package io.github.spring.libraryapi.service;

import io.github.spring.libraryapi.exceptions.DuplicateRecordException;
import io.github.spring.libraryapi.exceptions.OperationNotAllowedException;
import io.github.spring.libraryapi.exceptions.ResourceNotFoundException;
import io.github.spring.libraryapi.model.Book;
import io.github.spring.libraryapi.model.BookCopy;
import io.github.spring.libraryapi.model.CopyStatus;
import io.github.spring.libraryapi.repository.BookCopyRepository;
import io.github.spring.libraryapi.repository.BookRepository;
import io.github.spring.libraryapi.security.SecurityService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookCopyService {

    private final BookCopyRepository repository;
    private final BookRepository bookRepository;
    private final SecurityService securityService;

    @Transactional
    public BookCopy create(UUID bookId, String requestedCode) {
        Book book = findBook(bookId);
        String code = normalizeCode(requestedCode);

        if (repository.existsByCode(code)) {
            throw new DuplicateRecordException("Duplicate record: copy code '" + code + "' is already registered.");
        }

        BookCopy copy = new BookCopy();
        copy.setBook(book);
        copy.setCode(code);
        copy.setStatus(CopyStatus.AVAILABLE);
        copy.setAuthUser(securityService.getUserLogged());

        try {
            return repository.saveAndFlush(copy);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateRecordException("Duplicate record: copy code '" + code + "' is already registered.");
        }
    }

    @Transactional(readOnly = true)
    public List<BookCopy> findByBook(UUID bookId) {
        findBook(bookId);
        return repository.findByBookIdOrderByCodeAsc(bookId);
    }

    @Transactional
    public BookCopy markOutOfCirculation(UUID bookId, UUID copyId) {
        BookCopy copy = findCopy(bookId, copyId);
        copy.markOutOfCirculation();
        return repository.save(copy);
    }

    @Transactional
    public BookCopy returnToCirculation(UUID bookId, UUID copyId) {
        BookCopy copy = findCopy(bookId, copyId);
        copy.returnToCirculation();
        return repository.save(copy);
    }

    @Transactional
    public void delete(UUID bookId, UUID copyId) {
        BookCopy copy = findCopy(bookId, copyId);
        if (!copy.canBeDeleted()) {
            throw new OperationNotAllowedException("Only an available copy can be deleted");
        }
        repository.delete(copy);
    }

    @Transactional(readOnly = true)
    public Map<UUID, BookAvailability> availabilityByBookIds(Collection<UUID> bookIds) {
        if (bookIds == null || bookIds.isEmpty()) {
            return Map.of();
        }
        return repository.countAvailabilityByBookIds(bookIds, CopyStatus.AVAILABLE)
                .stream()
                .collect(Collectors.toMap(
                        availability -> availability.getBookId(),
                        availability -> new BookAvailability(
                                availability.getTotalCopies(),
                                availability.getAvailableCopies()
                        )
                ));
    }

    @Transactional(readOnly = true)
    public BookAvailability availabilityForBook(UUID bookId) {
        return availabilityByBookIds(List.of(bookId))
                .getOrDefault(bookId, BookAvailability.empty());
    }

    private Book findBook(UUID bookId) {
        return bookRepository.findById(bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book not found"));
    }

    private BookCopy findCopy(UUID bookId, UUID copyId) {
        return repository.findByIdAndBookId(copyId, bookId)
                .orElseThrow(() -> new ResourceNotFoundException("Book copy not found"));
    }

    private String normalizeCode(String requestedCode) {
        if (requestedCode == null || requestedCode.isBlank()) {
            return generateCode();
        }
        return requestedCode.trim().toUpperCase();
    }

    private String generateCode() {
        String code;
        do {
            code = "COPY-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        } while (repository.existsByCode(code));
        return code;
    }
}
