package com.example.proyecto.controller;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.example.proyecto.entity.Carrera;
import com.example.proyecto.entity.Facultad;
import com.example.proyecto.entity.Graduado;
import com.example.proyecto.entity.Titulo;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.CarreraRepository;
import com.example.proyecto.repository.FacultadRepository;
import com.example.proyecto.repository.GraduadoRepository;
import com.example.proyecto.repository.TituloRepository;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.repository.UsuarioRepository;
import com.example.proyecto.seguridad.AlcanceUniversidad;
import com.example.proyecto.seguridad.Roles;

import jakarta.servlet.http.HttpSession;

/**
 * Estadísticas según el rol (AccesoInterceptor deja entrar solo a los dos administradores):
 * <ul>
 *   <li><b>Administrador General:</b> totales de la plataforma y de cada universidad
 *       (universidades, facultades, carreras, graduados y usuarios). No incluye nada de
 *       títulos: la emisión de títulos excede lo que debe ver.</li>
 *   <li><b>Administrador Local:</b> solo la información de su universidad, incluida la
 *       emisión de títulos (por estado, por carrera y por año).</li>
 * </ul>
 */
@Controller
public class EstadisticasController {

    static final List<String> ESTADOS = List.of("Pendiente", "Devuelto", "Firmado", "Emitido", "Anulado");

    private final UniversidadRepository universidadRepository;
    private final FacultadRepository facultadRepository;
    private final CarreraRepository carreraRepository;
    private final GraduadoRepository graduadoRepository;
    private final TituloRepository tituloRepository;
    private final UsuarioRepository usuarioRepository;
    private final AlcanceUniversidad alcance;

    public EstadisticasController(UniversidadRepository universidadRepository, FacultadRepository facultadRepository,
                                  CarreraRepository carreraRepository, GraduadoRepository graduadoRepository,
                                  TituloRepository tituloRepository, UsuarioRepository usuarioRepository,
                                  AlcanceUniversidad alcance) {
        this.universidadRepository = universidadRepository;
        this.facultadRepository = facultadRepository;
        this.carreraRepository = carreraRepository;
        this.graduadoRepository = graduadoRepository;
        this.tituloRepository = tituloRepository;
        this.usuarioRepository = usuarioRepository;
        this.alcance = alcance;
    }

    /** Totales de una universidad (o de toda la plataforma en la fila final). Sin datos de títulos. */
    public record Fila(String universidad, String estado, long facultades, long carreras, long graduados,
                       long usuarios) {}

    @GetMapping("/estadisticas")
    public String estadisticas(Model model, HttpSession session) {
        if (Roles.es((String) session.getAttribute("tipoUsuario"), Roles.ADMIN_LOCAL)) {
            return estadisticasDeMiUniversidad(model, session);
        }
        return estadisticasGenerales(model);
    }

    // ------------------------------------------------------------ Administrador General

    private String estadisticasGenerales(Model model) {
        List<Facultad> facultades = facultadRepository.findAll();
        List<Carrera> carreras = carreraRepository.findAll();
        List<Graduado> graduados = graduadoRepository.findAll();
        List<Usuario> usuarios = usuarioRepository.findAll();

        List<Fila> filas = new ArrayList<>();
        for (Universidad u : universidadRepository.findAll()) {
            Integer id = u.getIdUniversidad();
            filas.add(new Fila(u.getNombre(), u.getEstado(),
                    facultades.stream().filter(f -> de(f.getUniversidad(), id)).count(),
                    carreras.stream().filter(c -> c.getFacultad() != null && de(c.getFacultad().getUniversidad(), id)).count(),
                    graduados.stream().filter(g -> de(g.getUniversidad(), id)).count(),
                    usuarios.stream().filter(x -> de(x.getUniversidad(), id)).count()));
        }

        Map<String, Long> usuariosPorRol = new LinkedHashMap<>();
        Roles.TODOS.forEach(r -> usuariosPorRol.put(r, usuarios.stream().filter(x -> r.equals(x.getRol())).count()));

        model.addAttribute("filas", filas);
        model.addAttribute("total", new Fila("Total de la plataforma", "",
                facultades.size(), carreras.size(), graduados.size(), usuarios.size()));
        model.addAttribute("universidadesActivas", filas.stream().filter(f -> "Activa".equalsIgnoreCase(f.estado())).count());
        model.addAttribute("universidadesInactivas", filas.stream().filter(f -> !"Activa".equalsIgnoreCase(f.estado())).count());
        model.addAttribute("usuariosPorRol", usuariosPorRol);
        return "estadisticas";
    }

    // ------------------------------------------------------------ Administrador Local

    private String estadisticasDeMiUniversidad(Model model, HttpSession session) {
        Integer idUniversidad = alcance.universidadDe(session);
        Universidad universidad = idUniversidad == null ? null
                : universidadRepository.findById(idUniversidad).orElse(null);
        model.addAttribute("universidad", universidad);
        model.addAttribute("estados", ESTADOS);
        if (universidad == null) {
            return "estadisticas_local";
        }

        // Todo se filtra por la universidad de la cuenta: nunca se mezclan datos de otras
        List<Facultad> facultades = facultadRepository.findAll().stream()
                .filter(f -> de(f.getUniversidad(), idUniversidad)).toList();
        List<Carrera> carreras = carreraRepository.findAll().stream()
                .filter(c -> c.getFacultad() != null && de(c.getFacultad().getUniversidad(), idUniversidad)).toList();
        long graduados = graduadoRepository.findAll().stream()
                .filter(g -> de(g.getUniversidad(), idUniversidad)).count();
        List<Usuario> usuarios = usuarioRepository.findAll().stream()
                .filter(x -> de(x.getUniversidad(), idUniversidad)).toList();
        List<Titulo> titulos = tituloRepository.findAll().stream()
                .filter(t -> de(t.getUniversidad(), idUniversidad)).toList();

        model.addAttribute("totalFacultades", facultades.size());
        model.addAttribute("totalCarreras", carreras.size());
        model.addAttribute("carrerasActivas", carreras.stream().filter(c -> "Activa".equalsIgnoreCase(c.getEstado())).count());
        model.addAttribute("totalGraduados", graduados);
        model.addAttribute("totalUsuarios", usuarios.size());

        // Un Administrador General no pertenece a ninguna universidad: no se lista entre los roles
        Map<String, Long> usuariosPorRol = new LinkedHashMap<>();
        Roles.TODOS.stream().filter(r -> !Roles.ADMIN_GENERAL.equals(r))
                .forEach(r -> usuariosPorRol.put(r, usuarios.stream().filter(x -> r.equals(x.getRol())).count()));
        model.addAttribute("usuariosPorRol", usuariosPorRol);

        // Emisión de títulos de la universidad
        Map<String, Long> porEstado = new LinkedHashMap<>();
        ESTADOS.forEach(e -> porEstado.put(e, titulos.stream().filter(t -> e.equalsIgnoreCase(t.getEstado())).count()));
        model.addAttribute("totalTitulos", titulos.size());
        model.addAttribute("titulosPorEstado", porEstado);
        model.addAttribute("titulosVigentes", porEstado.get("Firmado") + porEstado.get("Emitido"));
        model.addAttribute("titulosEnProceso", porEstado.get("Pendiente") + porEstado.get("Devuelto"));

        // Por carrera (de mayor a menor)
        Map<String, Long> porCarrera = new LinkedHashMap<>();
        titulos.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        t -> t.getCarrera() == null || t.getCarrera().isBlank() ? "Sin carrera" : t.getCarrera().trim(),
                        java.util.stream.Collectors.counting()))
                .entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey(String.CASE_INSENSITIVE_ORDER)))
                .forEach(e -> porCarrera.put(e.getKey(), e.getValue()));
        model.addAttribute("titulosPorCarrera", porCarrera);
        model.addAttribute("maxPorCarrera", porCarrera.values().stream().mapToLong(Long::longValue).max().orElse(0));

        // Por año de emisión (la fecha se guarda como texto aaaa-mm-dd)
        Map<String, Long> porAnio = new TreeMap<>();
        titulos.forEach(t -> porAnio.merge(anioDe(t.getFecha_emision()), 1L, Long::sum));
        model.addAttribute("titulosPorAnio", porAnio);
        model.addAttribute("maxPorAnio", porAnio.values().stream().mapToLong(Long::longValue).max().orElse(0));
        return "estadisticas_local";
    }

    private static String anioDe(String fechaEmision) {
        if (fechaEmision != null && fechaEmision.length() >= 4 && fechaEmision.substring(0, 4).chars().allMatch(Character::isDigit)) {
            return fechaEmision.substring(0, 4);
        }
        return "Sin fecha";
    }

    private static boolean de(Universidad u, Integer id) {
        return u != null && Objects.equals(u.getIdUniversidad(), id);
    }
}
