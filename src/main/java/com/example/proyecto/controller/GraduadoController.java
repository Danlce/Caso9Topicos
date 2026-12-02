package com.example.proyecto.controller;

import java.time.LocalDate;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.proyecto.service.CarreraService;
import com.example.proyecto.service.CuentaGraduadoService;
import com.example.proyecto.service.GraduadoService;
import com.example.proyecto.service.UniversidadService;

import jakarta.servlet.http.HttpSession;

import com.example.proyecto.entity.Graduado;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.repository.GraduadoRepository;
import com.example.proyecto.repository.UsuarioRepository;
import com.example.proyecto.auditoria.AuditoriaService;
import com.example.proyecto.auditoria.Auditoria.Accion;
import com.example.proyecto.seguridad.AlcanceUniversidad;


@Controller
public class GraduadoController {

    private final UniversidadService universidadService;
	private final GraduadoService graduadoService;
    private final UniversidadRepository universidadRepository;
    private final GraduadoRepository graduadoRepository;
    private final AuditoriaService auditoria;
    private final AlcanceUniversidad alcance;
    private final CarreraService carreraService;
    private final UsuarioRepository usuarioRepository;

    public GraduadoController(
            GraduadoService graduadoService,
            UniversidadService universidadService,
            UniversidadRepository universidadRepository,
            GraduadoRepository graduadoRepository,
            AuditoriaService auditoria,
            AlcanceUniversidad alcance,
            CarreraService carreraService,
            UsuarioRepository usuarioRepository) {

        this.usuarioRepository = usuarioRepository;
        this.alcance = alcance;
        this.carreraService = carreraService;

        this.graduadoRepository = graduadoRepository;
        this.auditoria = auditoria;

        this.graduadoService = graduadoService;
        this.universidadRepository = universidadRepository;
        this.universidadService = universidadService;
    }

    @GetMapping("/graduados")
    public String listarGraduados(Model model,HttpSession session) {

    	if (session.getAttribute("usuarioId") == null) {
            return "redirect:/";
        }
    	
    	String rol = (String) session.getAttribute("tipoUsuario");

        if ("Rector".equalsIgnoreCase(rol)) {
            return "redirect:/home";
        }
    	
        model.addAttribute(
            "graduados",
            alcance.filtrar(session, graduadoService.listarGraduados(), Graduado::getUniversidad)
        );

        // Correo de la cuenta asignada a cada graduado (idGraduado -> correo)
        java.util.Map<Integer, String> correos = new java.util.HashMap<>();
        for (Object[] fila : usuarioRepository.findCorreosDeGraduados()) {
            correos.put((Integer) fila[0], (String) fila[1]);
        }
        model.addAttribute("correos", correos);

        model.addAttribute(
            "universidades",
            alcance.filtrar(session, universidadService.listarUniversidades(), u -> u)
        );

        // Carreras registradas (activas) de la universidad: alimentan la lista desplegable de Carrera
        model.addAttribute(
            "carreras",
            alcance.filtrar(session,
                carreraService.listarCarreras().stream()
                    .filter(c -> "Activa".equalsIgnoreCase(c.getEstado()))
                    .toList(),
                c -> c.getFacultad() != null ? c.getFacultad().getUniversidad() : null)
        );

        return "graduados";
    }
    
    @PostMapping("/graduados")
    public String guardarGraduado(
            Graduado graduado,
            @RequestParam("idUniversidad") Integer idUniversidad,
            HttpSession session,
            RedirectAttributes flash) {

        // El Funcionario solo registra graduados de su universidad
        alcance.exigirId(session, idUniversidad);

        Universidad universidad =
                universidadRepository.findById(idUniversidad)
                .orElseThrow(() ->
                    new RuntimeException("Universidad no encontrada"));

        graduado.setUniversidad(universidad);

        try {
            // Guarda al graduado y le crea la cuenta (correo y contraseña a partir de su nombre)
            Usuario cuenta = graduadoService.guardarConCuenta(graduado);
            auditoria.registrar(Accion.CREAR, AuditoriaService.GRADUADO, graduado.getIdGraduado(),
                    describir(graduado) + " · cuenta: " + cuenta.getCorreo());
            flash.addFlashAttribute("mensaje", "Graduado guardado. Cuenta creada: " + cuenta.getCorreo()
                    + " · contraseña inicial: " + CuentaGraduadoService.claveInicial(graduado.getNombre())
                    + " (debe cambiarla en su primer inicio de sesión).");
        } catch (IllegalArgumentException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/graduados";
    }
    
    @PostMapping("/graduados/editar")
    public String editarGraduado(
    		@RequestParam Integer idGraduado,
            @RequestParam String documento,
            @RequestParam String nombre,
            @RequestParam String carrera,
            @RequestParam Integer idUniversidad,
            @RequestParam LocalDate fecha_graduacion,
            HttpSession session,
            RedirectAttributes flash) {

        alcance.exigir(session, graduadoRepository.findById(idGraduado)
                .orElseThrow(() -> new RuntimeException("Graduado no encontrado")).getUniversidad());
        alcance.exigirId(session, idUniversidad);

    	String antes = graduadoRepository.findById(idGraduado).map(GraduadoController::describir).orElse("");
    	Graduado editado;
    	try {
    	    editado = graduadoService.editarGraduado(
                idGraduado,
                documento,
                nombre,
                carrera,
                idUniversidad,
                fecha_graduacion
        );
    	} catch (IllegalArgumentException e) {
    	    flash.addFlashAttribute("error", e.getMessage());
    	    return "redirect:/graduados";
    	}
        String despues = describir(editado);
        auditoria.registrar(Accion.MODIFICAR, AuditoriaService.GRADUADO, idGraduado,
                antes.equals(despues) ? despues : "Antes: " + antes + " · Ahora: " + despues);

        return "redirect:/graduados";
    }
    
    @GetMapping("/graduados/eliminar")
    public String eliminarGraduado(@RequestParam Integer id, HttpSession session) {

        graduadoRepository.findById(id).ifPresent(g -> alcance.exigir(session, g.getUniversidad()));

        String descripcion = graduadoRepository.findById(id).map(GraduadoController::describir).orElse("");
        graduadoService.eliminarGraduado(id);
        auditoria.registrar(Accion.ELIMINAR, AuditoriaService.GRADUADO, id, descripcion);

        return "redirect:/graduados";
    }

    /** Texto que identifica al graduado en el historial. */
    static String describir(Graduado g) {
        return g.getNombre() + " · Doc. " + g.getDocumento() + " · " + g.getCarrera()
                + (g.getUniversidad() != null ? " · " + g.getUniversidad().getNombre() : "");
    }
}
