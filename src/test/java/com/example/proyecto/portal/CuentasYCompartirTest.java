package com.example.proyecto.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.example.proyecto.auditoria.Auditoria;
import com.example.proyecto.auditoria.Auditoria.Accion;
import com.example.proyecto.entity.Usuario;

/**
 * Contraseña inicial escrita por el administrador (cambio obligatorio en el primer
 * inicio), Perfil con cambio de contraseña, cierre de sesión único y enlaces públicos.
 */
class CuentasYCompartirTest extends PruebaPortalBase {

    private MockHttpSession entrar(String correo, String clave, String destino) throws Exception {
        return (MockHttpSession) mvc.perform(post("/login").param("correo", correo).param("password", clave))
                .andExpect(redirectedUrl(destino)).andReturn().getRequest().getSession();
    }

    // ------------------------------------------------------------ contraseña inicial

    @Test
    @DisplayName("Cuenta nueva: el administrador escribe la contraseña inicial y el usuario debe cambiarla")
    void contrasenaInicial() throws Exception {
        // Contraseña débil: no se crea la cuenta
        mvc.perform(post("/usuarios").session(sesion(admin))
                        .param("nombre", "Rosa Secretaria").param("correo", "rosa@prueba.test")
                        .param("password", "123").param("rol", "Secretario").param("estado", "Activo"))
                .andExpect(flash().attributeExists("errorUsuario"));
        assertThat(usuarioRepository.findAll()).noneMatch(u -> "rosa@prueba.test".equals(u.getCorreo()));

        mvc.perform(post("/usuarios").session(sesion(admin))
                        .param("nombre", "Rosa Secretaria").param("correo", "rosa@prueba.test")
                        .param("password", "Inicial-2026").param("rol", "Secretario").param("estado", "Activo"))
                .andExpect(flash().attributeExists("mensajeUsuario"));
        Usuario rosa = usuarioRepository.findAll().stream()
                .filter(u -> "rosa@prueba.test".equals(u.getCorreo())).findFirst().orElseThrow();
        assertThat(rosa.isDebeCambiarClave()).isTrue();
        assertThat(rosa.getPassword()).startsWith("$2"); // solo el hash BCrypt

        // Con la contraseña inicial solo puede usar Perfil hasta cambiarla
        MockHttpSession s = entrar("rosa@prueba.test", "Inicial-2026", "/perfil");
        mvc.perform(get("/titulos").session(s)).andExpect(redirectedUrl("/perfil"));
        mvc.perform(post("/titulos/eliminar").session(s).param("id", "1")).andExpect(status().isForbidden());

        mvc.perform(post("/perfil/clave").session(s).param("actual", "Inicial-2026")
                        .param("nueva", "Mi-Clave-Nueva-7").param("confirmacion", "Mi-Clave-Nueva-7"))
                .andExpect(flash().attributeExists("mensajeClave"));
        mvc.perform(get("/titulos").session(s)).andExpect(status().isOk());
        assertThat(usuarioRepository.findById(rosa.getidUsuario()).orElseThrow().isDebeCambiarClave()).isFalse();
        entrar("rosa@prueba.test", "Mi-Clave-Nueva-7", "/home");

        // La auditoría nunca guarda la contraseña
        List<Auditoria> h = auditoriaRepository.findByEntidadAndIdElementoOrderByFechaAscIdAuditoriaAsc(
                "Usuario", rosa.getidUsuario());
        assertThat(h).noneMatch(a -> a.getDetalle() != null
                && (a.getDetalle().contains("Inicial-2026") || a.getDetalle().contains("Mi-Clave-Nueva-7")));
    }

    @Test
    @DisplayName("Si el administrador cambia la contraseña, el usuario debe cambiarla al entrar")
    void administradorCambiaContrasena() throws Exception {
        mvc.perform(post("/usuarios/editar").session(sesion(admin))
                        .param("idUsuario", secretario.getidUsuario().toString()).param("nombre", "Secretaria Prueba")
                        .param("correo", "secretario@prueba.test").param("password", "Reinicio-2026")
                        .param("rol", "Secretario").param("estado", "Activo"))
                .andExpect(redirectedUrl("/usuarios"));
        mvc.perform(post("/login").param("correo", "secretario@prueba.test").param("password", CLAVE))
                .andExpect(redirectedUrl("/login?error"));
        entrar("secretario@prueba.test", "Reinicio-2026", "/perfil");

        // Sin contraseña en el formulario se conserva la actual
        mvc.perform(post("/usuarios/editar").session(sesion(admin))
                        .param("idUsuario", rector.getidUsuario().toString()).param("nombre", "Rectora Prueba")
                        .param("correo", "rector@prueba.test").param("password", "")
                        .param("rol", "Rector").param("estado", "Activo"))
                .andExpect(redirectedUrl("/usuarios"));
        entrar("rector@prueba.test", CLAVE, "/home");
    }

    // ------------------------------------------------------------ Perfil y cierre de sesión

    @Test
    @DisplayName("Perfil: valida la contraseña actual, la confirmación y las reglas")
    void cambioDeContrasena() throws Exception {
        MockHttpSession s = sesion(rector);
        mvc.perform(post("/perfil/clave").session(s).param("actual", "incorrecta")
                .param("nueva", "Clave-Buena-9").param("confirmacion", "Clave-Buena-9"))
                .andExpect(flash().attribute("errorClave", "La contraseña actual no es correcta."));
        mvc.perform(post("/perfil/clave").session(s).param("actual", CLAVE)
                .param("nueva", "Clave-Buena-9").param("confirmacion", "Otra-Distinta-9"))
                .andExpect(flash().attributeExists("errorClave"));
        mvc.perform(post("/perfil/clave").session(s).param("actual", CLAVE)
                .param("nueva", "corta").param("confirmacion", "corta"))
                .andExpect(flash().attributeExists("errorClave"));
        mvc.perform(post("/perfil/clave").session(s).param("actual", CLAVE)
                .param("nueva", "Clave-Buena-9").param("confirmacion", "Clave-Buena-9"))
                .andExpect(flash().attributeExists("mensajeClave"));
        entrar("rector@prueba.test", "Clave-Buena-9", "/home");
    }

    @Test
    @DisplayName("Cerrar sesión invalida la sesión")
    void cerrarSesion() throws Exception {
        MockHttpSession s = entrar("rector@prueba.test", CLAVE, "/home");
        mvc.perform(post("/logout").session(s)).andExpect(redirectedUrl("/login"));
        assertThat(s.isInvalid()).isTrue();
    }

    @Test
    @DisplayName("El único botón de cerrar sesión está en Perfil")
    void cerrarSesionSoloEnPerfil() throws IOException {
        Path vistas = Path.of("src/main/webapp/WEB-INF/views");
        try (Stream<Path> archivos = Files.walk(vistas)) {
            List<String> conLogout = archivos.filter(p -> p.toString().endsWith(".jsp") || p.toString().endsWith(".jspf"))
                    .filter(p -> {
                        try {
                            return Files.readString(p).contains("/logout");
                        } catch (IOException e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .map(p -> p.getFileName().toString()).toList();
            assertThat(conLogout).containsExactly("perfil.jsp");
        }
    }

    // ------------------------------------------------------------ compartir títulos

    private MockHttpSession sesionGraduado() throws Exception {
        Usuario u = new Usuario();
        u.setNombre("Cristina Jordán");
        u.setCorreo("cristina@prueba.test");
        u.setPassword(CLAVE);
        u.setRol("Graduado");
        u.setEstado("Activo");
        usuarioService.guardar(u, DOCUMENTO);
        return entrar("cristina@prueba.test", CLAVE, "/mi-portal");
    }

    @Test
    @DisplayName("Compartir: enlace público del título firmado; el PDF se descarga sin sesión y sin cambios")
    void compartirTitulo() throws Exception {
        MockHttpSession s = sesionGraduado();
        String enlace = com.jayway.jsonpath.JsonPath.read(
                mvc.perform(post("/mi-portal/titulos/" + firmado.getIdTitulo() + "/compartir").session(s))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.enlace").value("https://titulos.ejemplo.test/verificar/" + firmado.getCodigo_verificacion()))
                        .andReturn().getResponse().getContentAsString(), "$.enlace");
        assertThat(enlace).doesNotContain("/" + firmado.getIdTitulo() + "/"); // no expone el id interno

        // Pendiente o anulado: no se comparte
        mvc.perform(post("/mi-portal/titulos/" + pendiente.getIdTitulo() + "/compartir").session(s))
                .andExpect(status().isConflict());

        // Público, sin sesión: el mismo PDF guardado al emitir (misma huella)
        byte[] desdeEnlace = mvc.perform(get("/verificar/" + firmado.getCodigo_verificacion() + "/pdf"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Huella-SHA256"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(TituloPdfService.sha256(desdeEnlace))
                .isEqualTo(tituloPdfRepository.findById(firmado.getIdTitulo()).orElseThrow().getHashSha256());
        mvc.perform(get("/verificar/" + pendiente.getCodigo_verificacion() + "/pdf")).andExpect(status().isNotFound());
        // «Ver título» lo abre en el navegador; «Descargar PDF» lo descarga directamente
        mvc.perform(get("/verificar/" + firmado.getCodigo_verificacion() + "/pdf"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("inline")));
        mvc.perform(get("/verificar/" + firmado.getCodigo_verificacion() + "/pdf").param("descargar", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("attachment")));
        // El enlace es de solo lectura
        mvc.perform(post("/verificar/" + firmado.getCodigo_verificacion() + "/pdf")).andExpect(status().is4xxClientError());

        // La página del enlace (o del QR) verifica el título sin iniciar sesión
        mvc.perform(get("/verificar/" + firmado.getCodigo_verificacion())).andExpect(status().isOk());

        List<Accion> acciones = auditoriaRepository.findByEntidadAndIdElementoOrderByFechaAscIdAuditoriaAsc(
                "Título", firmado.getIdTitulo()).stream().map(Auditoria::getAccion).toList();
        assertThat(acciones).contains(Accion.COMPARTIR, Accion.DESCARGAR, Accion.VERIFICAR);
    }

    @Test
    @DisplayName("Un graduado no comparte títulos de otro graduado")
    void noCompartirAjeno() throws Exception {
        MockHttpSession s = sesionGraduado();
        com.example.proyecto.entity.Graduado otro = new com.example.proyecto.entity.Graduado();
        otro.setNombre("Otro Graduado");
        otro.setDocumento("9-999-9999");
        otro.setCarrera("Ingeniería de Software");
        otro.setFecha_graduacion(java.time.LocalDate.of(2025, 1, 1));
        otro.setUniversidad(utp);
        otro = graduadoRepository.save(otro);
        com.example.proyecto.entity.Titulo ajeno = new com.example.proyecto.entity.Titulo();
        ajeno.setGraduado(otro);
        ajeno.setUniversidad(utp);
        ajeno.setCarrera("Ingeniería de Software");
        ajeno.setFecha_emision("2025-02-01");
        ajeno.setEstado("Firmado");
        ajeno.setCodigo_verificacion("11112222333344445555666677778888");
        ajeno = tituloRepository.save(ajeno);
        mvc.perform(post("/mi-portal/titulos/" + ajeno.getIdTitulo() + "/compartir").session(s))
                .andExpect(status().isNotFound());
    }
}
