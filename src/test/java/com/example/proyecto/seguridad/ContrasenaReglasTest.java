package com.example.proyecto.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Política de contraseñas nuevas: 8+ caracteres con minúscula, mayúscula, número y carácter especial. */
class ContrasenaReglasTest {

    @Test
    void aceptaContrasenasQueCumplenTodasLasReglas() {
        assertThat(ContrasenaService.errorEnNueva("1234556aA.")).isNull();
        assertThat(ContrasenaService.errorEnNueva("Mi-Clave-2026")).isNull();
    }

    @Test
    void rechazaLasQueNoCumplen() {
        assertThat(ContrasenaService.errorEnNueva("123456")).contains("8 caracteres");
        assertThat(ContrasenaService.errorEnNueva("ABCDEFG1.")).contains("minúscula");
        assertThat(ContrasenaService.errorEnNueva("abcdefg1.")).contains("mayúscula");
        assertThat(ContrasenaService.errorEnNueva("Abcdefg.")).contains("número");
        assertThat(ContrasenaService.errorEnNueva("Abcdefg1")).contains("especial");
        assertThat(ContrasenaService.errorEnNueva(null)).isNotNull();
    }
}
