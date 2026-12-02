package com.example.proyecto.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import com.example.proyecto.entity.Titulo;
import com.example.proyecto.entity.TituloPdf;
import com.example.proyecto.portal.TituloPdfService;
import com.example.proyecto.repository.TituloRepository;
import com.example.proyecto.seguridad.AlcanceUniversidad;

import jakarta.servlet.http.HttpSession;

/** Descarga del PDF oficial del título (usuarios con sesión; lo controla AccesoInterceptor). */
@Controller
public class TituloDocumentoController {

    private final TituloRepository tituloRepository;
    private final TituloPdfService tituloPdfService;
    private final String urlPublica;
    private final AlcanceUniversidad alcance;

    public TituloDocumentoController(TituloRepository tituloRepository, TituloPdfService tituloPdfService,
                                     @Value("${app.portal.url-publica:}") String urlPublica,
                                     AlcanceUniversidad alcance) {
        this.alcance = alcance;
        this.tituloRepository = tituloRepository;
        this.tituloPdfService = tituloPdfService;
        this.urlPublica = urlPublica;
    }

    @GetMapping("/titulos/{id}/pdf")
    public ResponseEntity<?> pdf(@PathVariable Integer id, HttpSession session) {
        Titulo titulo = tituloRepository.findById(id).orElse(null);
        // Rector y Funcionario: un título de otra universidad se trata como inexistente
        if (titulo == null || !alcance.permite(session, titulo.getUniversidad())) {
            return ResponseEntity.notFound().build();
        }
        return respuestaPdf(titulo, tituloPdfService, urlPublica);
    }

    /**
     * Vista previa del diploma (marca BORRADOR, sin firma digital y sin guardarse):
     * el Secretario revisa lo que genera y el Rector lo revisa antes de firmar.
     */
    @GetMapping("/titulos/{id}/vista-previa")
    public ResponseEntity<?> vistaPrevia(@PathVariable Integer id, HttpSession session) {
        Titulo titulo = tituloRepository.findById(id).orElse(null);
        if (titulo == null || !alcance.permite(session, titulo.getUniversidad())) {
            return ResponseEntity.notFound().build();
        }
        String base = urlPublica.isBlank()
                ? ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString()
                : urlPublica;
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"borrador_" + titulo.getCodigo_verificacion() + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(tituloPdfService.borrador(titulo, base));
    }

    /** Respuesta de descarga del PDF; también la usa el portal del graduado. */
    static ResponseEntity<?> respuestaPdf(Titulo titulo, TituloPdfService tituloPdfService, String urlPublica) {
        return respuestaPdf(titulo, tituloPdfService, urlPublica, false);
    }

    /** inline = true: el navegador lo muestra (visor del portal del graduado) en vez de descargarlo. */
    static ResponseEntity<?> respuestaPdf(Titulo titulo, TituloPdfService tituloPdfService, String urlPublica,
                                          boolean inline) {
        if (!TituloPdfService.esEmitible(titulo)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .contentType(new MediaType("text", "plain", java.nio.charset.StandardCharsets.UTF_8))
                    .body("El PDF solo se emite cuando el título está Firmado o Emitido.");
        }
        String base = urlPublica.isBlank()
                ? ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString()
                : urlPublica;
        TituloPdf pdf = tituloPdfService.obtener(titulo, base);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        (inline ? "inline" : "attachment") + "; filename=\"titulo_" + titulo.getCodigo_verificacion() + ".pdf\"")
                .header("X-Huella-SHA256", pdf.getHashSha256())
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf.getArchivo());
    }
}
