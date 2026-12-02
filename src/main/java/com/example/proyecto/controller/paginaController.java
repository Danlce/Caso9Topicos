package com.example.proyecto.controller;

import java.util.Optional;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.UsuarioRepository;
import com.example.proyecto.seguridad.ContrasenaService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

@Controller
public class paginaController {

    private final UsuarioRepository usuarioRepository;
    private final ContrasenaService contrasenaService;

    public paginaController(UsuarioRepository usuarioRepository, ContrasenaService contrasenaService) {
        this.usuarioRepository = usuarioRepository;
        this.contrasenaService = contrasenaService;
    }

    // Página de bienvenida (antes no tenía ruta y "/" daba error)
    @GetMapping("/")
    public String inicio() {
        return "index";
    }

	@GetMapping("/home")
    public String home(HttpSession session) {

        if (session.getAttribute("usuarioId") == null) {
            return "redirect:/";
        }

        return "home";
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    /** Cierre de sesión. El único botón está en Perfil y envía un POST; el GET se conserva por compatibilidad. */
    @org.springframework.web.bind.annotation.RequestMapping(value = "/logout",
            method = {org.springframework.web.bind.annotation.RequestMethod.GET,
                      org.springframework.web.bind.annotation.RequestMethod.POST})
    public String cerrarSesion(HttpSession session) {

        session.invalidate();

        return "redirect:/login";
    }

    @PostMapping("/login")
    public String iniciarSesion(
            @RequestParam String correo,
            @RequestParam String password,
            HttpServletRequest request) {

        Optional<Usuario> usuario = usuarioRepository.findByCorreoAndEstado(correo, "Activo");

        // Sprint 8: la contraseña se compara contra el hash BCrypt
        if (usuario.isPresent() && contrasenaService.coincide(password, usuario.get().getPassword())) {

            Usuario u = usuario.get();

            // Portal del graduado: una cuenta Graduado sin graduado vinculado no puede entrar
            boolean esGraduado = com.example.proyecto.seguridad.Roles.GRADUADO.equals(u.getRol());
            if (esGraduado && u.getGraduado() == null) {
                return "redirect:/login?error";
            }

            // Contraseñas antiguas en texto plano: se convierten a BCrypt en el primer inicio de sesión
            if (!ContrasenaService.esBcrypt(u.getPassword())) {
                u.setPassword(contrasenaService.cifrar(password));
                usuarioRepository.save(u);
            }

            // Sesión nueva al autenticarse (evita la fijación de sesión)
            HttpSession anterior = request.getSession(false);
            if (anterior != null) {
                anterior.invalidate();
            }
            HttpSession session = request.getSession(true);

            // Guardamos información del usuario en la sesión
            session.setAttribute("usuarioId", u.getidUsuario());
            session.setAttribute("correo", u.getCorreo());
            session.setAttribute("tipoUsuario", u.getRol());

            if (esGraduado) {
                session.setAttribute("graduadoId", u.getGraduado().getIdGraduado());
            }

            // Contraseña temporal: primero debe elegir su contraseña en Perfil
            if (u.isDebeCambiarClave()) {
                session.setAttribute("debeCambiarClave", true);
                return "redirect:/perfil";
            }

            if (esGraduado) {
                return "redirect:/mi-portal";
            }

            return "redirect:/home";
        }

        return "redirect:/login?error";
    }

}
