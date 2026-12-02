package com.example.proyecto.service;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.example.proyecto.entity.Graduado;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.UsuarioRepository;
import com.example.proyecto.seguridad.ContrasenaService;
import com.example.proyecto.seguridad.Roles;

/**
 * Cuenta automática del graduado (portal del graduado).
 *
 * Al registrar un graduado, ya sea a mano o por carga masiva, se le crea una cuenta con:
 *  - correo:     nombre.apellido@gmail.com  (Miguel Sabes -> miguel.sabes@gmail.com).
 *                Si ya existe, se agrega un número: miguel.sabes1@..., miguel.sabes2@...
 *  - contraseña: el nombre junto, en minúsculas, más ".9" (Miguel Sabes -> miguelsabes.9).
 *                Es temporal: el graduado debe cambiarla en su primer inicio de sesión.
 */
@Service
public class CuentaGraduadoService {

    public static final String DOMINIO = "@gmail.com";
    static final String SUFIJO_CLAVE = ".9";
    private static final int MAX_BASE_CLAVE = 64; // BCrypt admite como máximo 72 bytes

    private final UsuarioRepository usuarioRepository;
    private final ContrasenaService contrasenaService;

    public CuentaGraduadoService(UsuarioRepository usuarioRepository, ContrasenaService contrasenaService) {
        this.usuarioRepository = usuarioRepository;
        this.contrasenaService = contrasenaService;
    }

    /** Correos que ya están en uso (en minúsculas), para repartir los números en un lote. */
    public Set<String> correosEnUso() {
        return new HashSet<>(usuarioRepository.findTodosLosCorreos());
    }

    /** Crea la cuenta de un graduado ya guardado (consulta los correos usados). */
    public Usuario crearCuenta(Graduado graduado) {
        return crearCuenta(graduado, correosEnUso());
    }

    /** Crea la cuenta usando (y actualizando) el conjunto de correos ya ocupados. */
    public Usuario crearCuenta(Graduado graduado, Set<String> correosEnUso) {
        Usuario cuenta = new Usuario();
        cuenta.setNombre(graduado.getNombre());
        cuenta.setCorreo(generarCorreo(graduado.getNombre(), correosEnUso));
        cuenta.setPassword(contrasenaService.cifrar(claveInicial(graduado.getNombre())));
        cuenta.setRol(Roles.GRADUADO);
        cuenta.setEstado("Activo");
        cuenta.setGraduado(graduado);
        cuenta.setUniversidad(graduado.getUniversidad());
        cuenta.setDebeCambiarClave(true);
        return usuarioRepository.save(cuenta);
    }

    /** Correo sugerido para un nombre, sin comprobar si ya existe. */
    public static String correoBase(String nombre) {
        List<String> palabras = palabras(nombre);
        return palabras.isEmpty() ? "graduado" : String.join(".", palabras);
    }

    /** Devuelve un correo libre y lo agrega al conjunto de ocupados. */
    public static String generarCorreo(String nombre, Set<String> ocupados) {
        String base = correoBase(nombre);
        String correo = base + DOMINIO;
        int n = 0;
        while (ocupados.contains(correo)) {
            n++;
            correo = base + n + DOMINIO;
        }
        ocupados.add(correo);
        return correo;
    }

    /** Contraseña por defecto: el nombre sin espacios, en minúsculas, más ".9". */
    public static String claveInicial(String nombre) {
        String junto = String.join("", palabras(nombre));
        if (junto.isEmpty()) {
            junto = "graduado";
        }
        if (junto.length() > MAX_BASE_CLAVE) {
            junto = junto.substring(0, MAX_BASE_CLAVE);
        }
        return junto + SUFIJO_CLAVE;
    }

    /** Palabras del nombre en minúsculas, sin tildes ni símbolos (Ángel Núñez -> angel, nunez). */
    private static List<String> palabras(String nombre) {
        if (nombre == null) {
            return List.of();
        }
        String limpio = Normalizer.normalize(nombre, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9\\s]", " ")
                .trim();
        if (limpio.isEmpty()) {
            return List.of();
        }
        return List.of(limpio.split("\\s+"));
    }
}
