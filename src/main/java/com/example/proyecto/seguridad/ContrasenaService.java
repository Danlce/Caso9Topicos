package com.example.proyecto.seguridad;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * SEC-S08 – Contraseñas con BCrypt.
 * Las contraseñas que todavía estén en texto plano (datos anteriores) se
 * aceptan una última vez y se convierten a BCrypt al iniciar sesión.
 */
@Service
public class ContrasenaService {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(10);

    public String cifrar(String contrasena) {
        if (contrasena == null || contrasena.isBlank()) {
            throw new IllegalArgumentException("La contraseña no puede estar vacía.");
        }
        return esBcrypt(contrasena) ? contrasena : encoder.encode(contrasena);
    }

    public boolean coincide(String ingresada, String guardada) {
        if (ingresada == null || guardada == null) {
            return false;
        }
        if (esBcrypt(guardada)) {
            return encoder.matches(ingresada, guardada);
        }
        // Contraseña heredada en texto plano: comparación de tiempo constante
        return MessageDigest.isEqual(ingresada.getBytes(StandardCharsets.UTF_8), guardada.getBytes(StandardCharsets.UTF_8));
    }

    // ------------------------------------------------ reglas de contraseñas nuevas

    public static final int LARGO_MINIMO = 8;

    /** Texto de las reglas, para mostrarlo en los formularios. */
    public static final String REGLAS = "Al menos 8 caracteres, con una mayúscula, una minúscula, un número y un carácter especial.";

    /**
     * Reglas para una contraseña nueva (la que pone el administrador o el usuario):
     * mínimo 8 caracteres, con al menos una minúscula, una mayúscula, un número y un
     * carácter especial. Devuelve el error o null si es válida.
     */
    public static String errorEnNueva(String nueva) {
        if (nueva == null || nueva.length() < LARGO_MINIMO) {
            return "La nueva contraseña debe tener al menos " + LARGO_MINIMO + " caracteres.";
        }
        if (nueva.length() > 72) {
            return "La nueva contraseña no puede tener más de 72 caracteres.";
        }
        if (!nueva.matches(".*\\p{Ll}.*")) {
            return "La nueva contraseña debe incluir al menos una letra minúscula.";
        }
        if (!nueva.matches(".*\\p{Lu}.*")) {
            return "La nueva contraseña debe incluir al menos una letra mayúscula.";
        }
        if (!nueva.matches(".*\\d.*")) {
            return "La nueva contraseña debe incluir al menos un número.";
        }
        if (!nueva.matches(".*[^\\p{L}\\p{N}\\s].*")) {
            return "La nueva contraseña debe incluir al menos un carácter especial (por ejemplo ! @ # $ . -).";
        }
        return null;
    }

    public static boolean esBcrypt(String valor) {
        return valor != null && valor.matches("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$");
    }
}
