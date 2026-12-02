package com.example.proyecto.controller;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.proyecto.auditoria.Auditoria.Accion;
import com.example.proyecto.auditoria.AuditoriaService;
import com.example.proyecto.entity.Carrera;
import com.example.proyecto.entity.Facultad;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.repository.UsuarioRepository;
import com.example.proyecto.seguridad.AlcanceUniversidad;
import com.example.proyecto.seguridad.Roles;
import com.example.proyecto.service.CarreraService;
import com.example.proyecto.service.FacultadService;
import com.example.proyecto.service.UniversidadService;

import jakarta.servlet.http.HttpSession;

/**
 * Universidades. El Administrador General las registra (junto con su primer
 * Administrador Local), edita y activa o inactiva. El Administrador Local solo
 * ve la suya (AccesoInterceptor y AlcanceUniversidad), en la pantalla
 * «Mi universidad»: sus datos y, desde ahí, sus facultades y las carreras de cada una.
 */
@Controller
public class UniversidadController {

    private final UniversidadService universidadService;
    private final UniversidadRepository universidadRepository;
    private final AlcanceUniversidad alcance;
    private final AuditoriaService auditoria;
    private final FacultadService facultadService;
    private final CarreraService carreraService;
    private final UsuarioRepository usuarioRepository;

    public UniversidadController(UniversidadService universidadService, UniversidadRepository universidadRepository,
                                 AlcanceUniversidad alcance, AuditoriaService auditoria,
                                 FacultadService facultadService, CarreraService carreraService,
                                 UsuarioRepository usuarioRepository) {
        this.universidadService = universidadService;
        this.universidadRepository = universidadRepository;
        this.alcance = alcance;
        this.auditoria = auditoria;
        this.facultadService = facultadService;
        this.carreraService = carreraService;
        this.usuarioRepository = usuarioRepository;
    }

    @GetMapping("/universidades")
    public String listarUniversidades(Model model, HttpSession session) {

        List<Universidad> visibles = alcance.filtrar(session, universidadService.listarUniversidades(), u -> u);
        model.addAttribute("universidades", visibles);

        // Administrador Local: "Mi universidad" (sus datos, facultades y carreras en una sola pantalla)
        if (Roles.es((String) session.getAttribute("tipoUsuario"), Roles.ADMIN_LOCAL)) {
            return miUniversidad(model, session, visibles);
        }

        return "universidades";
    }

    private String miUniversidad(Model model, HttpSession session, List<Universidad> visibles) {
        List<Facultad> facultades = alcance.filtrar(session, facultadService.listarFacultades(), Facultad::getUniversidad)
                .stream().sorted(Comparator.comparing(Facultad::getNombre, String.CASE_INSENSITIVE_ORDER)).toList();
        List<Carrera> carreras = alcance.filtrar(session, carreraService.listarCarreras(),
                c -> c.getFacultad() != null ? c.getFacultad().getUniversidad() : null)
                .stream().sorted(Comparator.comparing(Carrera::getNombre, String.CASE_INSENSITIVE_ORDER)).toList();

        // Carreras agrupadas por facultad, para mostrarlas dentro de cada una
        Map<Integer, List<Carrera>> porFacultad = new LinkedHashMap<>();
        facultades.forEach(f -> porFacultad.put(f.getIdFacultad(), new java.util.ArrayList<>()));
        carreras.forEach(c -> porFacultad.computeIfAbsent(c.getFacultad().getIdFacultad(),
                k -> new java.util.ArrayList<>()).add(c));

        model.addAttribute("universidad", visibles.isEmpty() ? null : visibles.get(0));
        model.addAttribute("facultades", facultades);
        model.addAttribute("carreras", carreras);
        model.addAttribute("carrerasPorFacultad", porFacultad);
        model.addAttribute("rectores",
                alcance.filtrar(session, usuarioRepository.findByRol(Roles.RECTOR), Usuario::getUniversidad));
        return "mi_universidad";
    }

    @PostMapping("/universidades")
    public String guardarUniversidad(@ModelAttribute Universidad universidad,
                                     @RequestParam(required = false) String adminNombre,
                                     @RequestParam(required = false) String adminCorreo,
                                     @RequestParam(required = false) String adminClave,
                                     RedirectAttributes redirect) {
        try {
            Usuario admin = universidadService.registrarConAdministrador(universidad, adminNombre, adminCorreo,
                    adminClave);
            Integer id = admin.getUniversidad().getIdUniversidad();
            auditoria.registrar(Accion.CREAR, AuditoriaService.UNIVERSIDAD, id, describir(admin.getUniversidad()), id);
            auditoria.registrar(Accion.CREAR, AuditoriaService.USUARIO, admin.getidUsuario(),
                    UsuarioController.describir(admin), id);
            redirect.addFlashAttribute("mensaje", "Universidad registrada con su Administrador Local ("
                    + admin.getCorreo() + "). Deberá cambiar la contraseña en su primer inicio de sesión.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/universidades";
    }

    @PostMapping("/universidades/editar")
    public String editarUniversidad(
            @RequestParam Integer idUniversidad,
            @RequestParam String nombre,
            @RequestParam String tipo,
            @RequestParam String direccion,
            @RequestParam String telefono,
            @RequestParam String correo,
            @RequestParam String estado,
            HttpSession session) {

        alcance.exigirId(session, idUniversidad);
        String antes = universidadRepository.findById(idUniversidad).map(UniversidadController::describir).orElse("");

        Universidad editada = universidadService.editarUniversidad(
                idUniversidad,
                nombre,
                tipo,
                direccion,
                telefono,
                correo,
                estado
        );
        String despues = describir(editada);
        auditoria.registrar(Accion.MODIFICAR, AuditoriaService.UNIVERSIDAD, idUniversidad,
                antes.equals(despues) ? despues : "Antes: " + antes + " · Ahora: " + despues, idUniversidad);

        return "redirect:/universidades";
    }

    @GetMapping("/universidades/eliminar")
    public String eliminarUniversidad(@RequestParam Integer id, RedirectAttributes redirect) {

        String descripcion = universidadRepository.findById(id).map(UniversidadController::describir).orElse("");
        try {
            universidadService.eliminarUniversidad(id);
        } catch (org.springframework.dao.DataIntegrityViolationException e) {
            // V07: antes respondía 500. Una universidad con facultades, usuarios o graduados no se borra
            redirect.addFlashAttribute("error", "No se puede eliminar la universidad: todavía tiene facultades, "
                    + "usuarios, graduados o títulos. Puede marcarla como Inactiva.");
            return "redirect:/universidades";
        } catch (RuntimeException e) {
            redirect.addFlashAttribute("error", "No se pudo eliminar la universidad: " + e.getMessage());
            return "redirect:/universidades";
        }
        auditoria.registrar(Accion.ELIMINAR, AuditoriaService.UNIVERSIDAD, id, descripcion, id);
        redirect.addFlashAttribute("mensaje", "Universidad eliminada.");

        return "redirect:/universidades";
    }

    static String describir(Universidad u) {
        return u.getNombre() + " · " + u.getTipo() + " · " + u.getEstado();
    }
}
