package com.example.proyecto.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.example.proyecto.entity.Usuario;
import com.example.proyecto.entity.Titulo;
import com.example.proyecto.portal.QrService;
import com.example.proyecto.auditoria.AuditoriaService;
import com.example.proyecto.auditoria.Auditoria.Accion;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.util.Map;
import com.example.proyecto.portal.TituloPdfService;
import com.example.proyecto.repository.TituloRepository;
import com.example.proyecto.repository.UsuarioRepository;

import jakarta.servlet.http.HttpSession;

/**
 * Portal personal del graduado.
 * El graduado ve y descarga solo SUS títulos: el id del graduado se toma de la
 * cuenta en la base de datos (nunca de la URL), y el título se busca filtrando
 * por ese graduado. AccesoInterceptor limita este rol a /mi-portal (solo GET).
 */
@Controller
public class GraduadoPortalController {

    private final UsuarioRepository usuarioRepository;
    private final TituloRepository tituloRepository;
    private final TituloPdfService tituloPdfService;
    private final String urlPublica;
    private final AuditoriaService auditoria;

    public GraduadoPortalController(UsuarioRepository usuarioRepository, TituloRepository tituloRepository,
                                    TituloPdfService tituloPdfService,
                                    @Value("${app.portal.url-publica:}") String urlPublica,
                                    AuditoriaService auditoria) {
        this.auditoria = auditoria;
        this.usuarioRepository = usuarioRepository;
        this.tituloRepository = tituloRepository;
        this.tituloPdfService = tituloPdfService;
        this.urlPublica = urlPublica;
    }

    @GetMapping("/mi-portal")
    public String misTitulos(HttpSession session, Model model) {
        Usuario cuenta = cuentaGraduado(session);
        if (cuenta == null) {
            session.invalidate();
            return "redirect:/login?error";
        }
        model.addAttribute("graduado", cuenta.getGraduado());
        model.addAttribute("titulos", tituloRepository.findByGraduado(cuenta.getGraduado().getIdGraduado()));
        model.addAttribute("estadosDescargables", TituloPdfService.ESTADOS_EMITIBLES);
        return "mi_portal";
    }

    @GetMapping("/mi-portal/titulos/{id}/pdf")
    public ResponseEntity<?> descargar(@PathVariable Integer id, HttpSession session) {
        Usuario cuenta = cuentaGraduado(session);
        if (cuenta == null) {
            return ResponseEntity.status(401).build();
        }
        // 404 tanto si no existe como si es de otro graduado: no se revela que existe
        return tituloRepository.findDelGraduado(id, cuenta.getGraduado().getIdGraduado())
                .<ResponseEntity<?>>map(t -> TituloDocumentoController.respuestaPdf(t, tituloPdfService, urlPublica))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** «Ver título»: el mismo PDF firmado, pero para mostrarlo dentro del portal (no se descarga). */
    @GetMapping("/mi-portal/titulos/{id}/ver")
    public ResponseEntity<?> ver(@PathVariable Integer id, HttpSession session) {
        Usuario cuenta = cuentaGraduado(session);
        if (cuenta == null) {
            return ResponseEntity.status(401).build();
        }
        return tituloRepository.findDelGraduado(id, cuenta.getGraduado().getIdGraduado())
                .<ResponseEntity<?>>map(t -> TituloDocumentoController.respuestaPdf(t, tituloPdfService, urlPublica, true))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /** Cuenta activa de rol Graduado y con graduado vinculado; si no, null. */
    private Usuario cuentaGraduado(HttpSession session) {
        Object id = session.getAttribute("usuarioId");
        if (!(id instanceof Integer idUsuario)) {
            return null;
        }
        return usuarioRepository.findById(idUsuario)
                .filter(u -> "Graduado".equals(u.getRol()) && "Activo".equals(u.getEstado()) && u.getGraduado() != null)
                .orElse(null);
    }

    /**
     * «Compartir título»: devuelve el enlace público del título (la página de verificación,
     * la misma a la que lleva el QR del PDF). Desde ese enlace cualquiera ve los datos
     * mínimos del título y descarga el PDF firmado, sin iniciar sesión y sin poder modificarlo.
     * El enlace usa el código de verificación aleatorio, no el id interno.
     */
    @PostMapping("/mi-portal/titulos/{id}/compartir")
    @ResponseBody
    public ResponseEntity<?> compartir(@PathVariable Integer id, HttpSession session) {
        Usuario cuenta = cuentaGraduado(session);
        if (cuenta == null) {
            return ResponseEntity.status(401).build();
        }
        Titulo titulo = tituloRepository.findDelGraduado(id, cuenta.getGraduado().getIdGraduado()).orElse(null);
        if (titulo == null) {
            return ResponseEntity.notFound().build();
        }
        if (!TituloPdfService.esEmitible(titulo)) {
            return ResponseEntity.status(409).body(Map.of("error",
                    "Solo se pueden compartir títulos firmados (estado actual: " + titulo.getEstado() + ")."));
        }
        String base = urlPublica.isBlank()
                ? ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString()
                : urlPublica;
        String enlace = QrService.urlVerificacion(base, titulo.getCodigo_verificacion());
        auditoria.registrar(Accion.COMPARTIR, AuditoriaService.TITULO, titulo.getIdTitulo(),
                "El graduado generó el enlace público del título " + titulo.getCodigo_verificacion(),
                titulo.getUniversidad() != null ? titulo.getUniversidad().getIdUniversidad() : null);
        return ResponseEntity.ok(Map.of("enlace", enlace, "pdf", enlace + "/pdf"));
    }
}
