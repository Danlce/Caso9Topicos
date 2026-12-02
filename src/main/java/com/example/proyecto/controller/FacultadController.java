package com.example.proyecto.controller;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.proyecto.auditoria.Auditoria.Accion;
import com.example.proyecto.auditoria.AuditoriaService;
import com.example.proyecto.entity.Facultad;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.FacultadRepository;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.repository.UsuarioRepository;
import com.example.proyecto.seguridad.AlcanceUniversidad;
import com.example.proyecto.service.FacultadService;

import jakarta.servlet.http.HttpSession;

/**
 * Facultades. Se administran desde «Mi universidad» (Administrador Local): la
 * facultad siempre queda en la universidad de quien la crea, por eso el
 * formulario ya no pide elegir universidad. Si una solicitud trae otra
 * universidad distinta de la suya, se rechaza (403).
 */
@Controller
public class FacultadController {

    private final FacultadService facultadService;
    private final UniversidadRepository universidadRepository;
    private final UsuarioRepository usuarioRepository;
    private final FacultadRepository facultadRepository;
    private final AlcanceUniversidad alcance;
    private final AuditoriaService auditoria;

    public FacultadController(
            FacultadService facultadService,
            UniversidadRepository universidadRepository,
            UsuarioRepository usuarioRepository,
            FacultadRepository facultadRepository,
            AlcanceUniversidad alcance,
            AuditoriaService auditoria) {

        this.auditoria = auditoria;
        this.facultadService = facultadService;
        this.universidadRepository = universidadRepository;
        this.usuarioRepository = usuarioRepository;
        this.facultadRepository = facultadRepository;
        this.alcance = alcance;
    }

    // Las facultades se ven dentro de "Mi universidad": esta ruta solo redirige
    // (enlaces o marcadores anteriores).
    @GetMapping("/facultades")
    public String listarFacultades() {
        return "redirect:/universidades";
    }

    /** Valor del selector de rector para crear uno nuevo junto con la facultad. */
    static final String NUEVO_RECTOR = "nuevo";

    // Guardar facultad (con un rector existente o creando uno nuevo en el mismo formulario)
    @PostMapping("/facultades")
    public String guardarFacultad(
            @RequestParam String nombre,
            @RequestParam(required = false) Integer idUniversidad,
            @RequestParam String idRector,
            @RequestParam(required = false) String rectorNombre,
            @RequestParam(required = false) String rectorCorreo,
            @RequestParam(required = false) String rectorClave,
            HttpSession session,
            RedirectAttributes redirect) {

        // La facultad (y su Rector, si es nuevo) quedan en la universidad de quien los crea
        Integer universidadId = universidadDestino(session, idUniversidad);

        if (NUEVO_RECTOR.equals(idRector)) {
            try {
                FacultadService.FacultadConRector r = facultadService.guardarFacultadConNuevoRector(
                        nombre, universidadId, rectorNombre, rectorCorreo, rectorClave);
                auditoria.registrar(Accion.CREAR, AuditoriaService.USUARIO, r.rector().getidUsuario(),
                        UsuarioController.describir(r.rector()) + " · creado al registrar la facultad", universidadId);
                auditoria.registrar(Accion.CREAR, AuditoriaService.FACULTAD, r.facultad().getIdFacultad(),
                        describir(r.facultad()), universidadId);
                redirect.addFlashAttribute("mensaje", "Facultad registrada con su Rector (" + r.rector().getCorreo()
                        + "). Deberá cambiar la contraseña en su primer inicio de sesión.");
            } catch (IllegalArgumentException e) {
                redirect.addFlashAttribute("error", "No se pudo registrar la facultad: " + e.getMessage());
            }
            return "redirect:/universidades";
        }

        Integer rectorId;
        try {
            rectorId = Integer.valueOf(idRector);
        } catch (NumberFormatException e) {
            redirect.addFlashAttribute("error", "Seleccione el rector de la facultad.");
            return "redirect:/universidades";
        }
        exigirUniversidadYRector(session, universidadId, rectorId);

        Facultad nueva = facultadService.guardarFacultad(
                nombre,
                universidadId,
                rectorId
        );
        auditoria.registrar(Accion.CREAR, AuditoriaService.FACULTAD, nueva.getIdFacultad(), describir(nueva), universidadId);
        redirect.addFlashAttribute("mensaje", "Facultad registrada.");

        return "redirect:/universidades";
    }

    // Editar facultad
    @PostMapping("/facultades/editar")
    public String editarFacultad(
            @RequestParam Integer idFacultad,
            @RequestParam String nombre,
            @RequestParam(required = false) Integer idUniversidad,
            @RequestParam Integer idRector,
            HttpSession session,
            RedirectAttributes redirect) {

        Universidad actual = universidadDe(idFacultad);
        alcance.exigir(session, actual);
        if (actual == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Facultad no encontrada.");
        }
        // La facultad no cambia de universidad: se queda en la que ya está
        Integer universidadId = idUniversidad != null ? idUniversidad : actual.getIdUniversidad();
        exigirUniversidadYRector(session, universidadId, idRector);
        String antes = facultadRepository.findById(idFacultad).map(FacultadController::describir).orElse("");

        facultadService.editarFacultad(
                idFacultad,
                nombre,
                universidadId,
                idRector
        );
        String despues = facultadRepository.findById(idFacultad).map(FacultadController::describir).orElse("");
        auditoria.registrar(Accion.MODIFICAR, AuditoriaService.FACULTAD, idFacultad,
                antes.equals(despues) ? despues : "Antes: " + antes + " · Ahora: " + despues, universidadId);
        redirect.addFlashAttribute("mensaje", "Facultad actualizada.");

        return "redirect:/universidades";
    }

    // Eliminar facultad
    @GetMapping("/facultades/eliminar")
    public String eliminarFacultad(
            @RequestParam Integer id,
            HttpSession session,
            RedirectAttributes redirect) {

        Universidad universidad = universidadDe(id);
        alcance.exigir(session, universidad);
        String descripcion = facultadRepository.findById(id).map(FacultadController::describir).orElse("");

        facultadService.eliminarFacultad(id);
        auditoria.registrar(Accion.ELIMINAR, AuditoriaService.FACULTAD, id, descripcion,
                universidad != null ? universidad.getIdUniversidad() : null);
        redirect.addFlashAttribute("mensaje", "Facultad eliminada.");

        return "redirect:/universidades";
    }

    static String describir(Facultad f) {
        return f.getNombre() + (f.getUniversidad() != null ? " · " + f.getUniversidad().getNombre() : "")
                + (f.getRector() != null ? " · Rector " + f.getRector().getNombre() : "");
    }

    private Universidad universidadDe(Integer idFacultad) {
        return facultadRepository.findById(idFacultad).map(Facultad::getUniversidad).orElse(null);
    }

    /**
     * Universidad donde se crea la facultad: la de quien la crea. Si la solicitud
     * trae otra universidad, se rechaza (403); si no trae ninguna, se usa la propia.
     */
    private Integer universidadDestino(HttpSession session, Integer solicitada) {
        Integer propia = alcance.universidadDe(session);
        if (propia == null) {
            if (solicitada == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Falta la universidad de la facultad.");
            }
            return solicitada;
        }
        if (solicitada != null) {
            alcance.exigirId(session, solicitada);
        }
        if (!universidadRepository.existsById(propia)) {
            throw AlcanceUniversidad.prohibido();
        }
        return propia;
    }

    /** Administrador Local: la facultad debe ser de su universidad y su rector también. */
    private void exigirUniversidadYRector(HttpSession session, Integer idUniversidad, Integer idRector) {
        alcance.exigirId(session, idUniversidad);
        if (alcance.restringido(session)) {
            alcance.exigir(session, usuarioRepository.findById(idRector)
                    .map(Usuario::getUniversidad).orElse(null));
        }
    }
}
