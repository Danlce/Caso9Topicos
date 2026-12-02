package com.example.proyecto.carga;

/** El archivo completo se rechaza (formato, tamaño, encabezado, vacío...). */
public class ArchivoInvalidoException extends RuntimeException {

    public ArchivoInvalidoException(String mensaje) {
        super(mensaje);
    }
}
