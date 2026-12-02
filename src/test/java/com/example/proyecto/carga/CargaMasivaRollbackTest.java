package com.example.proyecto.carga;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** QA-S07 – TASK-12: si la base de datos falla, el resumen avisa que se revirtió todo. */
class CargaMasivaRollbackTest extends CargaMasivaBaseTest {

    @Autowired CargaMasivaService service;

    @MockitoBean GraduadoLoteService loteService;

    @Test
    @DisplayName("Fallo de persistencia: se informa el rollback y no queda ningún registro")
    void falloDePersistencia() {
        when(loteService.insertarLote(anyList()))
                .thenThrow(new DataIntegrityViolationException("simulado"));

        ResultadoCarga r = service.procesar(csv("graduados.csv", ENCABEZADO,
                "8-1-1,Ana Uno,Universidad Tecnológica,Ingeniería de Software,2025-01-01",
                "8-1-2,Ana Dos,Universidad Tecnológica,Ingeniería de Software,2025-01-01"));

        assertThat(r.isRevertido()).isTrue();
        assertThat(r.getInsertadas()).isZero();
        assertThat(r.getErrorGeneral()).contains("Se revirtió la carga");
        assertThat(graduadoRepository.count()).isZero();
    }
}
