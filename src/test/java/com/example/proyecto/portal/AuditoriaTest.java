package com.example.proyecto.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Base64;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.example.proyecto.auditoria.Auditoria;
import com.example.proyecto.auditoria.Auditoria.Accion;
import com.example.proyecto.auditoria.AuditoriaService;
import com.example.proyecto.entity.Titulo;
import com.example.proyecto.entity.Usuario;

/** HU-09-01 – Historial de creación, modificación, firma y anulación, con usuario, fecha y elemento. */
class AuditoriaTest extends PruebaPortalBase {

    private List<Auditoria> historial(Integer idTitulo) {
        return auditoriaRepository.findByEntidadAndIdElementoOrderByFechaAscIdAuditoriaAsc(AuditoriaService.TITULO, idTitulo);
    }

    private void editar(MockHttpSession s, Titulo t, String carrera, String estado) throws Exception {
        mvc.perform(post("/titulos/editar").session(s)
                        .param("idTitulo", t.getIdTitulo().toString())
                        .param("idGraduado", cristina.getIdGraduado().toString())
                        .param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("carrera", carrera)
                        .param("fecha_emision", "2025-12-20")
                        .param("estado", estado))
                .andExpect(redirectedUrl("/titulos"));
    }

    @Test
    @DisplayName("Crear un título queda registrado con usuario, fecha y elemento")
    void creacion() throws Exception {
        mvc.perform(post("/titulos").session(sesion(secretario))
                        .param("idGraduado", cristina.getIdGraduado().toString())
                        .param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("carrera", "Ingeniería de Software")
                        .param("fecha_emision", "2026-11-29")
                        .param("estado", "Pendiente"))
                .andExpect(redirectedUrl("/titulos"));

        Auditoria a = auditoriaRepository.findAll().stream()
                .filter(x -> x.getAccion() == Accion.CREAR).findFirst().orElseThrow();
        assertThat(a.getEntidad()).isEqualTo(AuditoriaService.TITULO);
        assertThat(a.getIdElemento()).isNotNull();
        assertThat(tituloRepository.existsById(a.getIdElemento())).isTrue();
        assertThat(a.getUsuarioCorreo()).isEqualTo("secretario@prueba.test");
        assertThat(a.getUsuarioRol()).isEqualTo("Secretario");
        assertThat(a.getFecha()).isNotNull();
        assertThat(a.getDetalle()).contains("Cristina Jordán").contains("Pendiente");
    }

    @Test
    @DisplayName("Modificar y anular se distinguen, con el antes y el después")
    void modificacionYAnulacion() throws Exception {
        MockHttpSession s = sesion(secretario);
        editar(s, pendiente, "Ingeniería en Sistemas", "Pendiente");
        editar(s, pendiente, "Ingeniería en Sistemas", "Anulado");

        List<Auditoria> h = historial(pendiente.getIdTitulo());
        assertThat(h).extracting(Auditoria::getAccion).containsExactly(Accion.MODIFICAR, Accion.ANULAR);
        assertThat(h.get(0).getDetalle()).contains("Antes:").contains("Ingeniería de Software")
                .contains("Ahora:").contains("Ingeniería en Sistemas");
        assertThat(h.get(1).getDetalle()).contains("Pendiente → Anulado");
        assertThat(h).allMatch(a -> "secretario@prueba.test".equals(a.getUsuarioCorreo()));
    }

    @Test
    @DisplayName("La firma del Rector queda registrada con el certificado y la huella del PDF")
    void firma() throws Exception {
        String imagen = "data:image/png;base64," + Base64.getEncoder().encodeToString(firmaPng());
        mvc.perform(post("/titulos/firmar").session(sesion(rector))
                        .param("idTitulo", pendiente.getIdTitulo().toString()).param("firmaBase64", imagen))
                .andExpect(redirectedUrl("/titulos"));

        Auditoria a = historial(pendiente.getIdTitulo()).get(0);
        assertThat(a.getAccion()).isEqualTo(Accion.FIRMAR);
        assertThat(a.getUsuarioNombre()).isEqualTo("Rectora Prueba");
        assertThat(a.getUsuarioRol()).isEqualTo("Rector");
        assertThat(a.getDetalle()).contains("Pendiente → Firmado").contains("firmado digitalmente").contains("SHA-256");
    }

    @Test
    @DisplayName("El historial se conserva aunque se eliminen el título y el usuario que actuó")
    void eliminacionConservaHistorial() throws Exception {
        Integer id = anulado.getIdTitulo();
        mvc.perform(post("/titulos/eliminar").session(sesion(secretario)).param("id", id.toString()))
                .andExpect(redirectedUrl("/titulos"));
        assertThat(tituloRepository.existsById(id)).isFalse();

        usuarioRepository.delete(secretario);

        Auditoria a = historial(id).get(0);
        assertThat(a.getAccion()).isEqualTo(Accion.ELIMINAR);
        assertThat(a.getDetalle()).contains(anulado.getCodigo_verificacion());
        assertThat(a.getUsuarioNombre()).isEqualTo("Secretaria Prueba");
    }

    @Test
    @DisplayName("Cambios de usuarios se registran sin guardar contraseñas")
    void usuariosSinContrasena() throws Exception {
        mvc.perform(post("/usuarios").session(sesion(admin))
                        .param("nombre", "Nuevo Secretario").param("correo", "nuevo@prueba.test")
                        .param("password", "Secreta-123x").param("rol", "Secretario").param("estado", "Activo")
                        .param("id_universidad", utp.getIdUniversidad().toString()))
                .andExpect(redirectedUrl("/usuarios"));
        Usuario nuevo = usuarioRepository.findAll().stream()
                .filter(u -> "nuevo@prueba.test".equals(u.getCorreo())).findFirst().orElseThrow();
        mvc.perform(post("/usuarios/editar").session(sesion(admin))
                        .param("idUsuario", nuevo.getidUsuario().toString()).param("nombre", "Nuevo Secretario")
                        .param("correo", "nuevo@prueba.test").param("password", "Otra-Secreta-456")
                        .param("rol", "Secretario").param("estado", "Inactivo"))
                .andExpect(redirectedUrl("/usuarios"));

        List<Auditoria> h = auditoriaRepository.findByEntidadAndIdElementoOrderByFechaAscIdAuditoriaAsc(
                AuditoriaService.USUARIO, nuevo.getidUsuario());
        assertThat(h).extracting(Auditoria::getAccion).containsExactly(Accion.CREAR, Accion.MODIFICAR);
        assertThat(h.get(1).getDetalle()).contains("Activo").contains("Inactivo").contains("Contraseña cambiada");
        assertThat(h).noneMatch(a -> a.getDetalle().contains("Secreta-123x") || a.getDetalle().contains("Otra-Secreta-456"));
    }

    @Test
    @DisplayName("Solo los administradores consultan la auditoría, y nadie puede modificarla")
    void soloAdministrador() throws Exception {
        editar(sesion(secretario), pendiente, "Ingeniería en Sistemas", "Pendiente");

        mvc.perform(get("/auditoria").session(sesion(admin))).andExpect(status().isOk());
        mvc.perform(get("/auditoria").session(sesion(secretario))).andExpect(status().isForbidden());
        mvc.perform(get("/auditoria").session(sesion(rector))).andExpect(status().isForbidden());
        mvc.perform(get("/auditoria")).andExpect(redirectedUrl("/"));
        // No existe ninguna ruta para modificar o borrar registros (405 / 403)
        mvc.perform(post("/auditoria").session(sesion(admin))).andExpect(status().is4xxClientError());
        mvc.perform(post("/auditoria/eliminar").session(sesion(admin)).param("id", "1"))
                .andExpect(status().is4xxClientError());
        assertThat(auditoriaRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Filtros por acción, usuario y elemento")
    @SuppressWarnings("unchecked")
    void filtros() throws Exception {
        MockHttpSession s = sesion(admin);
        editar(sesion(secretario), pendiente, "Ingeniería en Sistemas", "Anulado");
        mvc.perform(post("/titulos/eliminar").session(sesion(secretario)).param("id", firmado.getIdTitulo().toString()));

        List<Auditoria> anulaciones = (List<Auditoria>) mvc.perform(get("/auditoria").session(s).param("accion", "ANULAR"))
                .andReturn().getModelAndView().getModel().get("registros");
        assertThat(anulaciones).hasSize(1).allMatch(a -> a.getIdElemento().equals(pendiente.getIdTitulo()));

        List<Auditoria> delSecretario = (List<Auditoria>) mvc.perform(get("/auditoria").session(s).param("usuario", "SECRETARIO@"))
                .andReturn().getModelAndView().getModel().get("registros");
        assertThat(delSecretario).extracting(Auditoria::getAccion).containsExactlyInAnyOrder(Accion.ANULAR, Accion.ELIMINAR);

        List<Auditoria> porElemento = (List<Auditoria>) mvc.perform(get("/auditoria").session(s)
                        .param("entidad", AuditoriaService.TITULO).param("idElemento", firmado.getIdTitulo().toString())
                        .param("desde", java.time.LocalDate.now().toString()).param("hasta", java.time.LocalDate.now().toString()))
                .andReturn().getModelAndView().getModel().get("registros");
        assertThat(porElemento).extracting(Auditoria::getAccion).containsExactly(Accion.ELIMINAR);
    }
}
