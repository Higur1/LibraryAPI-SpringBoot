package io.github.spring.libraryapi.controller;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.spring.libraryapi.dto.authUserDTO.AuthUserRequestDTO;
import io.github.spring.libraryapi.mappers.AuthUserMapperImpl;
import io.github.spring.libraryapi.model.AuthUser;
import io.github.spring.libraryapi.model.Role;
import io.github.spring.libraryapi.service.AuthUserService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class AuthUserControllerTest {

    @Test
    void publicRegistrationAlwaysCreatesReaderEvenWhenBodyAsksForManager() throws Exception {
        AuthUserService service = mock(AuthUserService.class);
        AuthUserController controller = new AuthUserController(service, new AuthUserMapperImpl());
        ObjectMapper objectMapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        AuthUserRequestDTO request = objectMapper.readValue(
                "{\"login\":\"newuser\",\"password\":\"secret123\",\"email\":\"newuser@mail.com\",\"roles\":[\"MANAGER\"]}",
                AuthUserRequestDTO.class
        );

        controller.save(request);

        ArgumentCaptor<AuthUser> captor = ArgumentCaptor.forClass(AuthUser.class);
        verify(service).save(captor.capture());
        assertEquals(List.of(Role.READER), captor.getValue().getRoles());
    }
}
