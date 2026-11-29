package com.technovald.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitFilterTest {

    private final RateLimitFilter filtro = new RateLimitFilter();

    private MockHttpServletResponse peticion(String ruta, String ip) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", ruta);
        request.setRequestURI(ruta);
        request.setRemoteAddr(ip);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filtro.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void permiteDiezLoginsYBloqueaElOnce() throws Exception {
        for (int i = 0; i < 10; i++) {
            assertEquals(200, peticion("/api/auth/login", "10.0.0.1").getStatus());
        }

        MockHttpServletResponse bloqueada = peticion("/api/auth/login", "10.0.0.1");

        assertEquals(429, bloqueada.getStatus());
        assertNotNull(bloqueada.getHeader("Retry-After"));
        assertTrue(bloqueada.getContentAsString().contains("\"status\":429"));
    }

    @Test
    void separaElLimitePorIp() throws Exception {
        for (int i = 0; i < 10; i++) {
            peticion("/api/auth/login", "10.0.0.2");
        }
        assertEquals(429, peticion("/api/auth/login", "10.0.0.2").getStatus());
        assertEquals(200, peticion("/api/auth/login", "10.0.0.3").getStatus());
    }

    @Test
    void elForgotPasswordTieneSuPropioLimite() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertEquals(200, peticion("/api/auth/forgot-password", "10.0.0.4").getStatus());
        }
        assertEquals(429, peticion("/api/auth/forgot-password", "10.0.0.4").getStatus());
    }

    @Test
    void noLimitaOtrasRutas() throws Exception {
        for (int i = 0; i < 20; i++) {
            assertEquals(200, peticion("/api/catalogo", "10.0.0.5").getStatus());
        }
    }
}
