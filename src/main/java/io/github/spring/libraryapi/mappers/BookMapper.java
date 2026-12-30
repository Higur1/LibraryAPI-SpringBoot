package io.github.spring.libraryapi.mappers;

import io.github.spring.libraryapi.dto.bookDTO.BookRequestDTO;
import io.github.spring.libraryapi.dto.bookDTO.BookResponseDTO;
import io.github.spring.libraryapi.model.Book;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", uses = AuthorMapper.class)
public interface BookMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "author", ignore = true)
    @Mapping(target = "authUser", ignore = true)
    @Mapping(target = "registerDate", ignore = true)
    @Mapping(target = "updateDate", ignore = true)
    Book toEntity(BookRequestDTO bookRequestDTO);

    @Mapping(target = "authUsername", expression = "java(book.getAuthUser() == null ? null : book.getAuthUser().getLogin())")
    @Mapping(target = "totalCopies", source = "totalCopies")
    @Mapping(target = "availableCopies", source = "availableCopies")
    BookResponseDTO toResponseBookDTO(Book book, long totalCopies, long availableCopies);
}
