package io.github.spring.libraryapi.controller;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookCopyAccessTest {

    @Test
    void copyEndpointsAreStaffOnly() {
        List<Method> endpoints = Arrays.stream(BookCopyController.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(PreAuthorize.class))
                .toList();

        assertEquals(5, endpoints.size());
        endpoints.forEach(method -> {
            String rule = method.getAnnotation(PreAuthorize.class).value();
            assertTrue(rule.contains("'OPERATOR'"), method.getName() + " should allow OPERATOR");
            assertTrue(rule.contains("'MANAGER'"), method.getName() + " should allow MANAGER");
            assertTrue(!rule.contains("'READER'"), method.getName() + " should not allow READER");
        });
    }
}
