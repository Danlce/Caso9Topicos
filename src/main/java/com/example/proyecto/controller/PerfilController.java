package com.example.proyecto.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.example.proyecto.auditoria.Auditoria.Accion;
import com.example.proyecto.auditoria.AuditoriaService;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.UsuarioRepository;
import com.example.proyecto.seguridad.ContrasenaService;

import jakarta.servlet.http.HttpSession;

/**
 * Perfil: disponible para todos los roles. Muestra los datos de la cuenta,
 * permite cambiar la contraseña y es el único lugar para cerrar sesión.
 * Con una contraseña temporal, AccesoInterceptor solo deja usar esta pantalla.
 */
@Controller
public class PerfilController {

    private final UsuarioRepository usuarioRepository;
    private final ContrasenaService contrasenaService;
    private final AuditoriaService auditoria;

    public PerfilController(UsuarioRepository usuarioRepository, ContrasenaService contrasenaService,
                            AuditoriaService auditoria) {
        this.usuarioRepository = usuarioRepository;
        this.contrasenaService = contrasenaService;
        this.auditoria = auditoria;
    }

    @GetMapping("/perfil")
    public String perfil(HttpSession session, Model model) {
        Usuario u = cuenta(session);
        if (u == null) {
            session.invalidate();
            return "redirect:/login";
        }
        model.addAttribute("cuenta", u);
        model.addAttribute("debeCambiarClave", u.isDebeCambiarClave());
        model.addAttribute("largoMinimo", ContrasenaService.LARGO_MINIMO);
        return "perfil";
    }

    @PostMapping("/perfil/clave")
    public String cambiarClave(@RequestParam String actual,
                               @RequestParam String nueva,
                               @RequestParam String confirmacion,
                               HttpSession session,
                               RedirectAttributes redirect) {
        Usuario u = cuenta(session);
        if (u == null) {
            session.invalidate();
            return "redirect:/login";
        }
        String error = null;
        if (!contrasenaService.coincide(actual, u.getPassword())) {
            error = "La contraseña actual no es correcta.";
        } else if (!nueva.equals(confirmacion)) {
            error = "La nueva contraseña y su confirmación no coinciden.";
        } else if (nueva.equals(actual)) {
            error = "La nueva contraseña debe ser distinta de la actual.";
        } else {
            error = ContrasenaService.errorEnNueva(nueva);
        }
        if (error != null) {
            redirect.addFlashAttribute("errorClave", error);
            return "redirect:/perfil";
        }

        u.setPassword(contrasenaService.cifrar(nueva));
        u.setDebeCambiarClave(false);
        usuarioRepository.save(u);
        session.removeAttribute("debeCambiarClave");
        auditoria.registrar(Accion.MODIFICAR, AuditoriaService.USUARIO, u.getidUsuario(),
                u.getCorreo() + " cambió su contraseña");
        redirect.addFlashAttribute("mensajeClave", "Contraseña actualizada.");
        return "redirect:/perfil";
    }

    private Usuario cuenta(HttpSession session) {
        Object id = session.getAttribute("usuarioId");
        return id instanceof Integer idUsuario ? usuarioRepository.findById(idUsuario).orElse(null) : null;
    }
}
