package io.github.spring.libraryapi.mappers;

import io.github.spring.libraryapi.dto.bookCopyDTO.BookCopyResponseDTO;
import io.github.spring.libraryapi.model.BookCopy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface BookCopyMapper {

    @Mapping(target = "bookId", source = "book.id")
    @Mapping(target = "authUsername", expression = "java(copy.getAuthUser() == null ? null : copy.getAuthUser().getLogin())")
    BookCopyResponseDTO toResponseBookCopyDTO(BookCopy copy);
}
