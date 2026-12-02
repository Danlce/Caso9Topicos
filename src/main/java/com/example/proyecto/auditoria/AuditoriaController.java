package com.example.proyecto.auditoria;

import com.example.proyecto.seguridad.AlcanceUniversidad;
import jakarta.servlet.http.HttpSession;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.example.proyecto.auditoria.Auditoria.Accion;

/**
 * HU-09-01 – Historial de operaciones. Solo lectura. El Administrador General ve
 * toda la plataforma; el Administrador Local solo las operaciones de su universidad
 * (lo controlan AccesoInterceptor y AlcanceUniversidad). No hay rutas para editar ni borrar.
 */
@Controller
public class AuditoriaController {

    private final AuditoriaService auditoriaService;
    private final AlcanceUniversidad alcance;

    public AuditoriaController(AuditoriaService auditoriaService, AlcanceUniversidad alcance) {
        this.auditoriaService = auditoriaService;
        this.alcance = alcance;
    }

    @GetMapping("/auditoria")
    public String historial(@RequestParam(required = false) String accion,
                            @RequestParam(required = false) String entidad,
                            @RequestParam(required = false) String usuario,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
                            @RequestParam(required = false) Integer idElemento,
                            HttpSession session,
                            Model model) {
        model.addAttribute("registros", auditoriaService.buscar(accion, entidad, usuario, desde, hasta, idElemento,
                alcance.universidadDe(session)));
        model.addAttribute("acciones", Accion.values());
        model.addAttribute("entidades", AuditoriaService.ENTIDADES);
        model.addAttribute("maximo", AuditoriaService.MAXIMO_RESULTADOS);
        model.addAttribute("fAccion", accion);
        model.addAttribute("fEntidad", entidad);
        model.addAttribute("fUsuario", usuario);
        model.addAttribute("fDesde", desde);
        model.addAttribute("fHasta", hasta);
        model.addAttribute("fIdElemento", idElemento);
        return "auditoria";
    }
}
