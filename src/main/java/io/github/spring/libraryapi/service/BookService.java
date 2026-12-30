package io.github.spring.libraryapi.service;

import io.github.spring.libraryapi.exceptions.OperationNotAllowedException;
import io.github.spring.libraryapi.exceptions.ResourceNotFoundException;
import io.github.spring.libraryapi.model.Author;
import io.github.spring.libraryapi.model.Book;
import io.github.spring.libraryapi.model.Genre;
import io.github.spring.libraryapi.model.ReservationStatus;
import io.github.spring.libraryapi.repository.AuthorRepository;
import io.github.spring.libraryapi.repository.BookCopyRepository;
import io.github.spring.libraryapi.repository.BookRepository;
import io.github.spring.libraryapi.repository.ReservationRepository;
import io.github.spring.libraryapi.security.SecurityService;
import io.github.spring.libraryapi.validator.BookValidator;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

import static io.github.spring.libraryapi.specs.BookSpecification.*;

@Service
@RequiredArgsConstructor
public class BookService {
    private final BookRepository repository;
    private final AuthorRepository authorRepository;
    private final BookCopyRepository bookCopyRepository;
    private final ReservationRepository reservationRepository;
    private final BookValidator validator;
    private final SecurityService securityService;

    public void save(Book book, UUID authorId) {
        book.setAuthor(findAuthor(authorId));
        validator.validate(book);

        book.setAuthUser(securityService.getUserLogged());

        repository.save(book);
    }

    public Optional<Book> findByUUID(UUID id) {
        return repository.findById(id);
    }

    public void delete(Book book) {
        if (bookCopyRepository.existsByBookId(book.getId())) {
            throw new OperationNotAllowedException("Is not allowed to delete a book that has copies");
        }
        if (reservationRepository.existsByBookIdAndStatusIn(book.getId(), ReservationStatus.activeStatuses())) {
            throw new OperationNotAllowedException("Is not allowed to delete a book that has active reservations");
        }
        repository.delete(book);
    }

    public Page<Book> search(
            String isbn,
            String title,
            String authorName,
            Genre genre,
            Integer releaseDate,
            Integer page,
            Integer pageSize
    ) {
        Specification<Book> specification = Specification
                .where((root, query, criteriaBuilder)
                        -> criteriaBuilder.conjunction());
        if (isbn != null) {
            specification = specification.and(isbnEqual(isbn));
        }
        if (title != null) {
            specification = specification.and(titleLike(title));
        }
        if (genre != null) {
            specification = specification.and(genreEqual(genre));
        }
        if (releaseDate != null) {
            specification = specification.and(releaseDateEqual(releaseDate));
        }
        if (authorName != null) {
            specification = specification.and(authorNameLike(authorName));
        }

        Pageable pageable = PageRequest.of(page, pageSize);

        return repository.findAll(specification, pageable);
    }

    public void update(Book book, UUID authorId) {
        if (book.getId() == null) {
            throw new IllegalArgumentException("To update, the book must already be registered.");
        }
        book.setAuthor(findAuthor(authorId));
        validator.validate(book);
        repository.save(book);
    }

    private Author findAuthor(UUID authorId) {
        return authorRepository.findById(authorId)
                .orElseThrow(() -> new ResourceNotFoundException("Author not found"));
    }
}
