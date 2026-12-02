package com.example.proyecto.service;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.example.proyecto.entity.Graduado;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.GraduadoRepository;
import com.example.proyecto.repository.UsuarioRepository;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.seguridad.ContrasenaService;
import com.example.proyecto.seguridad.Roles;

/**
 * Cuentas de usuario. Reglas por rol:
 *  - Administrador General: sin universidad.
 *  - Administrador Local, Secretario y Rector: universidad obligatoria (el Rector también facultad).
 *  - Graduado: se vincula por documento a su registro y toma la universidad de ese registro.
 * Desde la pantalla de Usuarios el administrador escribe la contraseña inicial; queda
 * como temporal y el usuario debe cambiarla en Perfil en su primer inicio de sesión.
 */
@Service
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final UniversidadRepository universidadRepository;
    private final ContrasenaService contrasenaService;
    private final GraduadoRepository graduadoRepository;

    public static final String ROL_GRADUADO = Roles.GRADUADO;

    public UsuarioService(UsuarioRepository usuarioRepository, UniversidadRepository universidadRepository,
                          ContrasenaService contrasenaService, GraduadoRepository graduadoRepository) {
        this.usuarioRepository = usuarioRepository;
        this.universidadRepository = universidadRepository;
        this.contrasenaService = contrasenaService;
        this.graduadoRepository = graduadoRepository;
    }

    public List<Usuario> listarUsuarios() {
        return usuarioRepository.findAll();
    }

    /**
     * Crea una cuenta desde la pantalla de Usuarios con la contraseña que escribe el
     * administrador. Se guarda solo su hash y queda marcada para cambiarla en el primer inicio.
     * universidadPermitida != null: el que crea es un Administrador Local y la cuenta
     * queda en su universidad (también la de un Graduado).
     */
    public Usuario crearCuenta(Usuario usuario, String clave, String documentoGraduado, Integer universidadPermitida) {
        prepararRol(usuario, documentoGraduado, null, universidadPermitida);
        validarCorreoUnico(usuario.getCorreo(), null);
        validarClave(clave);
        usuario.setPassword(contrasenaService.cifrar(clave));
        usuario.setDebeCambiarClave(true);
        return usuarioRepository.save(usuario);
    }

    private static void validarClave(String clave) {
        String error = ContrasenaService.errorEnNueva(clave);
        if (error != null) {
            throw new IllegalArgumentException(error.replace("La nueva contraseña", "La contraseña"));
        }
    }

    public Usuario guardar(Usuario usuario) {
        return guardar(usuario, null);
    }

    /**
     * Crea un usuario con la contraseña indicada (datos iniciales y pruebas).
     * Si el rol es Graduado, se vincula al graduado con ese documento.
     */
    public Usuario guardar(Usuario usuario, String documentoGraduado) {
        prepararRol(usuario, documentoGraduado, null, null);
        // Sprint 8: nunca se guarda la contraseña en texto plano
        usuario.setPassword(contrasenaService.cifrar(usuario.getPassword()));
        return usuarioRepository.save(usuario);
    }

    /** Ajusta universidad, facultad y graduado según el rol, y valida lo obligatorio. */
    private void prepararRol(Usuario usuario, String documentoGraduado, Integer idUsuarioActual,
                             Integer universidadPermitida) {
        String rol = usuario.getRol();
        if (!Roles.TODOS.contains(rol)) {
            throw new IllegalArgumentException("Rol no válido.");
        }
        if (Roles.GRADUADO.equals(rol)) {
            Graduado graduado = graduadoParaCuenta(documentoGraduado, idUsuarioActual);
            if (universidadPermitida != null && (graduado.getUniversidad() == null
                    || !universidadPermitida.equals(graduado.getUniversidad().getIdUniversidad()))) {
                throw new IllegalArgumentException("Ese graduado no pertenece a su universidad.");
            }
            usuario.setGraduado(graduado);
            usuario.setUniversidad(graduado.getUniversidad());
            usuario.setFacultad(null);
            return;
        }
        usuario.setGraduado(null);
        if (Roles.local(rol)) {
            if (universidadPermitida != null) {
                usuario.setUniversidad(universidadRepository.findById(universidadPermitida)
                        .orElseThrow(() -> new IllegalArgumentException("Universidad no encontrada")));
            }
            if (usuario.getUniversidad() == null) {
                throw new IllegalArgumentException("Seleccione la universidad del " + rol + ".");
            }
            if (!Roles.RECTOR.equals(rol)) {
                usuario.setFacultad(null);
            }
        } else {
            // Administrador General: administra la plataforma, no pertenece a una universidad
            usuario.setUniversidad(null);
            usuario.setFacultad(null);
        }
    }

    private void validarCorreoUnico(String correo, Integer idUsuarioActual) {
        if (correo == null || correo.isBlank()) {
            throw new IllegalArgumentException("El correo es obligatorio.");
        }
        boolean usado = usuarioRepository.findAll().stream()
                .anyMatch(u -> correo.trim().equalsIgnoreCase(u.getCorreo())
                        && !Objects.equals(u.getidUsuario(), idUsuarioActual));
        if (usado) {
            throw new IllegalArgumentException("Ya existe una cuenta con el correo " + correo.trim() + ".");
        }
    }

    /**
     * Portal del graduado: busca el graduado por documento y comprueba que
     * no tenga ya otra cuenta (un graduado = una cuenta).
     */
    private Graduado graduadoParaCuenta(String documento, Integer idUsuarioActual) {
        if (documento == null || documento.isBlank()) {
            throw new IllegalArgumentException("Para el rol Graduado escriba el documento del graduado.");
        }
        Graduado graduado = graduadoRepository.findByDocumento(documento.trim())
                .orElseThrow(() -> new IllegalArgumentException(
                        "No hay ningún graduado registrado con el documento " + documento.trim() + "."));
        usuarioRepository.findByGraduado_IdGraduado(graduado.getIdGraduado())
                .filter(otro -> !otro.getidUsuario().equals(idUsuarioActual))
                .ifPresent(otro -> {
                    throw new IllegalArgumentException("Ese graduado ya tiene una cuenta (" + otro.getCorreo() + ").");
                });
        return graduado;
    }

    public void editarUsuario(Integer idUsuario, String nombre, String correo,
            String password, String rol, String estado,
            Integer idUniversidad, String facultad) {
        editarUsuario(idUsuario, nombre, correo, password, rol, estado, idUniversidad, facultad, null);
    }

    public void editarUsuario(Integer idUsuario, String nombre, String correo,
            String password, String rol, String estado,
            Integer idUniversidad, String facultad, String documentoGraduado) {
        editarUsuario(idUsuario, nombre, correo, password, rol, estado, idUniversidad, facultad, documentoGraduado, null);
    }

    /**
     * Edita una cuenta. Si el administrador escribe una contraseña nueva, se cambia y
     * el usuario deberá reemplazarla en su próximo inicio de sesión; vacía = se conserva.
     */
    public void editarUsuario(Integer idUsuario, String nombre, String correo,
            String password, String rol, String estado,
            Integer idUniversidad, String facultad, String documentoGraduado, Integer universidadPermitida) {

        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));

        validarCorreoUnico(correo, idUsuario);
        usuario.setNombre(nombre);
        usuario.setCorreo(correo);
        if (password != null && !password.isBlank()) {
            validarClave(password);
            usuario.setPassword(contrasenaService.cifrar(password));
            usuario.setDebeCambiarClave(true);
        }
        usuario.setRol(rol);
        usuario.setEstado(estado);

        // Si no se envía una universidad se conserva la que ya tenía
        if (idUniversidad != null && Roles.local(rol)) {
            Universidad universidad = universidadRepository.findById(idUniversidad)
                    .orElseThrow(() -> new IllegalArgumentException("Universidad no encontrada"));
            usuario.setUniversidad(universidad);
        }
        if (Roles.RECTOR.equals(rol)) {
            usuario.setFacultad(facultad);
        }
        prepararRol(usuario, documentoGraduado, idUsuario, universidadPermitida);

        usuarioRepository.save(usuario);
    }

    public void eliminarUsuario(Integer idUsuario) {
        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
        usuarioRepository.delete(usuario);
    }
}
