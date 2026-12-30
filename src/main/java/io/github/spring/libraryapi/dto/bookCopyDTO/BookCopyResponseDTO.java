package io.github.spring.libraryapi.dto.bookCopyDTO;

import io.github.spring.libraryapi.model.CopyStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

@Schema(name = "BookCopyResponse")
public record BookCopyResponseDTO(
        UUID id,
        String code,
        CopyStatus status,
        UUID bookId,
        String authUsername
) {
}
