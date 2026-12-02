package com.example.proyecto.seguridad;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * SEC-S08 – Límite de solicitudes por IP y por minuto.
 *  - POST /login: frena ataques de fuerza bruta contra las contraseñas.
 *  - Portal público y API: frena que alguien pruebe códigos al azar.
 * Si se pasa el límite responde 429 (Too Many Requests).
 */
@Component
@Order(1)
public class LimiteSolicitudesFilter extends OncePerRequestFilter {

    private final int limiteLogin;
    private final int limitePortal;
    private final Map<String, Ventana> contadores = new ConcurrentHashMap<>();

    private record Ventana(long minuto, AtomicInteger cuenta) {}

    public LimiteSolicitudesFilter(@Value("${app.seguridad.limite-login-por-minuto:10}") int limiteLogin,
                                   @Value("${app.seguridad.limite-portal-por-minuto:60}") int limitePortal) {
        this.limiteLogin = limiteLogin;
        this.limitePortal = limitePortal;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String ruta = req.getRequestURI().substring(req.getContextPath().length());
        String grupo = null;
        int limite = 0;
        if (ruta.equals("/login") && "POST".equalsIgnoreCase(req.getMethod())) {
            grupo = "login";
            limite = limiteLogin;
        } else if (ruta.startsWith("/verificar") || ruta.startsWith("/api/publico/")) {
            grupo = "portal";
            limite = limitePortal;
        }

        if (grupo != null && !permitir(grupo + "|" + req.getRemoteAddr(), limite)) {
            res.setStatus(429);
            res.setHeader("Retry-After", "60");
            res.setContentType("text/plain;charset=UTF-8");
            res.getWriter().write("Demasiadas solicitudes. Intente de nuevo en un minuto.");
            return;
        }
        chain.doFilter(req, res);
    }

    boolean permitir(String clave, int limite) {
        long minuto = System.currentTimeMillis() / 60_000;
        if (contadores.size() > 10_000) {
            contadores.entrySet().removeIf(e -> e.getValue().minuto() < minuto); // limpieza
        }
        Ventana v = contadores.compute(clave, (k, actual) ->
                actual == null || actual.minuto() != minuto ? new Ventana(minuto, new AtomicInteger()) : actual);
        return v.cuenta().incrementAndGet() <= limite;
    }
}
