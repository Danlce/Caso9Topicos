package com.example.proyecto.carga;

import java.util.ArrayList;
import java.util.List;

/**
 * Resumen que se devuelve al Administrador después de una carga masiva:
 * total de filas, insertadas, rechazadas y el motivo de cada error.
 */
public class ResultadoCarga {

    /** Error de una fila del archivo (la fila 1 es el encabezado). */
    public record ErrorFila(int fila, String documento, String motivo) {}

    /** Fila válida que se mostrará en la vista previa antes de confirmar. */
    public record FilaValida(int fila, String documento, String nombre, String carrera, String fechaGraduacion,
                             String correo) {}

    /** Máximo de filas válidas que se devuelven en la vista previa. */
    public static final int MAXIMO_VISTA_PREVIA = 200;

    private String archivo;
    private int totalFilas;
    private int insertadas;
    private int rechazadas;
    private boolean revertido;
    private String errorGeneral;
    private long duracionMs;
    private final List<ErrorFila> errores = new ArrayList<>();
    /** true = solo se validó (vista previa); no se guardó nada. */
    private boolean simulacion;
    private int validas;
    private final List<FilaValida> vistaPrevia = new ArrayList<>();

    public boolean isSimulacion() { return simulacion; }
    public void setSimulacion(boolean simulacion) { this.simulacion = simulacion; }
    public int getValidas() { return validas; }
    public void setValidas(int validas) { this.validas = validas; }
    public List<FilaValida> getVistaPrevia() { return vistaPrevia; }

    public static ResultadoCarga fallido(String archivo, String motivo) {
        ResultadoCarga r = new ResultadoCarga();
        r.archivo = archivo;
        r.errorGeneral = motivo;
        return r;
    }

    public void agregarError(int fila, String documento, String motivo) {
        errores.add(new ErrorFila(fila, documento, motivo));
    }

    public boolean isExitoso() {
        return errorGeneral == null && !revertido;
    }

    public String getArchivo() { return archivo; }
    public void setArchivo(String archivo) { this.archivo = archivo; }

    public int getTotalFilas() { return totalFilas; }
    public void setTotalFilas(int totalFilas) { this.totalFilas = totalFilas; }

    public int getInsertadas() { return insertadas; }
    public void setInsertadas(int insertadas) { this.insertadas = insertadas; }

    public int getRechazadas() { return rechazadas; }
    public void setRechazadas(int rechazadas) { this.rechazadas = rechazadas; }

    public boolean isRevertido() { return revertido; }
    public void setRevertido(boolean revertido) { this.revertido = revertido; }

    public String getErrorGeneral() { return errorGeneral; }
    public void setErrorGeneral(String errorGeneral) { this.errorGeneral = errorGeneral; }

    public long getDuracionMs() { return duracionMs; }
    public void setDuracionMs(long duracionMs) { this.duracionMs = duracionMs; }

    public List<ErrorFila> getErrores() { return errores; }
}
