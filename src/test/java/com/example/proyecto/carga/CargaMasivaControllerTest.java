package com.example.proyecto.carga;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/** QA-S07: acceso por rol al módulo de carga masiva (solo el Secretario de la universidad). */
class CargaMasivaControllerTest extends CargaMasivaBaseTest {

    @Autowired WebApplicationContext contexto;
    MockMvc mvc;

    private final MockMultipartFile archivo = csv("graduados.csv", ENCABEZADO,
            "8-1032-41,Cristina Jordán,Universidad Tecnológica,Ingeniería de Software,2025-12-15");

    @BeforeEach
    void configurarMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(contexto).build();
    }

    @Test
    @DisplayName("Secretario: carga el archivo y recibe el resumen en JSON")
    void administradorPuedeCargar() throws Exception {
        mvc.perform(multipart("/graduados/carga-masiva").file(archivo).session(sesion("Secretario")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalFilas").value(1))
                .andExpect(jsonPath("$.insertadas").value(1))
                .andExpect(jsonPath("$.rechazadas").value(0));
        assertThat(graduadoRepository.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("Rector: la carga es rechazada con 403 y no se guarda nada")
    void rectorRechazado() throws Exception {
        mvc.perform(multipart("/graduados/carga-masiva").file(archivo).session(sesion("Rector")))
                .andExpect(status().isForbidden());
        assertThat(graduadoRepository.count()).isZero();
    }

    @Test
    @DisplayName("Administrador Local: la carga es rechazada con 403 (la hace el Secretario)")
    void funcionarioRechazado() throws Exception {
        mvc.perform(multipart("/graduados/carga-masiva").file(archivo).session(sesion("Administrador Local")))
                .andExpect(status().isForbidden());
        assertThat(graduadoRepository.count()).isZero();
    }

    @Test
    @DisplayName("Sin sesión: la carga es rechazada con 401")
    void sinSesionRechazado() throws Exception {
        mvc.perform(multipart("/graduados/carga-masiva").file(archivo))
                .andExpect(status().isUnauthorized());
        assertThat(graduadoRepository.count()).isZero();
    }

    @Test
    @DisplayName("Archivo inválido devuelve 400 con el motivo")
    void archivoInvalido() throws Exception {
        MockMultipartFile txt = csv("graduados.txt", ENCABEZADO);
        mvc.perform(multipart("/graduados/carga-masiva").file(txt).session(sesion("Secretario")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorGeneral").exists());
    }

    @Test
    @DisplayName("Pantalla: el Secretario la ve, el Rector recibe 403 y sin sesión va al inicio")
    void pantallaPorRol() throws Exception {
        mvc.perform(get("/graduados/carga-masiva").session(sesion("Secretario")))
                .andExpect(view().name("carga_masiva"));
        mvc.perform(get("/graduados/carga-masiva").session(sesion("Rector")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/graduados/carga-masiva"))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    @DisplayName("Plantillas CSV y Excel solo para el Secretario")
    void plantillas() throws Exception {
        mvc.perform(get("/graduados/carga-masiva/plantilla.csv").session(sesion("Secretario")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("plantilla_graduados.csv")));
        mvc.perform(get("/graduados/carga-masiva/plantilla.xlsx").session(sesion("Secretario")))
                .andExpect(status().isOk());
        mvc.perform(get("/graduados/carga-masiva/plantilla.xlsx").session(sesion("Rector")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Vista previa: valida y muestra las filas sin guardar; al confirmar se importan")
    void vistaPreviaYConfirmacion() throws Exception {
        MockHttpSession s = sesion("Secretario");
        MockMultipartFile dos = csv("graduados.csv", ENCABEZADO,
                "8-1032-41,Cristina Jordán,Universidad Tecnológica,Ingeniería de Software,2025-12-15",
                "8-2222-22,Pedro Pérez,Universidad Cerrada,Derecho,2025-12-15");

        mvc.perform(multipart("/graduados/carga-masiva").file(dos).param("modo", "validar").session(s))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulacion").value(true))
                .andExpect(jsonPath("$.validas").value(1))
                .andExpect(jsonPath("$.rechazadas").value(1))
                .andExpect(jsonPath("$.insertadas").value(0))
                .andExpect(jsonPath("$.vistaPrevia[0].documento").value("8-1032-41"))
                // La fila de otra universidad se rechaza: el Secretario solo carga graduados de la suya
                .andExpect(jsonPath("$.errores[0].motivo").value(org.hamcrest.Matchers.containsString("no es la suya")));
        assertThat(graduadoRepository.count()).isZero();

        mvc.perform(multipart("/graduados/carga-masiva").file(dos).param("modo", "importar").session(s))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.simulacion").value(false))
                .andExpect(jsonPath("$.insertadas").value(1));
        assertThat(graduadoRepository.count()).isEqualTo(1);
    }

    private int cuentas;

    /** Cuenta real del rol en la UTP (el alcance por universidad se lee de la base de datos). */
    private MockHttpSession sesion(String rol) {
        com.example.proyecto.entity.Usuario u = new com.example.proyecto.entity.Usuario();
        u.setNombre("Cuenta " + rol);
        u.setCorreo("cuenta" + (++cuentas) + "@prueba.test");
        u.setPassword("prueba");
        u.setRol(rol);
        u.setEstado("Activo");
        u.setUniversidad(utp);
        u = usuarioRepository.save(u);
        MockHttpSession s = new MockHttpSession();
        s.setAttribute("usuarioId", u.getidUsuario());
        s.setAttribute("tipoUsuario", rol);
        return s;
    }
}
