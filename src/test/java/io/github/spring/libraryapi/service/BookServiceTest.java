package io.github.spring.libraryapi.service;

import io.github.spring.libraryapi.exceptions.OperationNotAllowedException;
import io.github.spring.libraryapi.exceptions.ResourceNotFoundException;
import io.github.spring.libraryapi.model.Author;
import io.github.spring.libraryapi.model.Book;
import io.github.spring.libraryapi.repository.AuthorRepository;
import io.github.spring.libraryapi.repository.BookCopyRepository;
import io.github.spring.libraryapi.repository.BookRepository;
import io.github.spring.libraryapi.repository.ReservationRepository;
import io.github.spring.libraryapi.security.SecurityService;
import io.github.spring.libraryapi.validator.BookValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class BookServiceTest {

    private BookRepository repository;
    private AuthorRepository authorRepository;
    private BookCopyRepository bookCopyRepository;
    private ReservationRepository reservationRepository;
    private BookService service;
    private Book book;
    private Author author;

    @BeforeEach
    void setUp() {
        repository = mock(BookRepository.class);
        authorRepository = mock(AuthorRepository.class);
        bookCopyRepository = mock(BookCopyRepository.class);
        reservationRepository = mock(ReservationRepository.class);
        service = new BookService(
                repository,
                authorRepository,
                bookCopyRepository,
                reservationRepository,
                mock(BookValidator.class),
                mock(SecurityService.class)
        );

        book = new Book();
        book.setId(UUID.randomUUID());
        author = new Author();
        author.setId(UUID.randomUUID());
    }

    @Test
    void saveRejectsMissingAuthorInsteadOfSavingOrphanBook() {
        when(authorRepository.findById(author.getId())).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.save(book, author.getId()));
        verify(repository, never()).save(any());
    }

    @Test
    void saveLinksExistingAuthor() {
        when(authorRepository.findById(author.getId())).thenReturn(Optional.of(author));

        service.save(book, author.getId());

        assertEquals(author, book.getAuthor());
        verify(repository).save(book);
    }

    @Test
    void updateRejectsMissingAuthor() {
        when(authorRepository.findById(author.getId())).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.update(book, author.getId()));
        verify(repository, never()).save(any());
    }

    @Test
    void deleteRejectsBookWithCopies() {
        when(bookCopyRepository.existsByBookId(book.getId())).thenReturn(true);

        assertThrows(OperationNotAllowedException.class, () -> service.delete(book));
        verify(repository, never()).delete(any(Book.class));
    }

    @Test
    void deleteBookWithoutCopies() {
        when(bookCopyRepository.existsByBookId(book.getId())).thenReturn(false);

        service.delete(book);

        verify(repository).delete(book);
    }

    @Test
    void deleteRejectsBookWithActiveReservations() {
        when(bookCopyRepository.existsByBookId(book.getId())).thenReturn(false);
        when(reservationRepository.existsByBookIdAndStatusIn(eq(book.getId()), anyCollection()))
                .thenReturn(true);

        assertThrows(OperationNotAllowedException.class, () -> service.delete(book));
        verify(repository, never()).delete(any(Book.class));
    }
}
