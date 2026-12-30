package io.github.spring.libraryapi.service;

import io.github.spring.libraryapi.exceptions.DuplicateRecordException;
import io.github.spring.libraryapi.exceptions.OperationNotAllowedException;
import io.github.spring.libraryapi.exceptions.ResourceNotFoundException;
import io.github.spring.libraryapi.model.AuthUser;
import io.github.spring.libraryapi.model.Book;
import io.github.spring.libraryapi.model.BookCopy;
import io.github.spring.libraryapi.model.CopyStatus;
import io.github.spring.libraryapi.repository.BookCopyAvailability;
import io.github.spring.libraryapi.repository.BookCopyRepository;
import io.github.spring.libraryapi.repository.BookRepository;
import io.github.spring.libraryapi.security.SecurityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class BookCopyServiceTest {

    private BookCopyRepository repository;
    private BookRepository bookRepository;
    private SecurityService securityService;
    private BookCopyService service;
    private Book book;
    private AuthUser operator;

    @BeforeEach
    void setUp() {
        repository = mock(BookCopyRepository.class);
        bookRepository = mock(BookRepository.class);
        securityService = mock(SecurityService.class);
        service = new BookCopyService(repository, bookRepository, securityService);

        book = new Book();
        book.setId(UUID.randomUUID());
        operator = new AuthUser();
        operator.setLogin("operator");

        when(bookRepository.findById(book.getId())).thenReturn(Optional.of(book));
        when(securityService.getUserLogged()).thenReturn(operator);
        when(repository.saveAndFlush(any(BookCopy.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(repository.save(any(BookCopy.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createGeneratesCodeAndStartsAvailable() {
        BookCopy copy = service.create(book.getId(), null);

        assertTrue(copy.getCode().startsWith("COPY-"));
        assertEquals(CopyStatus.AVAILABLE, copy.getStatus());
        assertEquals(book, copy.getBook());
        assertEquals(operator, copy.getAuthUser());
    }

    @Test
    void createNormalizesInformedCode() {
        BookCopy copy = service.create(book.getId(), " shelf-01 ");

        assertEquals("SHELF-01", copy.getCode());
    }

    @Test
    void createRejectsDuplicateCode() {
        when(repository.existsByCode("SHELF-01")).thenReturn(true);

        assertThrows(DuplicateRecordException.class, () -> service.create(book.getId(), "shelf-01"));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createRejectsMissingBook() {
        UUID missingBookId = UUID.randomUUID();
        when(bookRepository.findById(missingBookId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.create(missingBookId, "SHELF-01"));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void findByBookRejectsMissingBook() {
        UUID missingBookId = UUID.randomUUID();
        when(bookRepository.findById(missingBookId)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.findByBook(missingBookId));
    }

    @Test
    void copyLeavesAndReturnsToCirculation() {
        BookCopy copy = copyWithStatus(CopyStatus.AVAILABLE);
        when(repository.findByIdAndBookId(copy.getId(), book.getId())).thenReturn(Optional.of(copy));

        service.markOutOfCirculation(book.getId(), copy.getId());
        assertEquals(CopyStatus.OUT_OF_CIRCULATION, copy.getStatus());

        service.returnToCirculation(book.getId(), copy.getId());
        assertEquals(CopyStatus.AVAILABLE, copy.getStatus());
    }

    @Test
    void loanedCopyCannotLeaveCirculationOrBeDeleted() {
        BookCopy copy = copyWithStatus(CopyStatus.LOANED);
        when(repository.findByIdAndBookId(copy.getId(), book.getId())).thenReturn(Optional.of(copy));

        assertThrows(OperationNotAllowedException.class,
                () -> service.markOutOfCirculation(book.getId(), copy.getId()));
        assertThrows(OperationNotAllowedException.class,
                () -> service.delete(book.getId(), copy.getId()));
        verify(repository, never()).delete(any());
    }

    @Test
    void availableCopyCanBeDeleted() {
        BookCopy copy = copyWithStatus(CopyStatus.AVAILABLE);
        when(repository.findByIdAndBookId(copy.getId(), book.getId())).thenReturn(Optional.of(copy));

        service.delete(book.getId(), copy.getId());

        verify(repository).delete(copy);
    }

    @Test
    void copyFromAnotherBookIsNotFound() {
        UUID copyId = UUID.randomUUID();
        when(repository.findByIdAndBookId(copyId, book.getId())).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> service.markOutOfCirculation(book.getId(), copyId));
    }

    @Test
    void availabilityComesFromAggregatedCounts() {
        BookCopyAvailability availability = mock(BookCopyAvailability.class);
        when(availability.getBookId()).thenReturn(book.getId());
        when(availability.getTotalCopies()).thenReturn(4L);
        when(availability.getAvailableCopies()).thenReturn(2L);
        when(repository.countAvailabilityByBookIds(anyCollection(), eq(CopyStatus.AVAILABLE)))
                .thenReturn(List.of(availability));

        Map<UUID, BookAvailability> result = service.availabilityByBookIds(List.of(book.getId()));

        assertEquals(new BookAvailability(4, 2), result.get(book.getId()));
    }

    @Test
    void availabilityForBookWithoutCopiesIsZero() {
        when(repository.countAvailabilityByBookIds(anyCollection(), eq(CopyStatus.AVAILABLE)))
                .thenReturn(List.of());

        assertEquals(BookAvailability.empty(), service.availabilityForBook(book.getId()));
    }

    private BookCopy copyWithStatus(CopyStatus status) {
        BookCopy copy = new BookCopy();
        copy.setId(UUID.randomUUID());
        copy.setCode("SHELF-01");
        copy.setBook(book);
        copy.setStatus(status);
        return copy;
    }
}
