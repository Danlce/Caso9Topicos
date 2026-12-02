
package com.example.proyecto.controller;

import com.example.proyecto.entity.Titulo;
import com.example.proyecto.entity.Graduado;
import com.example.proyecto.entity.Universidad;

import com.example.proyecto.repository.GraduadoRepository;
import com.example.proyecto.repository.UniversidadRepository;
import com.example.proyecto.repository.UsuarioRepository;
import com.example.proyecto.portal.TituloPdfService;
import com.example.proyecto.entity.TituloPdf;
import com.example.proyecto.firma.FirmaDigitalService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import com.example.proyecto.auditoria.AuditoriaService;
import com.example.proyecto.auditoria.Auditoria.Accion;
import com.example.proyecto.seguridad.AlcanceUniversidad;

import com.example.proyecto.service.TituloService;
import com.example.proyecto.service.GraduadoService;
import com.example.proyecto.service.UniversidadService;
import com.example.proyecto.service.CarreraService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Base64;

import jakarta.servlet.http.HttpSession;

@Controller
@RequestMapping("/titulos")
public class TituloController {

    private final TituloService tituloService;
    private final GraduadoService graduadoService;
    private final UniversidadService universidadService;
    private final CarreraService carreraService;

    private final GraduadoRepository graduadoRepository;
    private final UniversidadRepository universidadRepository;
    private final UsuarioRepository usuarioRepository;
    private final TituloPdfService tituloPdfService;
    private final AuditoriaService auditoria;
    private final FirmaDigitalService firmaDigitalService;
    private final String urlPublica;
    private final AlcanceUniversidad alcance;

    public TituloController(
            TituloService tituloService,
            GraduadoService graduadoService,
            UniversidadService universidadService,
            GraduadoRepository graduadoRepository,
            UniversidadRepository universidadRepository,
            CarreraService carreraService,
            UsuarioRepository usuarioRepository,
            TituloPdfService tituloPdfService,
            AuditoriaService auditoria,
            FirmaDigitalService firmaDigitalService,
            @Value("${app.portal.url-publica:}") String urlPublica,
            AlcanceUniversidad alcance) {

        this.alcance = alcance;

        this.tituloService = tituloService;
        this.graduadoService = graduadoService;
        this.universidadService = universidadService;
        this.graduadoRepository = graduadoRepository;
        this.universidadRepository = universidadRepository;
        this.carreraService = carreraService;
        this.usuarioRepository = usuarioRepository;
        this.tituloPdfService = tituloPdfService;
        this.auditoria = auditoria;
        this.firmaDigitalService = firmaDigitalService;
        this.urlPublica = urlPublica;
    }

    static final String PENDIENTE = "Pendiente";
    static final String DEVUELTO = "Devuelto";
    static final String ANULADO = "Anulado";

    /** Texto que identifica al título en el historial. */
    private static String describir(Titulo t) {
        String graduado = t.getGraduado() != null ? t.getGraduado().getNombre() : "?";
        return "Código " + t.getCodigo_verificacion() + " · " + graduado + " · " + t.getCarrera();
    }

    // LISTAR TÍTULOS
    @GetMapping
    public String listarTitulos(Model model, HttpSession session) {

        // Rector y Funcionario: solo los títulos, graduados y catálogos de su universidad
        model.addAttribute("titulos",
                alcance.filtrar(session, tituloService.listarTitulos(), Titulo::getUniversidad));

        model.addAttribute("graduados",
                alcance.filtrar(session, graduadoService.listarGraduados(), Graduado::getUniversidad));

        model.addAttribute("universidades",
                alcance.filtrar(session, universidadService.listarUniversidades(), u -> u));
        model.addAttribute("carreras",
                alcance.filtrar(session, carreraService.listarCarreras(),
                        c -> c.getFacultad() != null ? c.getFacultad().getUniversidad() : null));
        // Botón «Titular graduados sin título» (Secretario): cuántos graduados lo necesitan
        model.addAttribute("graduadosSinTitulo",
                tituloService.sinTitulo(alcance.filtrar(session, graduadoService.listarGraduados(),
                        Graduado::getUniversidad)).size());

        return "titulos";
    }

    // REGISTRAR TÍTULO
    @PostMapping
    public String registrarTitulo(
            @RequestParam Integer idGraduado,
            @RequestParam Integer idUniversidad,
            @RequestParam String carrera,
            @RequestParam String fecha_emision,
            @RequestParam(required = false) String estado,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        try {
            Graduado graduado = graduadoRepository.findById(idGraduado)
                    .orElseThrow(() ->
                            new RuntimeException("Graduado no encontrado"));

            Universidad universidad =
                    universidadRepository.findById(idUniversidad)
                    .orElseThrow(() ->
                            new RuntimeException("Universidad no encontrada"));

            // Solo títulos de su universidad, para graduados de su universidad
            alcance.exigir(session, universidad);
            alcance.exigir(session, graduado.getUniversidad());

            Titulo titulo = new Titulo();

            titulo.setGraduado(graduado);
            titulo.setUniversidad(universidad);
            titulo.setCarrera(carrera);
            titulo.setFecha_emision(fecha_emision);
            // El Secretario prepara el título y queda pendiente de la firma del Rector.
            // Solo el Rector lo pasa a Firmado (antes cualquiera podía elegir el estado).
            titulo.setEstado(PENDIENTE);
            titulo.setCodigo_verificacion(
            	    tituloService.generarCodigoVerificacion()
            	);

            tituloService.guardarTitulo(titulo);
            auditoria.registrar(Accion.CREAR, AuditoriaService.TITULO, titulo.getIdTitulo(),
                    describir(titulo) + " · Estado " + titulo.getEstado());

            redirectAttributes.addFlashAttribute(
                    "mensaje", "Título registrado y enviado al Rector para su firma.");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error", "No se pudo registrar el título: "
                            + e.getMessage());
        }

        return "redirect:/titulos";
    }

    // EDITAR TÍTULO
    @PostMapping("/editar")
    public String editarTitulo(
            @RequestParam Integer idTitulo,
            @RequestParam Integer idGraduado,
            @RequestParam Integer idUniversidad,
            @RequestParam String carrera,
            @RequestParam String fecha_emision,
            @RequestParam String estado,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        try {
            // Recuperar el registro existente para conservar la firma.
            Titulo titulo = tituloService.buscarPorId(idTitulo);
            alcance.exigir(session, titulo.getUniversidad());
            String estadoAnterior = titulo.getEstado();
            String antes = describir(titulo) + " · " + titulo.getFecha_emision();

            Graduado graduado = graduadoRepository.findById(idGraduado)
                    .orElseThrow(() ->
                            new RuntimeException("Graduado no encontrado"));

            Universidad universidad =
                    universidadRepository.findById(idUniversidad)
                    .orElseThrow(() ->
                            new RuntimeException("Universidad no encontrada"));

            alcance.exigir(session, universidad);
            alcance.exigir(session, graduado.getUniversidad());

            // El Secretario solo deja el título Pendiente (corregido y reenviado al Rector) o lo anula
            String nuevoEstado = ANULADO.equalsIgnoreCase(estado) ? ANULADO : PENDIENTE;
            if (ANULADO.equalsIgnoreCase(estadoAnterior)) {
                throw new IllegalArgumentException("Un título anulado no se puede modificar.");
            }
            if (TituloPdfService.ESTADOS_EMITIBLES.contains(estadoAnterior)) {
                // Un título firmado no cambia sus datos (invalidaría la firma): solo se puede anular
                if (!ANULADO.equals(nuevoEstado)) {
                    throw new IllegalArgumentException("Un título firmado no se puede modificar; solo se puede anular.");
                }
            } else {
                titulo.setGraduado(graduado);
                titulo.setUniversidad(universidad);
                titulo.setCarrera(carrera);
                titulo.setFecha_emision(fecha_emision);
                titulo.setMotivoDevolucion(null);
            }
            titulo.setEstado(nuevoEstado);
            estado = nuevoEstado;

            tituloService.actualizarTitulo(titulo);

            // Sprint 8: si el título cambió, el PDF emitido antes deja de ser válido
            tituloPdfService.invalidar(titulo.getIdTitulo());

            // HU-09-01: pasar a Anulado se registra como anulación; lo demás como modificación
            boolean anulado = "Anulado".equalsIgnoreCase(estado) && !"Anulado".equalsIgnoreCase(estadoAnterior);
            String despues = describir(titulo) + " · " + titulo.getFecha_emision();
            String cambioEstado = java.util.Objects.equals(estadoAnterior, estado)
                    ? "" : " · Estado " + estadoAnterior + " → " + estado;
            auditoria.registrar(anulado ? Accion.ANULAR : Accion.MODIFICAR, AuditoriaService.TITULO,
                    titulo.getIdTitulo(),
                    (antes.equals(despues) ? despues : "Antes: " + antes + " · Ahora: " + despues) + cambioEstado);

            redirectAttributes.addFlashAttribute(
                    "mensaje", "Título actualizado correctamente.");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error", "No se pudo actualizar el título: "
                            + e.getMessage());
        }

        return "redirect:/titulos";
    }

    // ELIMINAR TÍTULO
    @PostMapping("/eliminar")
    public String eliminarTitulo(
            @RequestParam Integer id,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        try {
            Titulo titulo = tituloService.buscarPorId(id);
            alcance.exigir(session, titulo.getUniversidad());
            String descripcion = titulo != null ? describir(titulo) + " · Estado " + titulo.getEstado() : "";
            tituloPdfService.invalidar(id);
            tituloService.eliminarTitulo(id);
            auditoria.registrar(Accion.ELIMINAR, AuditoriaService.TITULO, id, descripcion);

            redirectAttributes.addFlashAttribute(
                    "mensaje", "Título eliminado correctamente.");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error", "No se pudo eliminar el título: "
                            + e.getMessage());
        }

        return "redirect:/titulos";
    }
    
    @PostMapping("/firmar")
    public String firmarTitulo(
            @RequestParam("idTitulo") Integer idTitulo,
            @RequestParam("firmaBase64") String firmaBase64,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        try {
            if (firmaBase64 == null || firmaBase64.isBlank()) {
                throw new IllegalArgumentException("La firma está vacía.");
            }

            String prefijo = "data:image/png;base64,";

            if (!firmaBase64.startsWith(prefijo)) {
                throw new IllegalArgumentException(
                        "El formato de la firma no es válido.");
            }

            String contenidoBase64 = firmaBase64.substring(prefijo.length());

            if (contenidoBase64.length() > 2_800_000) {
                throw new IllegalArgumentException(
                        "La firma es demasiado grande.");
            }

            byte[] bytesFirma = Base64.getDecoder().decode(contenidoBase64);

            if (bytesFirma.length < 8
                    || bytesFirma.length > 2_000_000
                    || bytesFirma[0] != (byte) 0x89
                    || bytesFirma[1] != 0x50
                    || bytesFirma[2] != 0x4E
                    || bytesFirma[3] != 0x47) {
                throw new IllegalArgumentException(
                        "Los datos recibidos no son un PNG válido.");
            }

            Titulo titulo = tituloService.buscarPorId(idTitulo);

            // El Rector solo firma títulos de su universidad y pendientes de firma
            alcance.exigir(session, titulo.getUniversidad());
            if (!PENDIENTE.equalsIgnoreCase(titulo.getEstado())) {
                throw new IllegalArgumentException("Solo se firman títulos pendientes de firma (estado actual: "
                        + titulo.getEstado() + ").");
            }

            titulo.setFirma(bytesFirma);

            // Sprint 8: queda registrado qué Rector firmó y el título pasa a Firmado
            Integer idRector = (Integer) session.getAttribute("usuarioId");
            if (idRector != null) {
                usuarioRepository.findById(idRector).ifPresent(titulo::setRector);
            }
            String estadoAnterior = titulo.getEstado();
            if ("Pendiente".equalsIgnoreCase(titulo.getEstado())) {
                titulo.setEstado("Firmado");
            }

            tituloService.guardarTitulo(titulo);

            // Una firma nueva invalida el PDF emitido antes
            tituloPdfService.invalidar(titulo.getIdTitulo());

            // HU-09-03: en este momento se emite el PDF firmado digitalmente con el certificado del Rector
            String firmaDigital = "";
            if (TituloPdfService.esEmitible(titulo)) {
                String base = urlPublica.isBlank()
                        ? ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString()
                        : urlPublica;
                TituloPdf pdf = tituloPdfService.obtener(titulo, base);
                firmaDigital = firmaDigitalService.disponible()
                        ? " · PDF firmado digitalmente (" + firmaDigitalService.nombreCertificado()
                                + ") · SHA-256 " + pdf.getHashSha256()
                        : " · PDF emitido sin firma digital (certificado no configurado)";
            }

            auditoria.registrar(Accion.FIRMAR, AuditoriaService.TITULO, titulo.getIdTitulo(),
                    describir(titulo) + " · Estado " + estadoAnterior + " → " + titulo.getEstado() + firmaDigital);

            redirectAttributes.addFlashAttribute(
                    "mensaje", firmaDigitalService.disponible()
                            ? "Título firmado. El PDF quedó firmado digitalmente con el certificado del Rector."
                            : "Firma guardada correctamente.");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error", "No se pudo guardar la firma: " + e.getMessage());
        }

        return "redirect:/titulos";
    }

    /**
     * El Rector devuelve al Secretario un título con errores, indicando el motivo.
     * El Secretario lo corrige y al guardarlo vuelve a quedar Pendiente de firma.
     */
    @PostMapping("/devolver")
    public String devolverTitulo(
            @RequestParam Integer idTitulo,
            @RequestParam(required = false) String motivo,
            HttpSession session,
            RedirectAttributes redirectAttributes) {
        try {
            Titulo titulo = tituloService.buscarPorId(idTitulo);
            alcance.exigir(session, titulo.getUniversidad());
            if (!PENDIENTE.equalsIgnoreCase(titulo.getEstado())) {
                throw new IllegalArgumentException("Solo se devuelven títulos pendientes de firma.");
            }
            String texto = motivo == null ? "" : motivo.trim();
            if (texto.isEmpty()) {
                throw new IllegalArgumentException("Indique el motivo de la devolución.");
            }
            if (texto.length() > 500) {
                texto = texto.substring(0, 500);
            }
            titulo.setEstado(DEVUELTO);
            titulo.setMotivoDevolucion(texto);
            tituloService.guardarTitulo(titulo);
            auditoria.registrar(Accion.DEVOLVER, AuditoriaService.TITULO, titulo.getIdTitulo(),
                    describir(titulo) + " · Motivo: " + texto);
            redirectAttributes.addFlashAttribute("mensaje", "Título devuelto al Secretario para su corrección.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("error", "No se pudo devolver el título: " + e.getMessage());
        }
        return "redirect:/titulos";
    }

    /**
     * Crea de una vez los títulos de todos los graduados de su universidad que aún
     * no tienen uno vigente. Quedan Pendientes de la firma del Rector; no se duplican.
     */
    @PostMapping("/titular-todos")
    public String titularTodos(HttpSession session, RedirectAttributes redirectAttributes) {
        java.util.List<Graduado> graduados = alcance.filtrar(session, graduadoService.listarGraduados(),
                Graduado::getUniversidad);
        java.util.List<Titulo> creados = tituloService.titularGraduados(graduados, java.time.LocalDate.now().toString());
        for (Titulo t : creados) {
            auditoria.registrar(Accion.CREAR, AuditoriaService.TITULO, t.getIdTitulo(),
                    describir(t) + " · Estado Pendiente · Titulación masiva");
        }
        redirectAttributes.addFlashAttribute("mensaje", creados.isEmpty()
                ? "Todos los graduados ya tienen su título: no se creó ninguno."
                : "Se crearon " + creados.size() + " títulos, pendientes de la firma del Rector. "
                        + "Los graduados que ya tenían título no se duplicaron.");
        return "redirect:/titulos";
    }
}
