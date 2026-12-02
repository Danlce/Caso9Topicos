package com.example.proyecto.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.example.proyecto.firma.FirmaDigitalService;
import com.example.proyecto.portal.QrService;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.ModelAttribute;
import com.example.proyecto.portal.ResultadoVerificacion;
import com.example.proyecto.portal.VerificacionService;
import com.example.proyecto.portal.TituloPdfService;
import com.example.proyecto.entity.Titulo;
import com.example.proyecto.entity.TituloPdf;
import com.example.proyecto.repository.TituloRepository;
import com.example.proyecto.auditoria.AuditoriaService;
import com.example.proyecto.auditoria.Auditoria.Accion;

/**
 * Portal público de verificación (no requiere iniciar sesión).
 * Solo lectura y solo datos mínimos del título.
 */
@Controller
public class PortalPublicoController {

    private final VerificacionService verificacionService;
    private final QrService qrService;
    private final String urlPublica;
    private final FirmaDigitalService firmaDigital;
    private final TituloRepository tituloRepository;
    private final TituloPdfService tituloPdfService;
    private final AuditoriaService auditoria;

    public PortalPublicoController(VerificacionService verificacionService, QrService qrService,
                                   @Value("${app.portal.url-publica:}") String urlPublica,
                                   FirmaDigitalService firmaDigital,
                                   TituloRepository tituloRepository,
                                   TituloPdfService tituloPdfService,
                                   AuditoriaService auditoria) {
        this.tituloRepository = tituloRepository;
        this.tituloPdfService = tituloPdfService;
        this.auditoria = auditoria;
        this.verificacionService = verificacionService;
        this.qrService = qrService;
        this.urlPublica = urlPublica;
        this.firmaDigital = firmaDigital;
    }

    /** HU-09-03: datos públicos del certificado del Rector, para mostrarlos en el portal. */
    @ModelAttribute
    public void datosCertificado(Model model) {
        if (firmaDigital.disponible()) {
            model.addAttribute("certificadoNombre", firmaDigital.nombreCertificado());
            model.addAttribute("certificadoHuella", firmaDigital.huellaCertificado());
        }
    }

    /**
     * HU-09-03: certificado público del Rector (sin la clave privada). Sirve para
     * comprobar la firma en Adobe Reader u otra herramienta.
     */
    @GetMapping("/verificar/certificado.cer")
    public ResponseEntity<byte[]> certificado() throws java.security.cert.CertificateEncodingException {
        if (!firmaDigital.disponible()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"certificado-rector.cer\"")
                .contentType(MediaType.parseMediaType("application/pkix-cert"))
                .body(firmaDigital.certificado().getEncoded());
    }

    @GetMapping("/verificar")
    public String portal(@RequestParam(value = "codigo", required = false) String codigo, Model model) {
        if (codigo != null && !codigo.isBlank()) {
            ResultadoVerificacion r = verificacionService.porCodigo(codigo);
            auditarVerificacion(r, "por código");
            model.addAttribute("resultado", r);
            model.addAttribute("codigoConsultado", codigo.trim());
        }
        return "verificar";
    }

    /** Destino del código QR impreso en el título. */
    @GetMapping("/verificar/{codigo}")
    public String porQr(@PathVariable String codigo, Model model) {
        ResultadoVerificacion r = verificacionService.porCodigo(codigo);
        auditarVerificacion(r, "por QR o enlace compartido");
        model.addAttribute("resultado", r);
        model.addAttribute("codigoConsultado", codigo);
        model.addAttribute("desdeQr", true);
        return "verificar";
    }

    @PostMapping("/verificar/pdf")
    public String porPdf(@RequestParam(value = "archivo", required = false) MultipartFile archivo, Model model) {
        ResultadoVerificacion r = verificacionService.porPdf(archivo);
        auditarVerificacion(r, "por PDF");
        model.addAttribute("resultado", r);
        model.addAttribute("desdePdf", true);
        return "verificar";
    }

    /** API pública de solo lectura, para entidades que quieran integrarse. */
    @GetMapping(value = "/api/publico/titulos/{codigo}", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResultadoVerificacion api(@PathVariable String codigo) {
        return verificacionService.porCodigo(codigo);
    }

    /** QR de un título existente (se usa en la pantalla de Títulos). */
    @GetMapping(value = "/verificar/{codigo}/qr.png", produces = MediaType.IMAGE_PNG_VALUE)
    @ResponseBody
    public ResponseEntity<byte[]> qr(@PathVariable String codigo) {
        ResultadoVerificacion r = verificacionService.porCodigo(codigo);
        if (r.codigo() == null) {
            return ResponseEntity.notFound().build();
        }
        String base = urlPublica.isBlank()
                ? ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString()
                : urlPublica;
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_PNG)
                .body(qrService.generarPng(QrService.urlVerificacion(base, r.codigo()), 300));
    }

    /**
     * Descarga pública del PDF firmado (enlace compartido o QR). Se entrega el mismo
     * archivo guardado al firmar (tabla titulo_pdf, con su huella SHA-256), sin
     * modificarlo; solo para títulos Firmados o Emitidos. Es de solo lectura.
     */
    @GetMapping("/verificar/{codigo}/pdf")
    public ResponseEntity<?> pdfPublico(@PathVariable String codigo,
                                        @RequestParam(value = "descargar", defaultValue = "false") boolean descargar) {
        Titulo titulo = codigo == null ? null : tituloRepository.findByCodigoVerificacion(codigo.trim()).orElse(null);
        if (titulo == null || !TituloPdfService.esEmitible(titulo)) {
            return ResponseEntity.notFound().build();
        }
        String base = urlPublica.isBlank()
                ? ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString()
                : urlPublica;
        TituloPdf pdf = tituloPdfService.obtener(titulo, base);
        auditoria.registrar(Accion.DESCARGAR, AuditoriaService.TITULO, titulo.getIdTitulo(),
                "Descarga pública del PDF firmado " + titulo.getCodigo_verificacion(), universidadDe(titulo));
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        // «Ver título» lo abre en el navegador; «Descargar PDF» (?descargar=true) lo guarda directamente
                        (descargar ? "attachment" : "inline") + "; filename=\"titulo_" + titulo.getCodigo_verificacion() + ".pdf\"")
                .header("X-Huella-SHA256", pdf.getHashSha256())
                .cacheControl(CacheControl.noStore())
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf.getArchivo());
    }

    /** Trazabilidad de las verificaciones públicas (sin datos de quien consulta, solo la IP). */
    private void auditarVerificacion(ResultadoVerificacion r, String via) {
        if (r == null || r.codigo() == null) {
            return; // código inexistente o PDF no reconocido: no hay título al que asociarlo
        }
        tituloRepository.findByCodigoVerificacion(r.codigo()).ifPresent(t ->
                auditoria.registrar(Accion.VERIFICAR, AuditoriaService.TITULO, t.getIdTitulo(),
                        "Verificación pública " + via + " · Resultado " + r.resultado(), universidadDe(t)));
    }

    private static Integer universidadDe(Titulo t) {
        return t.getUniversidad() != null ? t.getUniversidad().getIdUniversidad() : null;
    }
}
