package com.example.proyecto.auditoria;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

/**
 * HU-09-01 – Un registro del historial de operaciones.
 * Guarda una copia del nombre, correo y rol del usuario: si después se elimina
 * la cuenta, el historial sigue diciendo quién hizo la acción.
 * Solo se insertan registros; no hay pantalla ni ruta para editarlos o borrarlos.
 */
@Entity
@Table(name = "auditoria", indexes = {
        @Index(name = "idx_auditoria_fecha", columnList = "fecha"),
        @Index(name = "idx_auditoria_elemento", columnList = "entidad, id_elemento")
})
public class Auditoria {

    /** CREDENCIALES ya no se registra (envío por correo retirado); se conserva para leer registros anteriores. */
    public enum Accion { CREAR, MODIFICAR, FIRMAR, ANULAR, ELIMINAR, CARGA_MASIVA, DEVOLVER, CREDENCIALES, COMPARTIR, VERIFICAR, DESCARGAR }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_auditoria")
    private Long idAuditoria;

    @Column(nullable = false)
    private LocalDateTime fecha;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Accion accion;

    /** Tipo de elemento afectado: Título, Graduado o Usuario. */
    @Column(nullable = false, length = 30)
    private String entidad;

    @Column(name = "id_elemento")
    private Integer idElemento;

    /** Descripción corta del elemento y del cambio (por ejemplo, el código y "Pendiente → Firmado"). */
    @Column(length = 500)
    private String detalle;

    @Column(name = "id_usuario")
    private Integer idUsuario;

    @Column(name = "usuario_nombre", length = 150)
    private String usuarioNombre;

    @Column(name = "usuario_correo", length = 150)
    private String usuarioCorreo;

    @Column(name = "usuario_rol", length = 30)
    private String usuarioRol;

    @Column(length = 45)
    private String ip;

    /** Universidad a la que pertenece la operación (el Administrador Local solo ve la suya). */
    @Column(name = "id_universidad")
    private Integer idUniversidad;

    public Integer getIdUniversidad() { return idUniversidad; }
    public void setIdUniversidad(Integer idUniversidad) { this.idUniversidad = idUniversidad; }

    public Long getIdAuditoria() { return idAuditoria; }
    public LocalDateTime getFecha() { return fecha; }
    public void setFecha(LocalDateTime fecha) { this.fecha = fecha; }
    public Accion getAccion() { return accion; }
    public void setAccion(Accion accion) { this.accion = accion; }
    public String getEntidad() { return entidad; }
    public void setEntidad(String entidad) { this.entidad = entidad; }
    public Integer getIdElemento() { return idElemento; }
    public void setIdElemento(Integer idElemento) { this.idElemento = idElemento; }
    public String getDetalle() { return detalle; }
    public void setDetalle(String detalle) { this.detalle = detalle; }
    public Integer getIdUsuario() { return idUsuario; }
    public void setIdUsuario(Integer idUsuario) { this.idUsuario = idUsuario; }
    public String getUsuarioNombre() { return usuarioNombre; }
    public void setUsuarioNombre(String usuarioNombre) { this.usuarioNombre = usuarioNombre; }
    public String getUsuarioCorreo() { return usuarioCorreo; }
    public void setUsuarioCorreo(String usuarioCorreo) { this.usuarioCorreo = usuarioCorreo; }
    public String getUsuarioRol() { return usuarioRol; }
    public void setUsuarioRol(String usuarioRol) { this.usuarioRol = usuarioRol; }
    public String getIp() { return ip; }
    public void setIp(String ip) { this.ip = ip; }

    /** Fecha legible para la pantalla (los JSP no formatean LocalDateTime). */
    public String getFechaTexto() {
        return fecha == null ? "" : fecha.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }
}
