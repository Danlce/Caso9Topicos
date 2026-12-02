package com.example.proyecto.portal;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/** SEC-S08: límite de solicitudes por IP (fuerza bruta en el login y enumeración de códigos). */
@TestPropertySource(properties = {
        "app.seguridad.limite-login-por-minuto=3",
        "app.seguridad.limite-portal-por-minuto=5"
})
class LimiteSolicitudesTest extends PruebaPortalBase {

    private static RequestPostProcessor ip(String ip) {
        return r -> {
            r.setRemoteAddr(ip);
            return r;
        };
    }

    @Test
    @DisplayName("Login: el 4.º intento en un minuto desde la misma IP recibe 429")
    void limiteLogin() throws Exception {
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/login").with(ip("10.9.9.1")).param("correo", "admin@prueba.test").param("password", "mala"))
                    .andExpect(status().is3xxRedirection());
        }
        mvc.perform(post("/login").with(ip("10.9.9.1")).param("correo", "admin@prueba.test").param("password", CLAVE))
                .andExpect(status().isTooManyRequests());
        // Otra IP no se ve afectada
        mvc.perform(post("/login").with(ip("10.9.9.2")).param("correo", "admin@prueba.test").param("password", CLAVE))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    @DisplayName("Portal: probar códigos al azar se corta con 429")
    void limitePortal() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(get("/api/publico/titulos/0000000000000000000000000000000" + i).with(ip("10.9.9.3")))
                    .andExpect(status().isOk());
        }
        mvc.perform(get("/api/publico/titulos/" + firmado.getCodigo_verificacion()).with(ip("10.9.9.3")))
                .andExpect(status().isTooManyRequests());
    }
}
