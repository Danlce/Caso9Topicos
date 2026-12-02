package com.example.proyecto.portal;

import com.example.proyecto.entity.Titulo;
import com.example.proyecto.firma.ResultadoFirma;

/**
 * Lo que el portal público muestra. Solo datos mínimos del título:
 * nunca el documento de identidad del graduado ni la firma.
 */
public record ResultadoVerificacion(
        Tipo resultado,
        String mensaje,
        String codigo,
        String estado,
        String graduado,
        String universidad,
        String carrera,
        String fechaEmision,
        boolean firmadoPorRector,
        /** HU-09-03: revisión de la firma digital del PDF subido (null si se verificó por código). */
        ResultadoFirma firmaDigital) {

    public enum Tipo {
        /** El título existe y está Firmado o Emitido. */
        VALIDO,
        /** El código existe, pero el título está Pendiente o Anulado. */
        NO_VALIDO,
        /** Ningún título tiene ese código. */
        NO_ENCONTRADO,
        /** El PDF trae un código real, pero el archivo no coincide con el emitido. */
        ALTERADO,
        /** El archivo subido no es un PDF emitido por el sistema. */
        NO_RECONOCIDO
    }

    static ResultadoVerificacion de(Tipo tipo, String mensaje, Titulo t) {
        return new ResultadoVerificacion(tipo, mensaje, t.getCodigo_verificacion(), t.getEstado(),
                t.getGraduado() != null ? t.getGraduado().getNombre() : null,
                t.getUniversidad() != null ? t.getUniversidad().getNombre() : null,
                t.getCarrera(), t.getFecha_emision(), t.getFirma() != null && t.getFirma().length > 0, null);
    }

    static ResultadoVerificacion sinTitulo(Tipo tipo, String mensaje) {
        return new ResultadoVerificacion(tipo, mensaje, null, null, null, null, null, null, false, null);
    }

    ResultadoVerificacion conFirma(ResultadoFirma firma) {
        return new ResultadoVerificacion(resultado, mensaje, codigo, estado, graduado, universidad, carrera,
                fechaEmision, firmadoPorRector, firma);
    }
}
