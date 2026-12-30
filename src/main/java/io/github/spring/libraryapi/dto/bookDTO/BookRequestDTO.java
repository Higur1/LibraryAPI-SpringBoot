package io.github.spring.libraryapi.dto.bookDTO;

import io.github.spring.libraryapi.model.Genre;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.ISBN;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Schema(name = "BookRequest")
public record BookRequestDTO(
        @NotBlank(message = "Required field")
        @ISBN(message = "Invalid ISBN")
        String isbn,
        @NotBlank(message = "Required field")
        @Size(max = 150, message = "Title must have at most 150 characters")
        String title,
        @NotNull(message = "Required field")
        @Past(message = "Date must be in the past")
        LocalDate releaseDate,
        @NotNull(message = "Required field")
        Genre genre,
        @PositiveOrZero(message = "Price cannot be negative")
        BigDecimal price,
        @NotNull(message = "Required field")
        UUID authorId
) {
}
