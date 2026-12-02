package com.example.proyecto.controller;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.proyecto.auditoria.Auditoria.Accion;
import com.example.proyecto.auditoria.AuditoriaService;
import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.repository.UsuarioRepository;
import com.example.proyecto.seguridad.AlcanceUniversidad;
import com.example.proyecto.seguridad.Roles;
import com.example.proyecto.service.UniversidadService;
import com.example.proyecto.service.UsuarioService;

import jakarta.servlet.http.HttpSession;

/**
 * Usuarios. El Administrador General gestiona las cuentas de administración
 * (Administradores Generales y Locales); el Administrador Local, las cuentas de
 * su universidad (Administrador Local, Secretario, Rector y Graduado).
 * El administrador escribe la contraseña inicial; el usuario la cambia en Perfil en su primer inicio.
 */
@Controller
public class UsuarioController {

    private final UsuarioService usuarioService;
    private final UniversidadService universidadService;
    private final UsuarioRepository usuarioRepository;
    private final AuditoriaService auditoria;
    private final UniversidadRepository universidadRepository;
    private final AlcanceUniversidad alcance;

    public UsuarioController(
            UsuarioService usuarioService,
            UniversidadService universidadService,
            UsuarioRepository usuarioRepository,
            AuditoriaService auditoria,
            UniversidadRepository universidadRepository,
            AlcanceUniversidad alcance) {

        this.usuarioService = usuarioService;
        this.universidadService = universidadService;
        this.usuarioRepository = usuarioRepository;
        this.auditoria = auditoria;
        this.universidadRepository = universidadRepository;
        this.alcance = alcance;
    }

    /** Roles que puede asignar quien está en la sesión. */
    private static List<String> rolesAsignables(HttpSession session) {
        return Roles.es((String) session.getAttribute("tipoUsuario"), Roles.ADMIN_GENERAL)
                ? Roles.CREADOS_POR_ADMIN_GENERAL : Roles.CREADOS_POR_ADMIN_LOCAL;
    }

    /** ¿La cuenta está dentro de lo que administra quien está en la sesión? */
    private boolean administra(HttpSession session, Usuario u) {
        Integer propia = alcance.universidadDe(session);
        if (propia == null) {
            // Administrador General: solo cuentas de administración
            return Roles.CREADOS_POR_ADMIN_GENERAL.contains(u.getRol());
        }
        return u.getUniversidad() != null && propia.equals(u.getUniversidad().getIdUniversidad());
    }

    private Usuario cuentaAdministrada(HttpSession session, Integer idUsuario) {
        Usuario u = usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
        if (!administra(session, u)) {
            throw AlcanceUniversidad.prohibido();
        }
        return u;
    }

    @GetMapping("/usuarios")
    public String listarUsuarios(Model model, HttpSession session) {

        model.addAttribute("usuarios",
                usuarioService.listarUsuarios().stream().filter(u -> administra(session, u)).toList());
        model.addAttribute("universidades",
                alcance.filtrar(session, universidadService.listarUniversidades(), u -> u));
        model.addAttribute("rolesAsignables", rolesAsignables(session));
        return "usuarios";
    }

    @PostMapping("/usuarios")
    public String guardarUsuario(
            @ModelAttribute Usuario usuario,
            @RequestParam(required = false) String password,
            @RequestParam(required = false) String documentoGraduado,
            @RequestParam(required = false) Integer id_universidad,
            HttpSession session,
            RedirectAttributes redirect) {

        try {
            if (!rolesAsignables(session).contains(usuario.getRol())) {
                throw new IllegalArgumentException("Su rol no puede crear cuentas de " + usuario.getRol() + ".");
            }
            // Cuenta nueva: se ignora cualquier id enviado (no se puede sobrescribir otra cuenta)
            usuario.setidUsuario(null);
            usuario.setUniversidad(id_universidad == null ? null : universidad(id_universidad));

            Usuario creado = usuarioService.crearCuenta(usuario, password, documentoGraduado,
                    alcance.universidadDe(session));
            // Nunca se registra la contraseña en la auditoría
            auditoria.registrar(Accion.CREAR, AuditoriaService.USUARIO, creado.getidUsuario(), describir(creado),
                    idUniversidad(creado));
            redirect.addFlashAttribute("mensajeUsuario", "Cuenta creada para " + creado.getCorreo()
                    + ". Deberá cambiar la contraseña en su primer inicio de sesión.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("errorUsuario", e.getMessage());
        }

        return "redirect:/usuarios";
    }

    @PostMapping("/usuarios/editar")
    public String editarUsuario(
            @RequestParam Integer idUsuario,
            @RequestParam String nombre,
            @RequestParam String correo,
            @RequestParam(required = false) String password,
            @RequestParam String rol,
            @RequestParam String estado,
            @RequestParam(required = false) Integer id_universidad,
            @RequestParam(required = false) String facultad,
            @RequestParam(required = false) String documentoGraduado,
            HttpSession session,
            RedirectAttributes redirect) {

        try {
            Usuario actual = cuentaAdministrada(session, idUsuario);
            if (!rolesAsignables(session).contains(rol)) {
                throw new IllegalArgumentException("Su rol no puede asignar el rol " + rol + ".");
            }
            String antes = describir(actual);
            // Contraseña vacía = se conserva la actual
            usuarioService.editarUsuario(idUsuario, nombre, correo, password, rol, estado,
                    id_universidad, facultad, documentoGraduado, alcance.universidadDe(session));
            Usuario editado = usuarioRepository.findById(idUsuario).orElseThrow();
            String despues = describir(editado);
            boolean cambioClave = password != null && !password.isBlank();
            auditoria.registrar(Accion.MODIFICAR, AuditoriaService.USUARIO, idUsuario,
                    (antes.equals(despues) ? despues : "Antes: " + antes + " · Ahora: " + despues)
                            + (cambioClave ? " · Contraseña cambiada" : ""),
                    idUniversidad(editado));
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("errorUsuario", e.getMessage());
        }

        return "redirect:/usuarios";
    }

    @GetMapping("/usuarios/eliminar")
    public String eliminarUsuario(@RequestParam Integer id, HttpSession session, RedirectAttributes redirect) {

        Usuario u = cuentaAdministrada(session, id);
        if (Objects.equals(id, session.getAttribute("usuarioId"))) {
            redirect.addFlashAttribute("errorUsuario", "No puede eliminar su propia cuenta.");
            return "redirect:/usuarios";
        }
        String descripcion = describir(u);
        Integer universidad = idUniversidad(u);
        usuarioService.eliminarUsuario(id);
        auditoria.registrar(Accion.ELIMINAR, AuditoriaService.USUARIO, id, descripcion, universidad);

        return "redirect:/usuarios";
    }

    private Universidad universidad(Integer id) {
        return universidadRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Universidad no encontrada"));
    }

    private static Integer idUniversidad(Usuario u) {
        return u.getUniversidad() != null ? u.getUniversidad().getIdUniversidad() : null;
    }

    /** Texto que identifica al usuario en el historial (nunca la contraseña). */
    static String describir(Usuario u) {
        return u.getNombre() + " · " + u.getCorreo() + " · Rol " + u.getRol() + " · " + u.getEstado()
                + (u.getUniversidad() != null ? " · " + u.getUniversidad().getNombre() : "")
                + (u.getGraduado() != null ? " · Graduado doc. " + u.getGraduado().getDocumento() : "");
    }
}
