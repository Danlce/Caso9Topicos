package com.example.proyecto.seguridad;

import java.io.IOException;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * SEC-S08 – Cabeceras HTTP de seguridad en todas las respuestas
 * (son de las alertas que reporta el escaneo de OWASP ZAP).
 */
@Component
@Order(0)
public class CabecerasSeguridadFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        res.setHeader("X-Content-Type-Options", "nosniff");
        // El visor de títulos del portal del graduado se incrusta en la propia página (iframe del mismo sitio);
        // el resto de pantallas no se puede incrustar en ningún sitio.
        String ruta = req.getRequestURI().substring(req.getContextPath().length());
        boolean visorTitulo = ruta.matches("/mi-portal/titulos/\\d+/ver");
        res.setHeader("X-Frame-Options", visorTitulo ? "SAMEORIGIN" : "DENY");
        res.setHeader("Referrer-Policy", "same-origin");
        res.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
        chain.doFilter(req, res);
    }
}
