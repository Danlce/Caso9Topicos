package com.example.proyecto.seguridad;

import java.net.URI;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.support.RequestContextUtils;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Defecto encontrado por OWASP ZAP: un texto demasiado largo (o un dato repetido, o un
 * registro con datos asociados) llegaba a la base de datos y el servidor respondía 500.
 * ZAP lo reportaba como «Buffer Overflow», «Format String Error» y «Path Traversal».
 * Ahora se vuelve a la pantalla de origen con un mensaje, sin mostrar detalles internos.
 */
@ControllerAdvice
public class ErroresDeDatosHandler {

    static final String MENSAJE = "No se pudo guardar: algún dato es demasiado largo, está repetido "
            + "o el registro tiene datos asociados. Revise el formulario.";

    @ExceptionHandler(DataIntegrityViolationException.class)
    public String datosInvalidos(HttpServletRequest req) {
        FlashMap flash = RequestContextUtils.getOutputFlashMap(req);
        flash.put("error", MENSAJE);
        flash.put("errorUsuario", MENSAJE);
        return "redirect:" + pantallaDeOrigen(req);
    }

    /** Solo la ruta de la página anterior del mismo sitio (nunca una dirección externa). */
    static String pantallaDeOrigen(HttpServletRequest req) {
        String referer = req.getHeader("Referer");
        if (referer != null) {
            try {
                URI u = URI.create(referer);
                if (u.getHost() == null || u.getHost().equalsIgnoreCase(req.getServerName())) {
                    String ruta = u.getRawPath();
                    String contexto = req.getContextPath();
                    if (ruta != null && ruta.startsWith(contexto + "/") && !ruta.startsWith(contexto + "//")) {
                        return ruta.substring(contexto.length());
                    }
                }
            } catch (IllegalArgumentException ignorada) {
                // Referer mal formado: se usa el inicio
            }
        }
        return "/home";
    }
}
