package com.technovald.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Limita por IP las peticiones a login y forgot-password.
 *
 * <p>Ventana fija en memoria: vale para una instancia; con varias réplicas
 * haría falta un almacén compartido.</p>
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final String LOGIN = "/api/auth/login";
    private static final String FORGOT = "/api/auth/forgot-password";

    @Value("${app.rate-limit.login.max-peticiones:10}")
    private int loginMaximo = 10;

    @Value("${app.rate-limit.login.ventana-segundos:60}")
    private long loginVentana = 60;

    @Value("${app.rate-limit.forgot-password.max-peticiones:3}")
    private int forgotMaximo = 3;

    @Value("${app.rate-limit.forgot-password.ventana-segundos:60}")
    private long forgotVentana = 60;

    /** Contadores por IP y ruta. */
    private final Map<String, Ventana> ventanas = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String ruta = request.getRequestURI();
        int maximo;
        long segundos;
        if (LOGIN.equals(ruta)) {
            maximo = loginMaximo;
            segundos = loginVentana;
        } else if (FORGOT.equals(ruta)) {
            maximo = forgotMaximo;
            segundos = forgotVentana;
        } else {
            filterChain.doFilter(request, response);
            return;
        }

        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        long ahora = System.currentTimeMillis() / 1000;
        long inicio = ahora - (ahora % segundos);
        String clave = request.getRemoteAddr() + "|" + ruta;

        Ventana ventana = ventanas.compute(clave, (k, actual) -> {
            if (actual == null || actual.inicio != inicio) {
                return new Ventana(inicio, new AtomicInteger(1));
            }
            actual.cuenta.incrementAndGet();
            return actual;
        });

        if (ventana.cuenta.get() > maximo) {
            long espera = Math.max(1, inicio + segundos - ahora);
            responder429(response, ruta, espera);
            return;
        }

        if (ventanas.size() > 10_000) {
            ventanas.entrySet().removeIf(e -> e.getValue().inicio < inicio - segundos);
        }

        filterChain.doFilter(request, response);
    }

    /** Escribe el cuerpo de error uniforme con la cabecera {@code Retry-After}. */
    private void responder429(HttpServletResponse response, String ruta, long espera) throws IOException {
        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(espera));
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");

        String cuerpo = "{\"timestamp\":\"" + LocalDateTime.now()
                + "\",\"status\":429,\"error\":\"Too Many Requests\""
                + ",\"message\":\"Demasiadas peticiones. Inténtalo de nuevo más tarde.\""
                + ",\"path\":\"" + ruta + "\"}";
        response.getWriter().write(cuerpo);
    }

    /** Contador de una ventana de tiempo. */
    private record Ventana(long inicio, AtomicInteger cuenta) {
    }
}
