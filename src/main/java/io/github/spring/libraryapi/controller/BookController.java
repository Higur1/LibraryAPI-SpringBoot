package io.github.spring.libraryapi.controller;

import io.github.spring.libraryapi.dto.bookDTO.BookRequestDTO;
import io.github.spring.libraryapi.dto.bookDTO.BookResponseDTO;
import io.github.spring.libraryapi.mappers.BookMapper;
import io.github.spring.libraryapi.model.Book;
import io.github.spring.libraryapi.model.Genre;
import io.github.spring.libraryapi.security.CurrentUserService;
import io.github.spring.libraryapi.service.BookAvailability;
import io.github.spring.libraryapi.service.BookCopyService;
import io.github.spring.libraryapi.service.BookService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/books")
@RequiredArgsConstructor
@Tag(name = "Books")
@Slf4j
public class BookController extends GenericController {
    private final BookService service;
    private final BookCopyService bookCopyService;
    private final BookMapper mapper;
    private final CurrentUserService userService;

    @PostMapping
    @PreAuthorize("hasAnyRole('OPERATOR', 'MANAGER')")
    @Operation(summary = "Save", description = "Register new book.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Register successfully."),
            @ApiResponse(responseCode = "404", description = "Author not found."),
            @ApiResponse(responseCode = "409", description = "Book already registered."),
            @ApiResponse(responseCode = "422", description = "Validation error.")
    })
    public ResponseEntity<Void> save(@RequestBody @Valid BookRequestDTO bookRequestDTO) {

        Book book = mapper.toEntity(bookRequestDTO);
        log.info("Registering new book: {} isbn: {} by: {}", bookRequestDTO.title(), bookRequestDTO.isbn(), userService.getCurrentUserName());
        service.save(book, bookRequestDTO.authorId());

        return ResponseEntity.created(generateHeaderLocation(book.getId())).build();
    }

    @GetMapping("{id}")
    @PreAuthorize("hasAnyRole('READER', 'OPERATOR', 'MANAGER')")
    @Operation(summary = "Find", description = "Find the book by id.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Returns the found book."),
            @ApiResponse(responseCode = "404", description = "Book not found.")
    })
    public ResponseEntity<BookResponseDTO> find(@PathVariable("id") @Valid UUID id) {
        return service.findByUUID(id).map(book -> {
            BookAvailability availability = bookCopyService.availabilityForBook(book.getId());
            BookResponseDTO responseBookDTO = mapper.toResponseBookDTO(
                    book, availability.totalCopies(), availability.availableCopies());
            return ResponseEntity.ok(responseBookDTO);
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('READER', 'OPERATOR', 'MANAGER')")
    @Operation(summary = "Search", description = "Search books by parameters.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Returns the found books."),
    })
    public ResponseEntity<Page<BookResponseDTO>> search(
            @RequestParam(value = "isbn", required = false)
            String isbn,
            @RequestParam(value = "title", required = false)
            String title,
            @RequestParam(value = "genre", required = false)
            Genre genre,
            @RequestParam(value = "authorName", required = false)
            String nameAuthor,
            @RequestParam(value = "releaseDate", required = false)
            Integer releaseDate,
            @RequestParam(value = "page", defaultValue = "0")
            Integer page,
            @RequestParam(value = "pageSize", defaultValue = "10")
            Integer pageSize
    ) {
        Page<Book> pageResult = service.search(isbn, title, nameAuthor, genre, releaseDate, page, pageSize);
        List<UUID> bookIds = pageResult.getContent().stream().map(Book::getId).toList();
        Map<UUID, BookAvailability> availabilityByBook = bookCopyService.availabilityByBookIds(bookIds);
        Page<BookResponseDTO> mapPageResponseBookDTO = pageResult.map(book -> {
            BookAvailability availability = availabilityByBook.getOrDefault(book.getId(), BookAvailability.empty());
            return mapper.toResponseBookDTO(book, availability.totalCopies(), availability.availableCopies());
        });

        return ResponseEntity.ok(mapPageResponseBookDTO);
    }


    @PutMapping("{id}")
    @PreAuthorize("hasAnyRole('OPERATOR', 'MANAGER')")
    @Operation(summary = "Update", description = "Update existing book.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Update successfully."),
            @ApiResponse(responseCode = "404", description = "Book not found."),
            @ApiResponse(responseCode = "409", description = "Book already exists."),

    })
    public ResponseEntity<?> update(@PathVariable("id") UUID id, @RequestBody @Valid BookRequestDTO bookRequestDTO) {
        log.info("Updating book id: {} title: {} isbn: {} by: {}", id, bookRequestDTO.title(), bookRequestDTO.isbn(), userService.getCurrentUserName());
        return service.findByUUID(id).map(book -> {
            Book entityAux = mapper.toEntity(bookRequestDTO);
            book.setReleaseDate(entityAux.getReleaseDate());
            book.setIsbn(entityAux.getIsbn());
            book.setPrice(entityAux.getPrice());
            book.setGenre(entityAux.getGenre());
            book.setTitle(entityAux.getTitle());

            service.update(book, bookRequestDTO.authorId());

            return ResponseEntity.noContent().build();
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }

    @DeleteMapping("{id}")
    @PreAuthorize("hasAnyRole('OPERATOR', 'MANAGER')")
    @Operation(summary = "Delete", description = "Deletes an existing book.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Delete successfully."),
            @ApiResponse(responseCode = "400", description = "Book has copies."),
            @ApiResponse(responseCode = "404", description = "Book not found.")
    })
    public ResponseEntity<?> delete(@PathVariable("id") UUID id) {


        return service.findByUUID(id).map(book -> {
            log.info("Deleting book id: {} title: {} isbn: {} by: {}", book.getId(), book.getTitle(), book.getIsbn(), userService.getCurrentUserName());
            service.delete(book);
            return ResponseEntity.noContent().build();
        }).orElseGet(() -> ResponseEntity.notFound().build());
    }
}

