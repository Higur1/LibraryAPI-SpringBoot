package io.github.spring.libraryapi.security;

import io.github.spring.libraryapi.model.AuthUser;
import io.github.spring.libraryapi.model.Role;
import io.github.spring.libraryapi.service.AuthUserService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class SocialLoginSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final AuthUserService service;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws ServletException, IOException {
        OAuth2AuthenticationToken oAuth2AuthenticationToken = (OAuth2AuthenticationToken) authentication;

        OAuth2User oAuth2User = oAuth2AuthenticationToken.getPrincipal();
        AuthUser userByEmail = service.getByEmail(oAuth2User.getAttribute("email"));

        if (userByEmail == null) {
            userByEmail = saveNewAuthUser(oAuth2User);
        }

        authentication = new CustomAuthentication(userByEmail);

        SecurityContextHolder.getContext().setAuthentication(authentication);

        super.onAuthenticationSuccess(
                request,
                response,
                authentication
        );
    }

    private AuthUser saveNewAuthUser(OAuth2User user) {
        String email = Objects.requireNonNull(user.getAttribute("email"));
        AuthUser authUser = new AuthUser();
        authUser.setEmail(email);
        authUser.setLogin(uniqueLogin(handleEmail(email)));
        authUser.setPassword(randomPassword());
        authUser.setRoles(List.of(Role.READER));

        return service.save(authUser);
    }

    private String uniqueLogin(String baseLogin) {
        String login = baseLogin;
        int suffix = 1;
        while (service.getByLogin(login) != null) {
            suffix++;
            login = baseLogin + suffix;
        }
        return login;
    }

    private String randomPassword() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private String handleEmail(String email) {
        return email.substring(0, email.indexOf("@"));
    }
}
