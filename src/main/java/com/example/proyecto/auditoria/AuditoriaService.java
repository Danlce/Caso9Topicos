package com.example.proyecto.auditoria;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.example.proyecto.auditoria.Auditoria.Accion;
import com.example.proyecto.entity.Usuario;
import com.example.proyecto.repository.UsuarioRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * HU-09-01 – Registra quién hizo cada operación, cuándo y sobre qué elemento.
 * El usuario se toma de la sesión de la solicitud actual, así los controladores
 * solo indican la acción y el elemento afectado.
 */
@Service
public class AuditoriaService {

    public static final String TITULO = "Título";
    public static final String GRADUADO = "Graduado";
    public static final String USUARIO = "Usuario";
    public static final String UNIVERSIDAD = "Universidad";
    public static final String FACULTAD = "Facultad";
    public static final String CARRERA = "Carrera";

    public static final String[] ENTIDADES = {TITULO, GRADUADO, USUARIO, UNIVERSIDAD, FACULTAD, CARRERA};

    public static final int MAXIMO_RESULTADOS = 500;

    private static final Logger log = LoggerFactory.getLogger(AuditoriaService.class);

    private final AuditoriaRepository auditoriaRepository;
    private final UsuarioRepository usuarioRepository;

    public AuditoriaService(AuditoriaRepository auditoriaRepository, UsuarioRepository usuarioRepository) {
        this.auditoriaRepository = auditoriaRepository;
        this.usuarioRepository = usuarioRepository;
    }

    /**
     * Se llama después de que la operación terminó bien. Si falla la auditoría
     * se deja constancia en el log, pero no se pierde la operación del usuario.
     */
    public void registrar(Accion accion, String entidad, Integer idElemento, String detalle) {
        registrar(accion, entidad, idElemento, detalle, null);
    }

    /**
     * Igual que la anterior, indicando la universidad de la operación. Si es null
     * se usa la universidad del usuario que la hizo (Administrador Local, Secretario o Rector).
     */
    public void registrar(Accion accion, String entidad, Integer idElemento, String detalle, Integer idUniversidad) {
        try {
            Auditoria a = new Auditoria();
            a.setFecha(LocalDateTime.now());
            a.setAccion(accion);
            a.setEntidad(entidad);
            a.setIdElemento(idElemento);
            a.setDetalle(recortar(detalle, 500));

            HttpServletRequest req = solicitudActual();
            if (req != null) {
                a.setIp(recortar(req.getRemoteAddr(), 45));
                HttpSession sesion = req.getSession(false);
                Object id = sesion == null ? null : sesion.getAttribute("usuarioId");
                if (id instanceof Integer idUsuario) {
                    a.setIdUsuario(idUsuario);
                    Usuario u = usuarioRepository.findById(idUsuario).orElse(null);
                    if (u != null) {
                        a.setUsuarioNombre(recortar(u.getNombre(), 150));
                        a.setUsuarioCorreo(recortar(u.getCorreo(), 150));
                        a.setUsuarioRol(u.getRol());
                        if (idUniversidad == null && u.getUniversidad() != null) {
                            a.setIdUniversidad(u.getUniversidad().getIdUniversidad());
                        }
                    }
                }
            }
            if (idUniversidad != null) {
                a.setIdUniversidad(idUniversidad);
            }
            auditoriaRepository.save(a);
        } catch (RuntimeException e) {
            log.error("No se pudo registrar la auditoría {} {} {}", accion, entidad, idElemento, e);
        }
    }

    /** Búsqueda para la pantalla del Administrador; los filtros vacíos se ignoran. */
    @Transactional(readOnly = true)
    public List<Auditoria> buscar(String accion, String entidad, String usuario, LocalDate desde, LocalDate hasta,
                                  Integer idElemento) {
        return buscar(accion, entidad, usuario, desde, hasta, idElemento, null);
    }

    /** idUniversidad != null: solo las operaciones de esa universidad (Administrador Local). */
    @Transactional(readOnly = true)
    public List<Auditoria> buscar(String accion, String entidad, String usuario, LocalDate desde, LocalDate hasta,
                                  Integer idElemento, Integer idUniversidad) {
        Accion filtroAccion = null;
        if (accion != null && !accion.isBlank()) {
            try {
                filtroAccion = Accion.valueOf(accion.trim());
            } catch (IllegalArgumentException ignorada) {
                // valor desconocido: sin filtro
            }
        }
        String filtroUsuario = usuario == null || usuario.isBlank()
                ? null : "%" + usuario.trim().toLowerCase(Locale.ROOT) + "%";
        return auditoriaRepository.buscar(filtroAccion, vacioANull(entidad), filtroUsuario,
                desde == null ? null : desde.atStartOfDay(),
                hasta == null ? null : hasta.plusDays(1).atStartOfDay(),
                idElemento, idUniversidad, PageRequest.of(0, MAXIMO_RESULTADOS));
    }

    @Transactional(readOnly = true)
    public List<Auditoria> historial(String entidad, Integer idElemento) {
        return auditoriaRepository.findByEntidadAndIdElementoOrderByFechaAscIdAuditoriaAsc(entidad, idElemento);
    }

    private static HttpServletRequest solicitudActual() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
                ? attrs.getRequest() : null;
    }

    private static String vacioANull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String recortar(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
