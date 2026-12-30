package io.github.spring.libraryapi.security;

import io.github.spring.libraryapi.model.AuthUser;
import io.github.spring.libraryapi.model.Role;
import io.github.spring.libraryapi.service.AuthUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SocialLoginSuccessHandlerTest {

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void firstSocialLoginUsesCreatedUserWithUnknownRandomPassword() throws Exception {
        AuthUserService service = mock(AuthUserService.class);
        AuthUser created = new AuthUser();
        created.setLogin("person");
        created.setEmail("person@mail.com");
        created.setRoles(List.of(Role.READER));
        when(service.getByEmail("person@mail.com")).thenReturn(null);
        when(service.getByLogin("person")).thenReturn(null);
        when(service.save(any(AuthUser.class))).thenReturn(created);

        SocialLoginSuccessHandler handler = new SocialLoginSuccessHandler(service);
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(session);

        DefaultOAuth2User principal = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("OPERATOR")),
                Map.of("email", "person@mail.com", "sub", "123"),
                "sub"
        );
        OAuth2AuthenticationToken authentication = new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");

        handler.onAuthenticationSuccess(request, response, authentication);

        ArgumentCaptor<AuthUser> captor = ArgumentCaptor.forClass(AuthUser.class);
        verify(service).save(captor.capture());
        assertTrue(captor.getValue().getPassword().length() >= 40);
        assertEquals(List.of(Role.READER), captor.getValue().getRoles());
        assertSame(created, SecurityContextHolder.getContext().getAuthentication().getPrincipal());
        assertEquals("person", SecurityContextHolder.getContext().getAuthentication().getName());
    }

    @Test
    void socialLoginSuffixesLoginWhenBaseLoginAlreadyExists() throws Exception {
        AuthUserService service = mock(AuthUserService.class);
        AuthUser existing = new AuthUser();
        existing.setLogin("person");
        AuthUser created = new AuthUser();
        created.setLogin("person2");
        created.setEmail("person@other.com");
        created.setRoles(List.of(Role.READER));
        when(service.getByEmail("person@other.com")).thenReturn(null);
        when(service.getByLogin("person")).thenReturn(existing);
        when(service.getByLogin("person2")).thenReturn(null);
        when(service.save(any(AuthUser.class))).thenReturn(created);

        SocialLoginSuccessHandler handler = new SocialLoginSuccessHandler(service);
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(request.getSession(false)).thenReturn(mock(HttpSession.class));

        DefaultOAuth2User principal = new DefaultOAuth2User(
                List.of(new SimpleGrantedAuthority("OPERATOR")),
                Map.of("email", "person@other.com", "sub", "456"),
                "sub"
        );
        OAuth2AuthenticationToken authentication = new OAuth2AuthenticationToken(principal, principal.getAuthorities(), "google");

        handler.onAuthenticationSuccess(request, response, authentication);

        ArgumentCaptor<AuthUser> captor = ArgumentCaptor.forClass(AuthUser.class);
        verify(service).save(captor.capture());
        assertEquals("person2", captor.getValue().getLogin());
    }
}
