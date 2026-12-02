package com.example.proyecto.seguridad;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.example.proyecto.entity.Universidad;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.UsuarioRepository;

import jakarta.servlet.http.HttpSession;

/**
 * Alcance por universidad.
 * El Administrador General no tiene universidad. El Administrador Local, el
 * Secretario y el Rector solo ven y modifican los datos de la universidad
 * asignada a su cuenta.
 * La universidad se lee de la base de datos en cada solicitud, para que un
 * cambio hecho por el Administrador aplique sin volver a iniciar sesión.
 */
@Component
public class AlcanceUniversidad {

    /** Id que no existe: un Rector o Funcionario sin universidad no ve nada. */
    private static final int NINGUNA = -1;

    private final UsuarioRepository usuarioRepository;

    public AlcanceUniversidad(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    /** Administrador Local, Secretario y Rector: solo ven los datos de su universidad. */
    public static boolean rolConUniversidad(String rol) {
        return Roles.local(rol);
    }

    /** null = sin restricción (Administrador); si no, el id de la universidad del usuario. */
    public Integer universidadDe(HttpSession session) {
        String rol = (String) session.getAttribute("tipoUsuario");
        if (!rolConUniversidad(rol)) {
            return null;
        }
        Integer usuarioId = (Integer) session.getAttribute("usuarioId");
        if (usuarioId == null) {
            return NINGUNA;
        }
        return usuarioRepository.findById(usuarioId)
                .map(Usuario::getUniversidad)
                .map(Universidad::getIdUniversidad)
                .orElse(NINGUNA);
    }

    public boolean restringido(HttpSession session) {
        return universidadDe(session) != null;
    }

    public boolean permite(HttpSession session, Universidad universidad) {
        Integer propia = universidadDe(session);
        return propia == null
                || (universidad != null && Objects.equals(propia, universidad.getIdUniversidad()));
    }

    public boolean permiteId(HttpSession session, Integer idUniversidad) {
        Integer propia = universidadDe(session);
        return propia == null || Objects.equals(propia, idUniversidad);
    }

    /** Responde 403 si el dato es de otra universidad. */
    public void exigir(HttpSession session, Universidad universidad) {
        if (!permite(session, universidad)) {
            throw prohibido();
        }
    }

    public void exigirId(HttpSession session, Integer idUniversidad) {
        if (!permiteId(session, idUniversidad)) {
            throw prohibido();
        }
    }

    /** Deja en la lista solo los elementos de la universidad del usuario. */
    public <T> List<T> filtrar(HttpSession session, List<T> lista, Function<T, Universidad> universidadDe) {
        Integer propia = universidadDe(session);
        if (propia == null) {
            return lista;
        }
        return lista.stream()
                .filter(e -> {
                    Universidad u = universidadDe.apply(e);
                    return u != null && propia.equals(u.getIdUniversidad());
                })
                .toList();
    }

    public static ResponseStatusException prohibido() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Ese registro pertenece a otra universidad.");
    }
}
