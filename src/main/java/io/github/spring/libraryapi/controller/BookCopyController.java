package io.github.spring.libraryapi.controller;

import io.github.spring.libraryapi.dto.bookCopyDTO.BookCopyRequestDTO;
import io.github.spring.libraryapi.dto.bookCopyDTO.BookCopyResponseDTO;
import io.github.spring.libraryapi.mappers.BookCopyMapper;
import io.github.spring.libraryapi.model.BookCopy;
import io.github.spring.libraryapi.security.CurrentUserService;
import io.github.spring.libraryapi.service.BookCopyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/books/{bookId}/copies")
@RequiredArgsConstructor
@Tag(name = "Book copies")
@Slf4j
public class BookCopyController extends GenericController {

    private final BookCopyService service;
    private final BookCopyMapper mapper;
    private final CurrentUserService userService;

    @PostMapping
    @PreAuthorize("hasAnyRole('OPERATOR', 'MANAGER')")
    @Operation(summary = "Save", description = "Register a physical copy of a book. The code is generated when omitted.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Register successfully."),
            @ApiResponse(responseCode = "404", description = "Book not found."),
            @ApiResponse(responseCode = "409", description = "Copy code already registered."),
            @ApiResponse(responseCode = "422", description = "Validation error.")
    })
    public ResponseEntity<BookCopyResponseDTO> save(
            @PathVariable UUID bookId,
            @RequestBody(required = false) @Valid BookCopyRequestDTO request
    ) {
        String code = request == null ? null : request.code();
        BookCopy copy = service.create(bookId, code);
        log.info("Registering copy {} for book {} by: {}", copy.getCode(), bookId, userService.getCurrentUserName());
        return ResponseEntity.created(generateHeaderLocation(copy.getId()))
                .body(mapper.toResponseBookCopyDTO(copy));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('OPERATOR', 'MANAGER')")
    @Operation(summary = "List", description = "List physical copies of a book.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Returns the copies."),
            @ApiResponse(responseCode = "404", description = "Book not found.")
    })
    public ResponseEntity<List<BookCopyResponseDTO>> findByBook(@PathVariable UUID bookId) {
        List<BookCopyResponseDTO> copies = service.findByBook(bookId)
                .stream()
                .map(mapper::toResponseBookCopyDTO)
                .toList();
        return ResponseEntity.ok(copies);
    }

    @PatchMapping("{copyId}/out-of-circulation")
    @PreAuthorize("hasAnyRole('OPERATOR', 'MANAGER')")
    @Operation(summary = "Out of circulation", description = "Remove a copy from circulation.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Copy updated."),
            @ApiResponse(responseCode = "400", description = "Copy cannot leave circulation."),
            @ApiResponse(responseCode = "404", description = "Book copy not found.")
    })
    public ResponseEntity<BookCopyResponseDTO> markOutOfCirculation(
            @PathVariable UUID bookId,
            @PathVariable UUID copyId
    ) {
        BookCopy copy = service.markOutOfCirculation(bookId, copyId);
        log.info("Copy {} of book {} marked out of circulation by: {}", copy.getCode(), bookId, userService.getCurrentUserName());
        return ResponseEntity.ok(mapper.toResponseBookCopyDTO(copy));
    }

    @PatchMapping("{copyId}/return-to-circulation")
    @PreAuthorize("hasAnyRole('OPERATOR', 'MANAGER')")
    @Operation(summary = "Return to circulation", description = "Return a copy to circulation.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Copy updated."),
            @ApiResponse(responseCode = "400", description = "Copy cannot return to circulation manually."),
            @ApiResponse(responseCode = "404", description = "Book copy not found.")
    })
    public ResponseEntity<BookCopyResponseDTO> returnToCirculation(
            @PathVariable UUID bookId,
            @PathVariable UUID copyId
    ) {
        BookCopy copy = service.returnToCirculation(bookId, copyId);
        log.info("Copy {} of book {} returned to circulation by: {}", copy.getCode(), bookId, userService.getCurrentUserName());
        return ResponseEntity.ok(mapper.toResponseBookCopyDTO(copy));
    }

    @DeleteMapping("{copyId}")
    @PreAuthorize("hasAnyRole('OPERATOR', 'MANAGER')")
    @Operation(summary = "Delete", description = "Deletes an available copy that never circulated.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Delete successfully."),
            @ApiResponse(responseCode = "400", description = "Only an available copy can be deleted."),
            @ApiResponse(responseCode = "404", description = "Book copy not found.")
    })
    public ResponseEntity<Void> delete(@PathVariable UUID bookId, @PathVariable UUID copyId) {
        service.delete(bookId, copyId);
        log.info("Deleting copy {} of book {} by: {}", copyId, bookId, userService.getCurrentUserName());
        return ResponseEntity.noContent().build();
    }
}
