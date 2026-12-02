package com.example.proyecto.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.proyecto.entity.Graduado;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.seguridad.Roles;

@Service
public class UniversidadService {

    private final UniversidadRepository universidadRepository;
    private final UsuarioService usuarioService;

    public UniversidadService(UniversidadRepository universidadRepository, UsuarioService usuarioService) {
        this.universidadRepository = universidadRepository;
        this.usuarioService = usuarioService;
    }

    /**
     * Administrador General: registra la universidad y su primer Administrador Local
     * en una sola transacción (si la cuenta no se puede crear, tampoco queda la universidad).
     * La contraseña inicial la escribe el Administrador General; el Administrador Local
     * deberá cambiarla en su primer inicio de sesión.
     */
    @Transactional
    public Usuario registrarConAdministrador(Universidad universidad, String adminNombre, String adminCorreo,
                                             String adminClave) {
        if (universidad.getNombre() == null || universidad.getNombre().isBlank()) {
            throw new IllegalArgumentException("El nombre de la universidad es obligatorio.");
        }
        if (adminNombre == null || adminNombre.isBlank() || adminCorreo == null || adminCorreo.isBlank()) {
            throw new IllegalArgumentException("Indique el nombre y el correo del Administrador Local de la universidad.");
        }
        universidad.setIdUniversidad(null);
        if (universidad.getEstado() == null || universidad.getEstado().isBlank()) {
            universidad.setEstado("Activa");
        }
        Universidad guardada = universidadRepository.save(universidad);

        Usuario admin = new Usuario();
        admin.setNombre(adminNombre.trim());
        admin.setCorreo(adminCorreo.trim());
        admin.setRol(Roles.ADMIN_LOCAL);
        admin.setEstado("Activo");
        admin.setUniversidad(guardada);
        return usuarioService.crearCuenta(admin, adminClave, null, null);
    }

    public List<Universidad> listarUniversidades() {
        return universidadRepository.findAll();
    }
    
    public Universidad guardar(Universidad universidad) {
        return universidadRepository.save(universidad);
    }
    
    public Universidad editarUniversidad(
            Integer idUniversidad,
            String nombre,
            String tipo,
            String direccion,
            String telefono,
            String correo,
            String estado) {

        Universidad universidad = universidadRepository
                .findById(idUniversidad)
                .orElseThrow(() ->
                        new RuntimeException("Universidad no encontrada"));

        universidad.setNombre(nombre);
        universidad.setTipo(tipo);
        universidad.setDireccion(direccion);
        universidad.setTelefono(telefono);
        universidad.setCorreo(correo);
        universidad.setEstado(estado);

        return universidadRepository.save(universidad);
    }
    
    public void eliminarUniversidad(Integer idUniversidad) {

        Universidad universidad = universidadRepository
                .findById(idUniversidad)
                .orElseThrow(() -> new IllegalArgumentException("Universidad no encontrada"));

        universidadRepository.delete(universidad);
        // Se fuerza la escritura aquí para que una restricción (facultades, usuarios) se informe enseguida
        universidadRepository.flush();
    }
}