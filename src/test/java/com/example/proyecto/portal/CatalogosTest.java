package com.example.proyecto.portal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.example.proyecto.auditoria.Auditoria;
import com.example.proyecto.auditoria.Auditoria.Accion;
import com.example.proyecto.entity.Carrera;
import com.example.proyecto.entity.Facultad;
import com.example.proyecto.entity.Graduado;

/**
 * Altas, cambios y bajas de facultades, carreras (Administrador Local) y graduados
 * (Secretario), con su registro en la auditoría. Cubre los caminos de edición y
 * eliminación que no tenían pruebas (mantenibilidad: cobertura de servicios y controladores).
 */
class CatalogosTest extends PruebaPortalBase {

    private Facultad facultad() {
        return facultadRepository.findAll().get(0);
    }

    private List<Accion> historial(String entidad, Integer id) {
        return auditoriaRepository.findByEntidadAndIdElementoOrderByFechaAscIdAuditoriaAsc(entidad, id)
                .stream().map(Auditoria::getAccion).toList();
    }

    @Test
    @DisplayName("Facultad: se edita y se elimina, y queda en la auditoría")
    void editarYEliminarFacultad() throws Exception {
        MockHttpSession s = sesion(admin);
        mvc.perform(post("/facultades").session(s).param("nombre", "Facultad Temporal")
                        .param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("idRector", rector.getidUsuario().toString()))
                .andExpect(redirectedUrl("/universidades"));
        Facultad nueva = facultadRepository.findAll().stream()
                .filter(f -> "Facultad Temporal".equals(f.getNombre())).findFirst().orElseThrow();

        mvc.perform(post("/facultades/editar").session(s).param("idFacultad", nueva.getIdFacultad().toString())
                        .param("nombre", "Facultad Renombrada").param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("idRector", rector.getidUsuario().toString()))
                .andExpect(redirectedUrl("/universidades"));
        assertThat(facultadRepository.findById(nueva.getIdFacultad()).orElseThrow().getNombre()).isEqualTo("Facultad Renombrada");

        mvc.perform(get("/facultades/eliminar").session(s).param("id", nueva.getIdFacultad().toString()))
                .andExpect(redirectedUrl("/universidades"));
        assertThat(facultadRepository.existsById(nueva.getIdFacultad())).isFalse();
        assertThat(historial("Facultad", nueva.getIdFacultad()))
                .containsExactly(Accion.CREAR, Accion.MODIFICAR, Accion.ELIMINAR);
    }

    @Test
    @DisplayName("Carrera: se crea, se edita y se elimina, y queda en la auditoría")
    void crearEditarYEliminarCarrera() throws Exception {
        MockHttpSession s = sesion(admin);
        String idFacultad = facultad().getIdFacultad().toString();
        mvc.perform(post("/carreras").session(s).param("nombre", "Ingeniería Civil").param("duracionAnos", "5")
                        .param("grado", "Ingeniería").param("modalidad", "Presencial").param("estado", "Activa")
                        .param("idFacultad", idFacultad))
                .andExpect(redirectedUrl("/universidades"));
        Carrera civil = carreraRepository.findAll().stream()
                .filter(c -> "Ingeniería Civil".equals(c.getNombre())).findFirst().orElseThrow();
        assertThat(civil.getDuracionAnos()).isEqualTo(5);

        mvc.perform(post("/carreras/editar").session(s).param("idCarrera", civil.getIdCarrera().toString())
                        .param("nombre", "Ingeniería Civil").param("duracionAnos", "4").param("grado", "Licenciatura")
                        .param("modalidad", "Virtual").param("estado", "Inactiva").param("idFacultad", idFacultad))
                .andExpect(redirectedUrl("/universidades"));
        Carrera editada = carreraRepository.findById(civil.getIdCarrera()).orElseThrow();
        assertThat(editada.getModalidad()).isEqualTo("Virtual");
        assertThat(editada.getEstado()).isEqualTo("Inactiva");

        mvc.perform(get("/carreras/eliminar").session(s).param("id", civil.getIdCarrera().toString()))
                .andExpect(redirectedUrl("/universidades"));
        assertThat(carreraRepository.existsById(civil.getIdCarrera())).isFalse();
        assertThat(historial("Carrera", civil.getIdCarrera()))
                .containsExactly(Accion.CREAR, Accion.MODIFICAR, Accion.ELIMINAR);
    }

    @Test
    @DisplayName("Graduado: el Secretario lo edita y lo elimina, y queda en la auditoría")
    void editarYEliminarGraduado() throws Exception {
        MockHttpSession s = sesion(secretario);
        mvc.perform(post("/graduados").session(s).param("documento", "8-900-1").param("nombre", "Pedro Temporal")
                        .param("carrera", "Ingeniería de Software").param("fecha_graduacion", "2025-12-15")
                        .param("idUniversidad", utp.getIdUniversidad().toString()))
                .andExpect(redirectedUrl("/graduados"));
        Graduado pedro = graduadoRepository.findByDocumento("8-900-1").orElseThrow();

        mvc.perform(post("/graduados/editar").session(s).param("idGraduado", pedro.getIdGraduado().toString())
                        .param("documento", "8-900-1").param("nombre", "Pedro Corregido")
                        .param("carrera", "Ingeniería de Software").param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("fecha_graduacion", "2025-12-16"))
                .andExpect(redirectedUrl("/graduados"));
        Graduado editado = graduadoRepository.findById(pedro.getIdGraduado()).orElseThrow();
        assertThat(editado.getNombre()).isEqualTo("Pedro Corregido");
        assertThat(editado.getFecha_graduacion()).hasToString("2025-12-16");

        mvc.perform(get("/graduados/eliminar").session(s).param("id", pedro.getIdGraduado().toString()))
                .andExpect(redirectedUrl("/graduados"));
        assertThat(graduadoRepository.existsById(pedro.getIdGraduado())).isFalse();
        assertThat(historial("Graduado", pedro.getIdGraduado()))
                .containsExactly(Accion.CREAR, Accion.MODIFICAR, Accion.ELIMINAR);
    }

    @Test
    @DisplayName("Defecto de ZAP: un texto demasiado largo no da error 500, vuelve al formulario con un aviso")
    void textoDemasiadoLargo() throws Exception {
        String largo = "x".repeat(400);
        mvc.perform(post("/graduados").session(sesion(secretario)).header("Referer", "http://localhost/graduados")
                        .param("documento", "8-950-1").param("nombre", largo).param("carrera", "Ingeniería de Software")
                        .param("fecha_graduacion", "2025-12-15").param("idUniversidad", utp.getIdUniversidad().toString()))
                .andExpect(redirectedUrl("/graduados"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash().attributeExists("error"));
        assertThat(graduadoRepository.findByDocumento("8-950-1")).isEmpty();

        mvc.perform(post("/facultades").session(sesion(admin)).header("Referer", "http://localhost/universidades")
                        .param("nombre", largo).param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("idRector", rector.getidUsuario().toString()))
                .andExpect(redirectedUrl("/universidades"));
        // Un Referer de otro sitio nunca se usa como destino
        mvc.perform(post("/facultades").session(sesion(admin)).header("Referer", "https://sitio-malo.test/robar")
                        .param("nombre", largo).param("idUniversidad", utp.getIdUniversidad().toString())
                        .param("idRector", rector.getidUsuario().toString()))
                .andExpect(redirectedUrl("/home"));
    }
}
