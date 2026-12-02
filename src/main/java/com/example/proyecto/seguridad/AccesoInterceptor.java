package com.example.proyecto.seguridad;

import static com.example.proyecto.seguridad.Roles.ADMIN_GENERAL;
import static com.example.proyecto.seguridad.Roles.ADMIN_LOCAL;
import static com.example.proyecto.seguridad.Roles.GRADUADO;
import static com.example.proyecto.seguridad.Roles.RECTOR;
import static com.example.proyecto.seguridad.Roles.SECRETARIO;

import java.io.IOException;
import java.util.Arrays;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * SEC-S08 – Control de acceso central por rol.
 * Cada ruta no pública exige sesión y un rol permitido; una ruta que no está
 * en esta lista se rechaza (403). Las rutas públicas se excluyen en WebConfig.
 * El aislamiento entre universidades se valida además en cada controlador
 * (AlcanceUniversidad), porque aquí solo se conoce la ruta, no el registro.
 *
 * Responsabilidades:
 *  - Administrador General: universidades, sus usuarios administradores, estadísticas (sin títulos) y auditoría general.
 *  - Administrador Local: su universidad (con sus facultades y carreras), usuarios, estadísticas y auditoría
 *    de su universidad; consulta de títulos.
 *  - Secretario: graduados, carga masiva, preparación y corrección de títulos.
 *  - Rector: revisión, firma y devolución de títulos.
 *  - Graduado: su portal (consultar, descargar y compartir sus títulos).
 *  - Todos: Perfil (datos, cambio de contraseña y cierre de sesión).
 */
@Component
public class AccesoInterceptor implements HandlerInterceptor {

    static final String PORTAL_GRADUADO = "/mi-portal";
    static final String PERFIL = "/perfil";

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws IOException {
        HttpSession sesion = req.getSession(false);
        String rol = sesion == null ? null : (String) sesion.getAttribute("tipoUsuario");
        boolean conSesion = sesion != null && sesion.getAttribute("usuarioId") != null;
        String ruta = req.getRequestURI().substring(req.getContextPath().length());
        boolean get = "GET".equalsIgnoreCase(req.getMethod());

        if (!conSesion) {
            if (get) {
                res.sendRedirect(req.getContextPath() + "/");
            } else {
                res.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Debe iniciar sesión.");
            }
            return false;
        }

        // Contraseña temporal: hasta cambiarla solo puede usar Perfil
        if (Boolean.TRUE.equals(sesion.getAttribute("debeCambiarClave")) && !bajo(ruta, PERFIL)) {
            if (get) {
                res.sendRedirect(req.getContextPath() + PERFIL);
                return false;
            }
            return permitir(false, res);
        }

        if (bajo(ruta, PERFIL)) {
            return true;
        }

        // Graduado: solo su portal; cualquier otra pantalla lo devuelve a él
        if (Roles.es(rol, GRADUADO)) {
            if (bajo(ruta, PORTAL_GRADUADO)) {
                return true;
            }
            if (get && !ruta.endsWith("/eliminar")) {
                res.sendRedirect(req.getContextPath() + PORTAL_GRADUADO);
                return false;
            }
            return permitir(false, res);
        }
        if (bajo(ruta, PORTAL_GRADUADO)) {
            if (get) {
                res.sendRedirect(req.getContextPath() + "/home");
                return false;
            }
            return permitir(false, res);
        }

        return permitir(permitido(ruta, get, rol), res);
    }

    /** Matriz de permisos por ruta, método y rol. */
    static boolean permitido(String ruta, boolean get, String rol) {
        boolean lectura = get && !ruta.endsWith("/eliminar");

        if (ruta.equals("/home")) {
            return true;
        }
        if (bajo(ruta, "/estadisticas")) {
            // Administrador General: totales de la plataforma; Administrador Local: solo los de su universidad
            return lectura && rolEn(rol, ADMIN_GENERAL, ADMIN_LOCAL);
        }
        if (bajo(ruta, "/auditoria")) {
            return lectura && rolEn(rol, ADMIN_GENERAL, ADMIN_LOCAL);
        }
        if (bajo(ruta, "/universidades")) {
            // El Administrador Local solo consulta los datos de su universidad
            return lectura ? rolEn(rol, ADMIN_GENERAL, ADMIN_LOCAL) : rolEn(rol, ADMIN_GENERAL);
        }
        if (bajo(ruta, "/usuarios")) {
            return rolEn(rol, ADMIN_GENERAL, ADMIN_LOCAL);
        }
        if (bajo(ruta, "/facultades") || bajo(ruta, "/carreras")) {
            return rolEn(rol, ADMIN_LOCAL);
        }
        if (bajo(ruta, "/graduados")) {
            return rolEn(rol, SECRETARIO);
        }
        if (bajo(ruta, "/titulos")) {
            if (ruta.equals("/titulos/firmar") || ruta.equals("/titulos/devolver")) {
                return !get && rolEn(rol, RECTOR);
            }
            if (ruta.endsWith("/vista-previa")) {
                return get && rolEn(rol, SECRETARIO, RECTOR);
            }
            if (lectura) {
                // Listado y PDF: el Administrador Local supervisa sin modificar
                return rolEn(rol, SECRETARIO, RECTOR, ADMIN_LOCAL);
            }
            return rolEn(rol, SECRETARIO);
        }
        return false;
    }

    private static boolean bajo(String ruta, String base) {
        return ruta.equals(base) || ruta.startsWith(base + "/");
    }

    private static boolean rolEn(String rol, String... roles) {
        return Arrays.stream(roles).anyMatch(r -> r.equalsIgnoreCase(rol));
    }

    private static boolean permitir(boolean condicion, HttpServletResponse res) throws IOException {
        if (!condicion) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Su rol no tiene permiso para esta acción.");
        }
        return condicion;
    }
}
