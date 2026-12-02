package com.example.proyecto.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.proyecto.service.CarreraService;
import com.example.proyecto.service.FacultadService;
import com.example.proyecto.service.UniversidadService;

import jakarta.servlet.http.HttpSession;

import com.example.proyecto.entity.Carrera;
import com.example.proyecto.entity.Facultad;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.repository.CarreraRepository;
import com.example.proyecto.repository.FacultadRepository;
import com.example.proyecto.repository.UsuarioRepository;
import com.example.proyecto.seguridad.AlcanceUniversidad;
import com.example.proyecto.auditoria.AuditoriaService;
import com.example.proyecto.auditoria.Auditoria.Accion;

@Controller
public class CarreraController {

    private final CarreraService carreraService;
    private final UniversidadService universidadService;
    private final FacultadService facultadService;
    private final UsuarioRepository usuarioRepository;
    private final CarreraRepository carreraRepository;
    private final FacultadRepository facultadRepository;
    private final AlcanceUniversidad alcance;
    private final AuditoriaService auditoria;

    public CarreraController(
            CarreraService carreraService,
            UniversidadService universidadService,
            FacultadService facultadService,
            UsuarioRepository usuarioRepository,
            CarreraRepository carreraRepository,
            FacultadRepository facultadRepository,
            AlcanceUniversidad alcance,
            AuditoriaService auditoria) {

        this.auditoria = auditoria;

        this.carreraService = carreraService;
        this.universidadService = universidadService;
        this.facultadService = facultadService;
        this.usuarioRepository = usuarioRepository;
        this.carreraRepository = carreraRepository;
        this.facultadRepository = facultadRepository;
        this.alcance = alcance;
    }

    // Las carreras se administran dentro de "Mi universidad" (cada una en su facultad):
    // esta ruta solo redirige, para no romper enlaces o marcadores anteriores.
    @GetMapping("/carreras")
    public String listarCarreras() {
        return "redirect:/universidades";
    }

    // Guardar carrera
    @PostMapping("/carreras")
    public String guardarCarrera(
            @RequestParam String nombre,
            @RequestParam Integer duracionAnos,
            @RequestParam String grado,
            @RequestParam String modalidad,
            @RequestParam String estado,
            @RequestParam Integer idFacultad,
            HttpSession session) {

        // El Funcionario solo crea carreras en facultades de su universidad
        alcance.exigir(session, universidadDeFacultad(idFacultad));

        Carrera nueva = carreraService.guardarCarrera(
                nombre,
                duracionAnos,
                grado,
                modalidad,
                estado,
                idFacultad
        );
        auditoria.registrar(Accion.CREAR, AuditoriaService.CARRERA, nueva.getIdCarrera(), describir(nueva), idDe(universidadDe(nueva)));

        return "redirect:/universidades";
    }

    // Editar carrera
    @PostMapping("/carreras/editar")
    public String editarCarrera(
            @RequestParam Integer idCarrera,
            @RequestParam String nombre,
            @RequestParam Integer duracionAnos,
            @RequestParam String grado,
            @RequestParam String modalidad,
            @RequestParam String estado,
            @RequestParam Integer idFacultad,
            HttpSession session) {

        alcance.exigir(session, universidadDeCarrera(idCarrera));
        alcance.exigir(session, universidadDeFacultad(idFacultad));
        String antes = carreraRepository.findById(idCarrera).map(CarreraController::describir).orElse("");

        carreraService.editarCarrera(
                idCarrera,
                nombre,
                duracionAnos,
                grado,
                modalidad,
                estado,
                idFacultad
        );
        String despues = carreraRepository.findById(idCarrera).map(CarreraController::describir).orElse("");
        auditoria.registrar(Accion.MODIFICAR, AuditoriaService.CARRERA, idCarrera,
                antes.equals(despues) ? despues : "Antes: " + antes + " · Ahora: " + despues,
                idDe(universidadDeFacultad(idFacultad)));

        return "redirect:/universidades";
    }

    // Eliminar carrera
    @GetMapping("/carreras/eliminar")
    public String eliminarCarrera(
            @RequestParam Integer id,
            HttpSession session) {

        Universidad universidad = universidadDeCarrera(id);
        alcance.exigir(session, universidad);
        String descripcion = carreraRepository.findById(id).map(CarreraController::describir).orElse("");

        carreraService.eliminarCarrera(id);
        auditoria.registrar(Accion.ELIMINAR, AuditoriaService.CARRERA, id, descripcion, idDe(universidad));

        return "redirect:/universidades";
    }

    static String describir(Carrera c) {
        return c.getNombre() + " · " + c.getGrado() + " · " + c.getModalidad() + " · " + c.getEstado()
                + (c.getFacultad() != null ? " · " + c.getFacultad().getNombre() : "");
    }

    private static Integer idDe(Universidad u) {
        return u != null ? u.getIdUniversidad() : null;
    }

    private static Universidad universidadDe(Carrera c) {
        return c.getFacultad() != null ? c.getFacultad().getUniversidad() : null;
    }

    private Universidad universidadDeCarrera(Integer idCarrera) {
        return carreraRepository.findById(idCarrera).map(CarreraController::universidadDe).orElse(null);
    }

    private Universidad universidadDeFacultad(Integer idFacultad) {
        return facultadRepository.findById(idFacultad).map(Facultad::getUniversidad).orElse(null);
    }
}
