package io.github.spring.libraryapi.service;

import io.github.spring.libraryapi.exceptions.DuplicateRecordException;
import io.github.spring.libraryapi.model.AuthUser;
import io.github.spring.libraryapi.repository.AuthUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthUserService {

    private final AuthUserRepository repository;
    private final PasswordEncoder encoder;

    public AuthUser save(AuthUser authUser) {
        if (repository.existsByLogin(authUser.getLogin())) {
            throw new DuplicateRecordException("Login already registered");
        }
        if (repository.existsByEmail(authUser.getEmail())) {
            throw new DuplicateRecordException("Email already registered");
        }
        authUser.setPassword(encoder.encode(authUser.getPassword()));
        try {
            return repository.save(authUser);
        } catch (DataIntegrityViolationException e) {
            throw new DuplicateRecordException("AuthUser already registered");
        }
    }

    public AuthUser getByLogin(String login) {
        return repository.findByLogin(login);
    }

    public AuthUser getByEmail(String email) {
        return repository.findByEmail(email);
    }
}
