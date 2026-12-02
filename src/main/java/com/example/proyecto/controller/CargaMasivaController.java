package com.example.proyecto.controller;

import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;

import com.example.proyecto.carga.CargaMasivaService;
import com.example.proyecto.carga.PlantillaCargaService;
import com.example.proyecto.carga.ResultadoCarga;
import com.example.proyecto.auditoria.AuditoriaService;
import com.example.proyecto.auditoria.Auditoria.Accion;

import jakarta.servlet.http.HttpSession;

/**
 * HU-EP07-01 – Carga masiva de graduados.
 * Todas las rutas son exclusivas del rol Administrador (TASK-01).
 */
@Controller
public class CargaMasivaController {

    /** La carga masiva es responsabilidad del Secretario (antes la hacía el Administrador). */
    static final String ROL_PERMITIDO = com.example.proyecto.seguridad.Roles.SECRETARIO;

    private final CargaMasivaService cargaMasivaService;
    private final PlantillaCargaService plantillaService;
    private final AuditoriaService auditoria;
    private final com.example.proyecto.seguridad.AlcanceUniversidad alcance;

    public CargaMasivaController(CargaMasivaService cargaMasivaService,
                                 PlantillaCargaService plantillaService,
                                 AuditoriaService auditoria,
                                 com.example.proyecto.seguridad.AlcanceUniversidad alcance) {
        this.alcance = alcance;
        this.cargaMasivaService = cargaMasivaService;
        this.plantillaService = plantillaService;
        this.auditoria = auditoria;
    }

    /** Pantalla "Carga Masiva" del panel administrativo. */
    @GetMapping("/graduados/carga-masiva")
    public String pantalla(HttpSession session) {
        if (session.getAttribute("usuarioId") == null) {
            return "redirect:/";
        }
        if (!esAdministrador(session)) {
            return "redirect:/home";
        }
        return "carga_masiva";
    }

    /** Recibe el .csv o .xlsx y devuelve el resumen en JSON. */
    @PostMapping(value = "/graduados/carga-masiva", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> cargar(@RequestParam(value = "archivo", required = false) MultipartFile archivo,
                                    @RequestParam(value = "modo", required = false) String modo,
                                    HttpSession session) {
        ResponseEntity<?> denegado = verificarAcceso(session);
        if (denegado != null) {
            return denegado;
        }
        // modo=validar: vista previa sin guardar; si no, se importan las filas válidas
        boolean soloValidar = "validar".equalsIgnoreCase(modo);
        ResultadoCarga resultado = cargaMasivaService.procesar(archivo, alcance.universidadDe(session), soloValidar);
        // HU-09-01: queda constancia de cada carga que guardó graduados
        if (resultado.getInsertadas() > 0) {
            auditoria.registrar(Accion.CARGA_MASIVA, AuditoriaService.GRADUADO, null,
                    "Archivo " + resultado.getArchivo() + " · " + resultado.getInsertadas() + " graduados creados · "
                            + resultado.getRechazadas() + " filas rechazadas");
        }
        HttpStatus estado = resultado.isRevertido() ? HttpStatus.INTERNAL_SERVER_ERROR
                : resultado.getErrorGeneral() != null ? HttpStatus.BAD_REQUEST
                : HttpStatus.OK;
        return ResponseEntity.status(estado).body(resultado);
    }

    @GetMapping("/graduados/carga-masiva/plantilla.csv")
    public ResponseEntity<?> plantillaCsv(HttpSession session) {
        ResponseEntity<?> denegado = verificarAcceso(session);
        if (denegado != null) {
            return denegado;
        }
        return descarga(plantillaService.plantillaCsv(), "plantilla_graduados.csv",
                MediaType.parseMediaType("text/csv; charset=UTF-8"));
    }

    @GetMapping("/graduados/carga-masiva/plantilla.xlsx")
    public ResponseEntity<?> plantillaExcel(HttpSession session) {
        ResponseEntity<?> denegado = verificarAcceso(session);
        if (denegado != null) {
            return denegado;
        }
        return descarga(plantillaService.plantillaExcel(), "plantilla_graduados.xlsx",
                MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
    }

    /** Archivos mayores al límite de spring.servlet.multipart.max-file-size. */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    @ResponseBody
    public ResponseEntity<ResultadoCarga> archivoMuyGrande() {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .contentType(MediaType.APPLICATION_JSON)
                .body(ResultadoCarga.fallido("", "El archivo supera el tamaño máximo de 5 MB."));
    }

    // ------------------------------------------------------------------

    private static boolean esAdministrador(HttpSession session) {
        return ROL_PERMITIDO.equalsIgnoreCase((String) session.getAttribute("tipoUsuario"));
    }

    /** 401 sin sesión, 403 con otro rol, null si puede pasar (solo el Secretario). */
    private static ResponseEntity<?> verificarAcceso(HttpSession session) {
        if (session.getAttribute("usuarioId") == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("errorGeneral", "Debe iniciar sesión."));
        }
        if (!esAdministrador(session)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("errorGeneral", "Solo el Secretario puede realizar cargas masivas."));
        }
        return null;
    }

    private static ResponseEntity<byte[]> descarga(byte[] contenido, String nombre, MediaType tipo) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nombre + "\"")
                .contentType(tipo)
                .body(contenido);
    }
}
