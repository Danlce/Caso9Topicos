package com.example.proyecto.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.example.proyecto.entity.Usuario;
import com.example.proyecto.seguridad.ContrasenaService;
import com.example.proyecto.service.TituloService;

/** SEC-S08: contraseñas, control de acceso por rol y cabeceras de seguridad. */
class SeguridadTest extends PruebaPortalBase {

    @Autowired TituloService tituloService;

    // ------------------------------------------------------------ contraseñas

    @Test
    @DisplayName("Las contraseñas se guardan con BCrypt, nunca en texto plano")
    void contrasenaCifrada() {
        String guardada = usuarioRepository.findById(admin.getidUsuario()).orElseThrow().getPassword();
        assertThat(guardada).isNotEqualTo(CLAVE).startsWith("$2");
        assertThat(ContrasenaService.esBcrypt(guardada)).isTrue();
    }

    @Test
    @DisplayName("Inicio de sesión: clave correcta entra, clave incorrecta no")
    void login() throws Exception {
        mvc.perform(post("/login").param("correo", "admin@prueba.test").param("password", CLAVE))
                .andExpect(redirectedUrl("/home"))
                .andExpect(request().sessionAttribute("tipoUsuario", "Administrador Local"));
        mvc.perform(post("/login").param("correo", "admin@prueba.test").param("password", "otra"))
                .andExpect(redirectedUrl("/login?error"));
        mvc.perform(post("/login").param("correo", "noexiste@prueba.test").param("password", CLAVE))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    @DisplayName("Contraseña heredada en texto plano: entra una vez y se convierte a BCrypt")
    void migracionDeContrasenaHeredada() throws Exception {
        Usuario viejo = new Usuario();
        viejo.setNombre("Usuario Antiguo");
        viejo.setCorreo("antiguo@prueba.test");
        viejo.setPassword("123456"); // como estaban los datos antes del Sprint 8
        viejo.setRol("Secretario");
        viejo.setEstado("Activo");
        viejo = usuarioRepository.save(viejo);

        mvc.perform(post("/login").param("correo", "antiguo@prueba.test").param("password", "123456"))
                .andExpect(redirectedUrl("/home"));
        assertThat(ContrasenaService.esBcrypt(usuarioRepository.findById(viejo.getidUsuario()).orElseThrow().getPassword()))
                .isTrue();
    }

    @Test
    @DisplayName("Editar usuario sin escribir contraseña conserva la actual")
    void editarSinContrasena() {
        String antes = usuarioRepository.findById(secretario.getidUsuario()).orElseThrow().getPassword();
        usuarioService.editarUsuario(secretario.getidUsuario(), "Secretaria Editada", "secretario@prueba.test",
                "", "Secretario", "Activo", null, null);
        assertThat(usuarioRepository.findById(secretario.getidUsuario()).orElseThrow().getPassword()).isEqualTo(antes);

        usuarioService.editarUsuario(secretario.getidUsuario(), "Secretaria Editada", "secretario@prueba.test",
                "Nueva-Clave-2", "Secretario", "Activo", null, null);
        String despues = usuarioRepository.findById(secretario.getidUsuario()).orElseThrow().getPassword();
        assertThat(despues).isNotEqualTo(antes).isNotEqualTo("Nueva-Clave-2").startsWith("$2");
    }

    // ------------------------------------------------------------ control de acceso

    @Test
    @DisplayName("Sin sesión: las pantallas redirigen al inicio y las acciones responden 401")
    void sinSesion() throws Exception {
        mvc.perform(get("/titulos")).andExpect(redirectedUrl("/"));
        mvc.perform(post("/titulos/eliminar").param("id", firmado.getIdTitulo().toString()))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/usuarios").param("nombre", "X").param("correo", "x@x.test").param("password", "x")
                .param("rol", "Administrador")).andExpect(status().isUnauthorized());
        assertThat(tituloRepository.existsById(firmado.getIdTitulo())).isTrue();
    }

    @Test
    @DisplayName("Rector no puede eliminar títulos ni editar graduados; Secretario no puede crear usuarios")
    void permisosPorRol() throws Exception {
        mvc.perform(post("/titulos/eliminar").session(sesion(rector)).param("id", firmado.getIdTitulo().toString()))
                .andExpect(status().isForbidden());
        mvc.perform(post("/graduados/editar").session(sesion(rector))).andExpect(status().isForbidden());
        mvc.perform(post("/usuarios").session(sesion(secretario)).param("nombre", "Intruso")
                .param("correo", "intruso@prueba.test").param("password", "x").param("rol", "Administrador"))
                .andExpect(status().isForbidden());
        assertThat(usuarioRepository.findAll()).noneMatch(u -> "intruso@prueba.test".equals(u.getCorreo()));
        assertThat(tituloRepository.existsById(firmado.getIdTitulo())).isTrue();
    }

    @Test
    @DisplayName("Cabeceras de seguridad en las respuestas")
    void cabeceras() throws Exception {
        mvc.perform(get("/verificar"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "same-origin"));
    }

    @Test
    @DisplayName("Códigos de verificación aleatorios de 128 bits, sin repetirse")
    void codigosAleatorios() {
        Set<String> codigos = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            String c = tituloService.generarCodigoVerificacion();
            assertThat(c).matches("^[0-9A-F]{32}$");
            codigos.add(c);
        }
        assertThat(codigos).hasSize(2000);
    }
}
