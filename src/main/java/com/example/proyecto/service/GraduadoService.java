package com.example.proyecto.service;

import java.time.LocalDate;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.proyecto.carga.LectorArchivoGraduados;
import com.example.proyecto.entity.Carrera;
import com.example.proyecto.entity.Graduado;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.CarreraRepository;
import com.example.proyecto.repository.GraduadoRepository;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.repository.UsuarioRepository;

@Service
public class GraduadoService {

    private final UniversidadRepository universidadRepository;
	private final GraduadoRepository graduadoRepository;
    private final CarreraRepository carreraRepository;
    private final UsuarioRepository usuarioRepository;
    private final CuentaGraduadoService cuentaGraduadoService;

    public GraduadoService(GraduadoRepository graduadoRepository, UniversidadRepository universidadRepository,
                           CarreraRepository carreraRepository, UsuarioRepository usuarioRepository,
                           CuentaGraduadoService cuentaGraduadoService) {
        this.graduadoRepository = graduadoRepository;
        this.universidadRepository = universidadRepository;
        this.carreraRepository = carreraRepository;
        this.usuarioRepository = usuarioRepository;
        this.cuentaGraduadoService = cuentaGraduadoService;
    }

    public List<Graduado> listarGraduados() {
        return graduadoRepository.findAll();
    }
    
    public Graduado guardar(Graduado graduado) {
        return graduadoRepository.save(graduado);
    }

    /**
     * Registra un graduado nuevo y le crea su cuenta del portal (correo y contraseña
     * generados a partir de su nombre). Todo en una transacción: si falla una cosa, no queda la otra.
     * La carrera debe estar registrada y activa en la universidad del graduado.
     */
    @Transactional
    public Usuario guardarConCuenta(Graduado graduado) {
        if (graduado.getUniversidad() == null) {
            throw new IllegalArgumentException("Seleccione la universidad del graduado.");
        }
        graduado.setCarrera(carreraDeUniversidad(graduado.getUniversidad().getIdUniversidad(), graduado.getCarrera(), true));
        Graduado guardado = graduadoRepository.save(graduado);
        return cuentaGraduadoService.crearCuenta(guardado);
    }

    /**
     * Comprueba que la carrera esté registrada en la universidad y devuelve su nombre oficial.
     * soloActivas = false permite una carrera inactiva (para no bloquear ediciones de datos antiguos).
     */
    public String carreraDeUniversidad(Integer idUniversidad, String nombre, boolean soloActivas) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("Seleccione la carrera del graduado.");
        }
        String buscado = LectorArchivoGraduados.normalizar(nombre);
        for (Carrera c : carreraRepository.findByFacultadUniversidadIdUniversidad(idUniversidad)) {
            if (LectorArchivoGraduados.normalizar(c.getNombre()).equals(buscado)) {
                if (soloActivas && !"Activa".equalsIgnoreCase(c.getEstado())) {
                    throw new IllegalArgumentException("La carrera '" + c.getNombre() + "' está inactiva.");
                }
                return c.getNombre();
            }
        }
        throw new IllegalArgumentException("La carrera '" + nombre.trim() + "' no está registrada en esa universidad.");
    }
    
    public Graduado editarGraduado(
            Integer idGraduado,
            String documento,
            String nombre,
            String carrera,
            Integer idUniversidad,
            LocalDate fechaGraduacion) {

        Graduado graduado = graduadoRepository
                .findById(idGraduado)
                .orElseThrow(() -> new RuntimeException("Graduado no encontrado"));

        Universidad universidad = universidadRepository
                .findById(idUniversidad)
                .orElseThrow(() -> new RuntimeException("Universidad no encontrada"));

        // Si no cambia ni la carrera ni la universidad se respeta lo guardado (puede ser un dato anterior)
        boolean sinCambio = graduado.getUniversidad() != null
                && graduado.getUniversidad().getIdUniversidad().equals(idUniversidad)
                && carrera != null && carrera.equals(graduado.getCarrera());
        String carreraFinal = sinCambio ? carrera : carreraDeUniversidad(idUniversidad, carrera, true);

        graduado.setDocumento(documento);
        graduado.setNombre(nombre);
        graduado.setCarrera(carreraFinal);
        graduado.setFecha_graduacion(fechaGraduacion);
        graduado.setUniversidad(universidad);

        Graduado guardado = graduadoRepository.save(graduado);

        // La cuenta del portal sigue a la universidad del graduado
        usuarioRepository.findByGraduado_IdGraduado(guardado.getIdGraduado()).ifPresent(cuenta -> {
            cuenta.setUniversidad(universidad);
            usuarioRepository.save(cuenta);
        });
        return guardado;
    }
    
    @Transactional
    public void eliminarGraduado(Integer idGraduado) {

        Graduado graduado = graduadoRepository
                .findById(idGraduado)
                .orElseThrow(() -> new RuntimeException("Graduado no encontrado"));

        // Su cuenta del portal depende del graduado: se elimina primero
        usuarioRepository.findByGraduado_IdGraduado(idGraduado).ifPresent(usuarioRepository::delete);
        usuarioRepository.flush();

        graduadoRepository.delete(graduado);
    }
}