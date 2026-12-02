package com.example.proyecto.firma;

/** Resultado de revisar la firma digital de un PDF (HU-09-03). */
public record ResultadoFirma(Estado estado, String firmante, String certificado, String fecha, String mensaje) {

    public enum Estado {
        /** Firma correcta, cubre todo el PDF y es del certificado de la universidad. */
        VALIDA,
        /** El PDF no tiene firma digital. */
        SIN_FIRMA,
        /** La firma no corresponde al contenido o está dañada. */
        INVALIDA,
        /** La firma es correcta, pero al PDF se le agregaron cambios después. */
        MODIFICADO_DESPUES,
        /** Firma correcta, pero de otro certificado. */
        CERTIFICADO_DESCONOCIDO
    }

    public static ResultadoFirma sinFirma() {
        return new ResultadoFirma(Estado.SIN_FIRMA, null, null, null, "El PDF no tiene firma digital.");
    }

    public boolean isValida() {
        return estado == Estado.VALIDA;
    }
}
