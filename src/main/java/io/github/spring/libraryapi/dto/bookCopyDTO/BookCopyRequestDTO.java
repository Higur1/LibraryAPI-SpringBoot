package io.github.spring.libraryapi.dto.bookCopyDTO;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(name = "BookCopyRequest")
public record BookCopyRequestDTO(
        @Size(max = 50, message = "Code must have at most 50 characters")
        @Pattern(regexp = "^$|^[A-Za-z0-9][A-Za-z0-9._-]*$", message = "Invalid copy code")
        String code
) {
}
