
package com.example.proyecto.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.proyecto.seguridad.Roles;

import com.example.proyecto.entity.Facultad;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;

import com.example.proyecto.repository.FacultadRepository;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.repository.UsuarioRepository;

@Service
public class FacultadService {

    private final FacultadRepository facultadRepository;
    private final UniversidadRepository universidadRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioService usuarioService;

    public FacultadService(
            FacultadRepository facultadRepository,
            UniversidadRepository universidadRepository,
            UsuarioRepository usuarioRepository,
            UsuarioService usuarioService) {

        this.usuarioService = usuarioService;

        this.facultadRepository = facultadRepository;
        this.universidadRepository = universidadRepository;
        this.usuarioRepository = usuarioRepository;
    }

    // Listar todas las facultades
    public List<Facultad> listarFacultades() {
        return facultadRepository.findAll();
    }

    // Listar facultades de una universidad
    public List<Facultad> listarPorUniversidad(Integer idUniversidad) {
        return facultadRepository.findByUniversidadIdUniversidad(idUniversidad);
    }

    // Guardar facultad con rector obligatorio
    public Facultad guardarFacultad(
            String nombre,
            Integer idUniversidad,
            Integer idRector) {

        Universidad universidad = universidadRepository
                .findById(idUniversidad)
                .orElseThrow(() ->
                    new RuntimeException("Universidad no encontrada"));

        Usuario rector = usuarioRepository
                .findById(idRector)
                .orElseThrow(() ->
                    new RuntimeException("Rector no encontrado"));

        if (!"Rector".equalsIgnoreCase(rector.getRol())) {
            throw new IllegalArgumentException(
                "El usuario seleccionado no tiene el rol Rector");
        }

        Facultad facultad = new Facultad();
        facultad.setNombre(nombre);
        facultad.setUniversidad(universidad);
        facultad.setRector(rector);

        return facultadRepository.save(facultad);
    }

    /** Facultad nueva con su Rector, que se crea en el mismo paso (y en la misma transacción). */
    public record FacultadConRector(Facultad facultad, Usuario rector) {}

    /**
     * Crea la cuenta del Rector (en la universidad de la facultad, con la contraseña
     * inicial que escribe el Administrador Local) y la facultad asignada a él.
     * Si algo falla, no queda ni la cuenta ni la facultad.
     */
    @Transactional
    public FacultadConRector guardarFacultadConNuevoRector(String nombre, Integer idUniversidad,
                                                          String rectorNombre, String rectorCorreo, String rectorClave) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre de la facultad es obligatorio.");
        }
        if (rectorNombre == null || rectorNombre.isBlank() || rectorCorreo == null || rectorCorreo.isBlank()) {
            throw new IllegalArgumentException("Indique el nombre y el correo del nuevo Rector.");
        }
        Universidad universidad = universidadRepository.findById(idUniversidad)
                .orElseThrow(() -> new IllegalArgumentException("Universidad no encontrada"));

        Usuario rector = new Usuario();
        rector.setNombre(rectorNombre.trim());
        rector.setCorreo(rectorCorreo.trim());
        rector.setRol(Roles.RECTOR);
        rector.setEstado("Activo");
        rector.setUniversidad(universidad);
        rector.setFacultad(nombre.trim());
        rector = usuarioService.crearCuenta(rector, rectorClave, null, null);

        Facultad facultad = new Facultad();
        facultad.setNombre(nombre.trim());
        facultad.setUniversidad(universidad);
        facultad.setRector(rector);
        return new FacultadConRector(facultadRepository.save(facultad), rector);
    }

    // Editar facultad conservando o cambiando su rector
    public void editarFacultad(
            Integer idFacultad,
            String nombre,
            Integer idUniversidad,
            Integer idRector) {

        Facultad facultad = facultadRepository
                .findById(idFacultad)
                .orElseThrow(() ->
                    new RuntimeException("Facultad no encontrada"));

        Universidad universidad = universidadRepository
                .findById(idUniversidad)
                .orElseThrow(() ->
                    new RuntimeException("Universidad no encontrada"));

        Usuario rector = usuarioRepository
                .findById(idRector)
                .orElseThrow(() ->
                    new RuntimeException("Rector no encontrado"));

        if (!"Rector".equalsIgnoreCase(rector.getRol())) {
            throw new IllegalArgumentException(
                "El usuario seleccionado no tiene el rol Rector");
        }

        facultad.setNombre(nombre);
        facultad.setUniversidad(universidad);
        facultad.setRector(rector);

        facultadRepository.save(facultad);
    }

    // Eliminar facultad
    public void eliminarFacultad(Integer idFacultad) {

        Facultad facultad = facultadRepository
                .findById(idFacultad)
                .orElseThrow(() ->
                    new RuntimeException("Facultad no encontrada"));

        facultadRepository.delete(facultad);
    }
}
