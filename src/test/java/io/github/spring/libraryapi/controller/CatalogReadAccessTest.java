package io.github.spring.libraryapi.controller;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;

import java.lang.reflect.Method;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogReadAccessTest {

    @Test
    void catalogReadsAllowReader() {
        for (Class<?> controller : new Class<?>[]{AuthorController.class, BookController.class}) {
            Arrays.stream(controller.getDeclaredMethods())
                    .filter(method -> method.isAnnotationPresent(GetMapping.class))
                    .forEach(this::assertReaderAllowed);
        }
    }

    private void assertReaderAllowed(Method method) {
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);
        assertTrue(preAuthorize != null && preAuthorize.value().contains("'READER'"),
                method.getName() + " should allow READER");
    }
}
