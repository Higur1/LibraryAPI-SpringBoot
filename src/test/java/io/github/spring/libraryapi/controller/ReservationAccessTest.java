package io.github.spring.libraryapi.controller;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReservationAccessTest {

    @Test
    void reservationEndpointsFollowRoleMatrix() {
        Map<String, String> rules = Arrays.stream(ReservationController.class.getDeclaredMethods())
                .filter(method -> method.isAnnotationPresent(PreAuthorize.class))
                .collect(Collectors.toMap(
                        Method::getName,
                        method -> method.getAnnotation(PreAuthorize.class).value()));

        assertEquals(4, rules.size());
        assertEquals("hasRole('READER')", rules.get("reserve"));
        assertEquals("hasRole('READER')", rules.get("findMine"));
        assertEquals("hasRole('READER')", rules.get("cancel"));
        String staffRule = rules.get("findForStaff");
        assertTrue(staffRule.contains("'OPERATOR'"));
        assertTrue(staffRule.contains("'MANAGER'"));
        assertTrue(!staffRule.contains("'READER'"));
    }
}
