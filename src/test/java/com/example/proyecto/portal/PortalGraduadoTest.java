package com.example.proyecto.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;

import com.example.proyecto.entity.Graduado;
import com.example.proyecto.entity.Titulo;
import com.example.proyecto.entity.Usuario;

/**
 * HU – Portal del graduado. Un test por criterio de aceptación.
 * Cristina (graduada de la base) tiene títulos Firmado, Pendiente y Anulado;
 * Luis es otro graduado con su propio título Firmado.
 */
class PortalGraduadoTest extends PruebaPortalBase {

    private Titulo tituloDeLuis;
    private Usuario cuentaCristina, cuentaLuis;

    @BeforeEach
    void prepararGraduados() throws Exception {
        Graduado luis = new Graduado();
        luis.setNombre("Luis Pérez");
        luis.setDocumento("4-555-1234");
        luis.setCarrera("Ingeniería de Software");
        luis.setFecha_graduacion(java.time.LocalDate.of(2025, 12, 15));
        luis.setUniversidad(utp);
        luis = graduadoRepository.save(luis);

        tituloDeLuis = new Titulo();
        tituloDeLuis.setGraduado(luis);
        tituloDeLuis.setUniversidad(utp);
        tituloDeLuis.setCarrera("Ingeniería de Software");
        tituloDeLuis.setFecha_emision("2025-12-20");
        tituloDeLuis.setEstado("Firmado");
        tituloDeLuis.setCodigo_verificacion("11112222333344445555666677778888");
        tituloDeLuis.setFirma(firmaPng());
        tituloDeLuis.setRector(rector);
        tituloDeLuis = tituloRepository.save(tituloDeLuis);

        cuentaCristina = cuenta("Cristina Jordán", "cristina@prueba.test", DOCUMENTO);
        cuentaLuis = cuenta("Luis Pérez", "luis@prueba.test", "4-555-1234");
    }

    private Usuario cuenta(String nombre, String correo, String documento) {
        Usuario u = new Usuario();
        u.setNombre(nombre);
        u.setCorreo(correo);
        u.setPassword(CLAVE);
        u.setRol("Graduado");
        u.setEstado("Activo");
        return usuarioService.guardar(u, documento);
    }

    private MockHttpSession entrar(String correo) throws Exception {
        MvcResult r = mvc.perform(post("/login").param("correo", correo).param("password", CLAVE))
                .andExpect(redirectedUrl("/mi-portal"))
                .andReturn();
        return (MockHttpSession) r.getRequest().getSession(false);
    }

    @Test
    @DisplayName("1. El graduado inicia sesión y llega a su portal")
    void iniciaSesion() throws Exception {
        mvc.perform(post("/login").param("correo", "cristina@prueba.test").param("password", CLAVE))
                .andExpect(redirectedUrl("/mi-portal"))
                .andExpect(request().sessionAttribute("tipoUsuario", "Graduado"))
                .andExpect(request().sessionAttribute("graduadoId", cristina.getIdGraduado()));
        mvc.perform(post("/login").param("correo", "cristina@prueba.test").param("password", "otra"))
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    @DisplayName("2 y 3. Solo ve sus títulos, cada uno con su estado")
    @SuppressWarnings("unchecked")
    void soloSusTitulosConEstado() throws Exception {
        MvcResult r = mvc.perform(get("/mi-portal").session(entrar("cristina@prueba.test")))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("titulos"))
                .andReturn();
        List<Titulo> titulos = (List<Titulo>) r.getModelAndView().getModel().get("titulos");
        assertThat(titulos).extracting(Titulo::getCodigo_verificacion)
                .containsExactlyInAnyOrder(firmado.getCodigo_verificacion(), pendiente.getCodigo_verificacion(),
                        anulado.getCodigo_verificacion())
                .doesNotContain(tituloDeLuis.getCodigo_verificacion());
        assertThat(titulos).extracting(Titulo::getEstado)
                .containsExactlyInAnyOrder("Firmado", "Pendiente", "Anulado");
    }

    @Test
    @DisplayName("4. Descarga el PDF de su título firmado; los pendientes o anulados no se descargan")
    void descargaPdf() throws Exception {
        MockHttpSession s = entrar("cristina@prueba.test");
        byte[] pdf = mvc.perform(get("/mi-portal/titulos/" + firmado.getIdTitulo() + "/pdf").session(s))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        mvc.perform(get("/mi-portal/titulos/" + pendiente.getIdTitulo() + "/pdf").session(s))
                .andExpect(status().isConflict());
        mvc.perform(get("/mi-portal/titulos/" + anulado.getIdTitulo() + "/pdf").session(s))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("4b. «Ver título» muestra el PDF firmado dentro del portal (inline, incrustable solo en el mismo sitio)")
    void verTituloEnElPortal() throws Exception {
        MockHttpSession s = entrar("cristina@prueba.test");
        mvc.perform(get("/mi-portal/titulos/" + firmado.getIdTitulo() + "/ver").session(s))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("Content-Disposition", org.hamcrest.Matchers.startsWith("inline")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
                        .string("X-Frame-Options", "SAMEORIGIN"));
        // Pendiente o de otro graduado: no se muestra
        mvc.perform(get("/mi-portal/titulos/" + pendiente.getIdTitulo() + "/ver").session(s))
                .andExpect(status().isConflict());
        mvc.perform(get("/mi-portal/titulos/" + tituloDeLuis.getIdTitulo() + "/ver").session(s))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Gestión de graduados: la tabla recibe el correo de la cuenta de cada graduado")
    @SuppressWarnings("unchecked")
    void gestionMuestraCorreo() throws Exception {
        MvcResult r = mvc.perform(get("/graduados").session(sesion(secretario)))
                .andExpect(status().isOk())
                .andReturn();
        java.util.Map<Integer, String> correos =
                (java.util.Map<Integer, String>) r.getModelAndView().getModel().get("correos");
        assertThat(correos).containsEntry(cristina.getIdGraduado(), "cristina@prueba.test");
    }

    @Test
    @DisplayName("5. No puede modificar, eliminar ni firmar títulos")
    void sinPermisosDeEscritura() throws Exception {
        MockHttpSession s = entrar("cristina@prueba.test");
        String id = pendiente.getIdTitulo().toString();
        mvc.perform(post("/titulos/firmar").session(s).param("idTitulo", id)).andExpect(status().isForbidden());
        mvc.perform(post("/titulos/editar").session(s).param("idTitulo", id)).andExpect(status().isForbidden());
        mvc.perform(post("/titulos/eliminar").session(s).param("id", id)).andExpect(status().isForbidden());
        mvc.perform(post("/titulos").session(s)).andExpect(status().isForbidden());
        mvc.perform(post("/graduados/editar").session(s)).andExpect(status().isForbidden());
        mvc.perform(post("/usuarios").session(s).param("nombre", "X").param("correo", "x@x.test")
                .param("password", "x").param("rol", "Administrador")).andExpect(status().isForbidden());
        // Tampoco ve las pantallas de gestión: vuelve a su portal
        mvc.perform(get("/titulos").session(s)).andExpect(redirectedUrl("/mi-portal"));
        mvc.perform(get("/home").session(s)).andExpect(redirectedUrl("/mi-portal"));
        assertThat(tituloRepository.findById(pendiente.getIdTitulo()).orElseThrow().getEstado()).isEqualTo("Pendiente");
        assertThat(usuarioRepository.findAll()).noneMatch(u -> "x@x.test".equals(u.getCorreo()));
    }

    @Test
    @DisplayName("6. No accede a los documentos de otro graduado")
    void noVeDocumentosAjenos() throws Exception {
        MockHttpSession s = entrar("cristina@prueba.test");
        // Por su portal: el título de Luis "no existe" para Cristina
        mvc.perform(get("/mi-portal/titulos/" + tituloDeLuis.getIdTitulo() + "/pdf").session(s))
                .andExpect(status().isNotFound());
        // Por la ruta del personal: bloqueada para el rol Graduado
        mvc.perform(get("/titulos/" + tituloDeLuis.getIdTitulo() + "/pdf").session(s))
                .andExpect(redirectedUrl("/mi-portal"));
        // Luis sí descarga el suyo
        mvc.perform(get("/mi-portal/titulos/" + tituloDeLuis.getIdTitulo() + "/pdf").session(entrar("luis@prueba.test")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Personal no usa el portal del graduado; cuentas mal vinculadas o inactivas se rechazan")
    void validacionesDeCuenta() throws Exception {
        mvc.perform(get("/mi-portal").session(sesion(admin))).andExpect(redirectedUrl("/home"));
        mvc.perform(get("/mi-portal")).andExpect(redirectedUrl("/"));

        Usuario sinGraduado = new Usuario();
        sinGraduado.setNombre("Sin graduado");
        sinGraduado.setCorreo("sin@prueba.test");
        sinGraduado.setPassword(CLAVE);
        sinGraduado.setRol("Graduado");
        assertThatThrownBy(() -> usuarioService.guardar(sinGraduado, "9-999-9999"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("No hay ningún graduado");

        Usuario duplicada = new Usuario();
        duplicada.setNombre("Otra cuenta");
        duplicada.setCorreo("otra@prueba.test");
        duplicada.setPassword(CLAVE);
        duplicada.setRol("Graduado");
        assertThatThrownBy(() -> usuarioService.guardar(duplicada, DOCUMENTO))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("ya tiene una cuenta");

        cuentaLuis.setEstado("Inactivo");
        usuarioRepository.save(cuentaLuis);
        mvc.perform(post("/login").param("correo", "luis@prueba.test").param("password", CLAVE))
                .andExpect(redirectedUrl("/login?error"));
        assertThat(cuentaCristina.getGraduado().getIdGraduado()).isEqualTo(cristina.getIdGraduado());
    }
}
