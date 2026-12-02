package com.example.proyecto.seguridad;

import java.util.List;

/**
 * Los cinco roles de la plataforma (valores guardados en usuario.rol).
 * Antes existían "Administrador" y "Funcionario": database/migracion_roles.sql
 * los convierte en Administrador General y Secretario.
 */
public final class Roles {

    /** Administra la plataforma: universidades, sus Administradores Locales, estadísticas y auditoría general. */
    public static final String ADMIN_GENERAL = "Administrador General";
    /** Administra una universidad: facultades, carreras y usuarios de su institución. */
    public static final String ADMIN_LOCAL = "Administrador Local";
    /** Registra e importa graduados y prepara los títulos para la firma. */
    public static final String SECRETARIO = "Secretario";
    /** Revisa, firma o devuelve los títulos de su universidad. */
    public static final String RECTOR = "Rector";
    /** Consulta, descarga y comparte sus propios títulos. */
    public static final String GRADUADO = "Graduado";

    public static final List<String> TODOS = List.of(ADMIN_GENERAL, ADMIN_LOCAL, SECRETARIO, RECTOR, GRADUADO);

    /** Roles que crea un Administrador Local dentro de su universidad. */
    public static final List<String> CREADOS_POR_ADMIN_LOCAL = List.of(ADMIN_LOCAL, SECRETARIO, RECTOR, GRADUADO);

    /** Roles que crea el Administrador General. */
    public static final List<String> CREADOS_POR_ADMIN_GENERAL = List.of(ADMIN_GENERAL, ADMIN_LOCAL);

    private Roles() {
    }

    public static boolean es(String rol, String esperado) {
        return esperado.equalsIgnoreCase(rol);
    }

    /** Roles que pertenecen a una universidad y solo ven sus datos. */
    public static boolean local(String rol) {
        return es(rol, ADMIN_LOCAL) || es(rol, SECRETARIO) || es(rol, RECTOR);
    }
}
