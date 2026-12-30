package io.github.spring.libraryapi.service;

import io.github.spring.libraryapi.exceptions.DuplicateRecordException;
import io.github.spring.libraryapi.model.AuthUser;
import io.github.spring.libraryapi.model.Role;
import io.github.spring.libraryapi.repository.AuthUserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthUserServiceTest {

    private AuthUser reader() {
        AuthUser user = new AuthUser();
        user.setLogin("reader");
        user.setEmail("reader@mail.com");
        user.setPassword("secret123");
        user.setRoles(List.of(Role.READER));
        return user;
    }

    @Test
    void saveRejectsDuplicateLogin() {
        AuthUserRepository repository = mock(AuthUserRepository.class);
        AuthUserService service = new AuthUserService(repository, mock(PasswordEncoder.class));
        when(repository.existsByLogin("reader")).thenReturn(true);

        assertThrows(DuplicateRecordException.class, () -> service.save(reader()));
        verify(repository, never()).save(reader());
    }

    @Test
    void saveRejectsDuplicateEmail() {
        AuthUserRepository repository = mock(AuthUserRepository.class);
        AuthUserService service = new AuthUserService(repository, mock(PasswordEncoder.class));
        when(repository.existsByEmail("reader@mail.com")).thenReturn(true);

        assertThrows(DuplicateRecordException.class, () -> service.save(reader()));
    }
}
